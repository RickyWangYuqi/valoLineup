# 只凭本目录启动时保存的身份停止进程。旧版 .pid 供查看和性能工具使用，不单独作为停止依据。
function Get-CommandDigest([string]$Line) {
    if (!$Line) { throw '无法读取命令行，拒绝接管进程' }
    $hash = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($hash.ComputeHash([Text.Encoding]::UTF8.GetBytes($Line))) }
    finally { $hash.Dispose() }
}

function Get-ProcessInfo([int]$Id) {
    Get-CimInstance Win32_Process -Filter "ProcessId=$Id" -ErrorAction Stop
}

function Get-ListenerIds([int]$Port) {
    # 每次重新取 IPv4、IPv6 的监听快照。全量 CIM 查询在部分开发机上单次需要数秒。
    $rows = & "$env:SystemRoot\System32\netstat.exe" -ano
    if ($LASTEXITCODE -ne 0) { throw '无法读取端口归属，已中止操作' }
    $listeners = foreach ($line in $rows) {
        if ($line -match '^\s*TCP\s+\S+:(\d+)\s+\S+\s+LISTENING\s+(\d+)\s*$') {
            [pscustomobject]@{ Port=[int]$Matches[1]; Id=[int]$Matches[2] }
        }
    }
    if (!$listeners) { throw '无法识别本机监听列表，已中止操作' }
    $listeners | Where-Object Port -eq $Port | Select-Object -ExpandProperty Id -Unique
}

function Get-ManagedProcess([string]$Name) {
    $port = Get-ComponentPort $Name
    $file = "$PidDir\$Name.owner.json"
    if (!(Test-Path -LiteralPath $file)) { return }
    $record = Get-Content -LiteralPath $file -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($record.root -ne $ProjectRoot -or $record.name -ne $Name -or $record.port -ne $port) {
        throw "$Name 运行记录与项目不匹配"
    }
    $proc = Get-Process -Id ([int]$record.id) -ErrorAction SilentlyContinue
    if (!$proc) { return }
    # 先持有进程句柄，避免核对期间 PID 被复用。
    $null = $proc.Handle
    $info = Get-ProcessInfo $proc.Id
    if (!$info -or $proc.StartTime.ToFileTimeUtc().ToString() -ne $record.started -or
        $info.ExecutablePath -ne $record.exe -or (Get-CommandDigest $info.CommandLine) -ne $record.command) {
        throw "$Name 的 PID 已复用或身份改变，拒绝操作。请人工核对 $file"
    }
    return $proc
}

function Save-ManagedProcess([string]$Name, $Process) {
    $null = $Process.Handle
    $info = Get-ProcessInfo $Process.Id
    if (!$info.ExecutablePath -or $Process.HasExited) { throw "$Name 启动进程已退出或无法核实身份，请检查 $LogDir\$Name.log 和 .err" }
    $record = [ordered]@{
        root = $ProjectRoot; name = $Name; id = $Process.Id; port = (Get-ComponentPort $Name)
        started = $Process.StartTime.ToFileTimeUtc().ToString()
        exe = $info.ExecutablePath; command = (Get-CommandDigest $info.CommandLine)
    }
    $record | ConvertTo-Json | Set-Content -LiteralPath "$PidDir\$Name.owner.json" -Encoding UTF8
    Set-Content -LiteralPath "$PidDir\$Name.pid" -Value $Process.Id -Encoding ASCII
}

function Start-ManagedProcess {
    param([string]$Name, [string]$File, [string[]]$Options, [string]$Directory=$ProjectRoot,
          [int]$Seconds=90, [string]$ChildJar)
    $port = Get-ComponentPort $Name
    $old = Get-ManagedProcess $Name
    if ($old) {
        Wait-Ready $Name { Test-Component $Name } $Seconds $old
        if (@(Get-ListenerIds $port) -notcontains $old.Id) { throw "$Name 监听进程与记录不符" }
        Write-Host "[SKIP] $Name :$port 已就绪"
        return
    }
    if (Test-Port $port) {
        if (!(Test-Component $Name)) { throw "$Name :$port 已被占用且未通过检查，请先核对端口" }
        Write-Host "[外部] $Name :$port 已监听，不接管此进程"
        return
    }
    New-Item -ItemType Directory -Force -Path $LogDir,$PidDir | Out-Null
    $log = "$LogDir\$Name.log"
    $start = @{
        FilePath=$File; ArgumentList=$Options; WorkingDirectory=$Directory; WindowStyle='Hidden'
        RedirectStandardOutput=$log; RedirectStandardError="$log.err"; PassThru=$true
    }
    $proc = Start-Process @start
    if ($ChildJar) {
        # Nacos 和 Seata 官方批处理在 cmd 下直接拉起 Java，仅记录这个子进程。
        $parent = $proc
        $child = $null
        for ($i=0; $i -lt 40 -and !$parent.HasExited; $i++) {
            $child = @(Get-CimInstance Win32_Process -Filter "ParentProcessId=$($parent.Id) AND Name='java.exe'" |
                Where-Object { $_.CommandLine -match [regex]::Escape($ChildJar) })
            if ($child.Count -eq 1) { break }
            Start-Sleep -Milliseconds 250
        }
        if ($child.Count -ne 1 -or $parent.HasExited) { throw "$Name 未找到唯一 Java 子进程，请核对 $log" }
        $proc = Get-Process -Id $child[0].ProcessId
    }
    Save-ManagedProcess $Name $proc
    Write-Host "[START] $Name :$port pid=$($proc.Id)"
    Wait-Ready $Name { Test-Component $Name } $Seconds $proc
    if (@(Get-ListenerIds $port) -notcontains $proc.Id) { throw "$Name 启动后端口归属不符，请检查 $log" }
    Write-Host "[OK] $Name :$port"
}

function Stop-ManagedProcess([string]$Name, [switch]$Preview) {
    $port = Get-ComponentPort $Name
    $proc = Get-ManagedProcess $Name
    if (!$proc) {
        if (Test-Port $port) { Write-Warning "$Name :$port 在运行，缺少有效归属记录，保留外部或旧版进程" }
        else { Write-Host "[SKIP] $Name 无受管进程" }
        return
    }
    $owners = @(Get-ListenerIds $port)
    if ((!$owners.Count -and (Test-Port $port)) -or
        ($owners.Count -and ($owners.Count -ne 1 -or $owners[0] -ne $proc.Id))) {
        throw "$Name :$port 实际监听进程不符，拒绝停止"
    }
    if ($Preview) { Write-Host "[预览] $Name :$port pid=$($proc.Id)"; return }
    if ($Name -eq 'redis') {
        # 只对确认由本脚本启动、且仍独占该端口的 Redis 请求正常关闭。
        if ($owners.Count -ne 1) { throw 'Redis 尚未监听，暂不停止' }
        & "$MiddlewareRoot\redis\redis-cli.exe" -h 127.0.0.1 -p $port shutdown
    } else {
        $proc.Kill()
    }
    if (!$proc.WaitForExit(15000)) { throw "$Name 停止超时，保留记录" }
    $pidFile = "$PidDir\$Name.pid"
    if ((Test-Path -LiteralPath $pidFile) -and (Get-Content -LiteralPath $pidFile -Raw).Trim() -eq "$($proc.Id)") {
        Remove-Item -LiteralPath $pidFile -Force
    }
    Remove-Item -LiteralPath "$PidDir\$Name.owner.json" -Force
    Write-Host "[STOP] $Name pid=$($proc.Id)"
    if (Test-Port $port) { throw "$Name 已退出，但 :$port 仍有监听，请人工核对" }
}

function Stop-Components([string[]]$Names, [switch]$Preview) {
    $failed = @()
    foreach ($key in $Names) {
        try { Stop-ManagedProcess $key -Preview:$Preview }
        catch { Write-Warning $_.Exception.Message; $failed += $key }
    }
    if ($failed.Count) { throw "未完成停止，请核对 $($failed -join ', ')" }
}

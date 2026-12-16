# Windows, PowerShell 7. Only the default non-agent JAR launch profile is supported.
[CmdletBinding()]
param([Parameter(Mandatory)][ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Run,
      [switch]$Restart, [switch]$Restore, [ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Build,
      [ValidateRange(10,3600)][int]$IdleSeconds=60, [switch]$SkipEmptyRedisRepositories)
$ErrorActionPreference='Stop'
if ($Restore -and ($Build -or $SkipEmptyRedisRepositories)) { throw 'Restore uses the original JARs and options' }
Set-Location (Resolve-Path "$PSScriptRoot/../..")
. "$PSScriptRoot/../lib/Runtime.ps1"
Invoke-ManagedChange {
$dir="runtime/logs/perf-$Run"
$java=(Get-Command java.exe).Source
$common=$JavaOptions
function Get-MeasurementJar($name) {
    $prefix=if ($Build -and !$Restore) { "runtime\logs\$Build\verify\" } else { '' }
    $prefix+(Get-AppJar $name)
}
if (Test-Path $dir) { throw "Run already exists: $Run" }
foreach($port in $Dependencies.Values) {
    if (!(Test-Port $port 300)) { throw "Middleware missing on $port" }
}
$prior=@{}
$files=foreach($name in $services.Keys) {
    $jar=Get-MeasurementJar $name
    if (!(Test-Path -LiteralPath $jar -PathType Leaf)) {throw "Missing $jar"}
    $port=$services[$name]
    $owners=@(Get-ListenerIds $port)
    if ($owners.Count) {
        if (!$Restart -or $owners.Count -ne 1) { throw "Busy port $port. Use -Restart only for this project." }
        $managed=Get-ManagedProcess $name
        if (!$managed) { throw "No matching owner for $name" }
        $expected=$managed.Id
        $p=Get-ProcessInfo $expected
        $suffix=[regex]::Escape(($common -join ' ')+' -jar ')+'(?:runtime\\logs\\[a-zA-Z0-9_-]+\\verify\\)?'+[regex]::Escape((Get-AppJar $name))+'$'
        $line=([string]$p.CommandLine).Trim()
        if ($expected -ne $owners[0] -or $p.ExecutablePath -ne $java -or
            $line -notmatch $suffix -or $line -match '-javaagent') {
            throw "Refusing to stop an unrecognized process on $port"
        }
        $prior[$name]=$managed
    }
    [pscustomobject]@{service=$name;sha256=(Get-FileHash -LiteralPath $jar).Hash}
}
New-Item -ItemType Directory -Path $dir | Out-Null
New-Item -ItemType Directory -Path runtime/pids -Force | Out-Null
$files | Export-Csv "$dir/jars.csv" -NoTypeInformation
foreach($key in @('gateway')+@($services.Keys | Where-Object {$_ -ne 'gateway'})){
    if ($prior[$key]) {
        Stop-ManagedProcess $key
    }
}
$apps=[ordered]@{}
$watch=[Diagnostics.Stopwatch]::StartNew()
function Add-Sample([string]$stage) {
    $ms=$watch.ElapsedMilliseconds
    foreach ($k in $apps.Keys) {
        $a=$apps[$k]
        $a.Refresh()
        if ($a.HasExited) { throw "$k exited, check $dir" }
        $writer.WriteLine("$stage,$ms,$k,$($a.Id),$($a.WorkingSet64),$($a.PeakWorkingSet64),$($a.PrivateMemorySize64),$($a.Threads.Count),$($a.TotalProcessorTime.Ticks)")
    }
}
function Write-Stamp($service,$event) {
    "$service,$event,$($watch.ElapsedMilliseconds)" | Add-Content "$dir/times.csv"
}
$writer=[IO.StreamWriter]::new((Join-Path $PWD "$dir/samples.csv"))
$writer.AutoFlush=$true
$writer.WriteLine("stage,ms,service,pid,ws,peak,private,threads,cpu100ns")
'service,event,ms' | Set-Content "$dir/times.csv"
try {
    foreach ($n in $services.Keys) {
        $port=$services[$n]
        if (Test-Port $port 300) { throw "Busy $port" }
        $extra=@()
        if (!$Restore) { $extra+="-Xlog:gc:file=$dir/$n.gc:time,uptime,level,tags" }
        if ($SkipEmptyRedisRepositories) { $extra+='-Dspring.data.redis.repositories.enabled=false' }
        $log="$dir/$n.log"
        $err="$dir/$n.err"
        if ($Restore) {
            $log="runtime/logs/$n.log"
            $err="$log.err"
            foreach ($file in $log,$err) {
                if (Test-Path -LiteralPath $file) { Copy-Item -LiteralPath $file -Destination $dir }
            }
        }
        Write-Stamp $n launch
        $apps[$n]=Start-Process -FilePath $java -ArgumentList ($extra+$common+@('-jar',(Get-MeasurementJar $n))) -WorkingDirectory $PWD -WindowStyle Hidden -PassThru -RedirectStandardOutput $log -RedirectStandardError $err
        Save-ManagedProcess $n $apps[$n]
        $ok=$false
        for ($i=0;$i -lt 90;$i++) {
            Add-Sample startup
            if (Test-Port $port 300) { $ok=$true; break }
            $until=$watch.ElapsedMilliseconds+1000
            do { Add-Sample startup; Start-Sleep -Milliseconds 100 } while ($watch.ElapsedMilliseconds -lt $until)
        }
        if (!$ok) { throw "$n not listening" }
        Write-Stamp $n listen
        Write-Host "$n listening at $($watch.ElapsedMilliseconds) ms"
    }
    $limit=$watch.ElapsedMilliseconds+90000
    do {
        $pending=@()
        foreach ($n in $services.Keys) {
            Add-Sample startup
            try {
                $result=Invoke-RestMethod "http://127.0.0.1:$($services[$n])/actuator/health" -TimeoutSec 5
                if ($result.status -ne 'UP') { $pending+=$n }
            } catch { $pending+=$n }
        }
        try {
            $maps=Invoke-RestMethod "$ApiBase/catalog/maps" -TimeoutSec 5
            if ($maps.code -ne 0 -or !$maps.data.Count) { $pending+='maps' }
        } catch { $pending+='maps' }
        if ($pending.Count) { Start-Sleep -Seconds 2 }
    } while ($pending.Count -and $watch.ElapsedMilliseconds -lt $limit)
    if ($pending.Count) { throw "Readiness failed: $pending" }
    Add-Sample startup
    Write-Stamp all ready
    Write-Host "Ready at $($watch.ElapsedMilliseconds) ms"
    if (!$Restore) {
        $end=$watch.ElapsedMilliseconds+1000*$IdleSeconds
        do { Add-Sample idle; Start-Sleep -Milliseconds 1000 } while ($watch.ElapsedMilliseconds -lt $end)
        Add-Sample idle
        Write-Stamp all idleEnd
    }
} finally { $writer.Dispose() }
}

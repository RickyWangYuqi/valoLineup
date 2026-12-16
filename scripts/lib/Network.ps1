function Test-Port([int]$Port, [int]$TimeoutMs=400) {
    $client = [Net.Sockets.TcpClient]::new()
    try {
        $task = $client.ConnectAsync('127.0.0.1', $Port)
        return ($task.Wait($TimeoutMs) -and $client.Connected)
    } catch { return $false } finally { $client.Dispose() }
}

function Wait-Ready([string]$Name, [scriptblock]$Check, [int]$Seconds=90, $Process) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        if ($Process -and $Process.HasExited) { throw "$Name 进程提前退出，请检查 $LogDir\$Name.log 和 .err" }
        if (& $Check) { return }
        Start-Sleep -Milliseconds 750
    } while ($timer.Elapsed.TotalSeconds -lt $Seconds)
    throw "$Name 等待 $Seconds 秒后仍未就绪，请检查端口及 $LogDir\$Name.log"
}

function Test-Component([string]$Name) {
    $port = Get-ComponentPort $Name
    if (!(Test-Port $port)) { return $false }
    $url = "http://127.0.0.1:$port"
    try {
        if ($Services.Contains($Name)) {
            return (Invoke-RestMethod "$url/actuator/health" -UseBasicParsing -TimeoutSec 4).status -eq 'UP'
        }
        switch ($Name) {
            'web' {
                $page = (Invoke-WebRequest "$url/" -UseBasicParsing -TimeoutSec 4).Content
                return ($page -match '/src/main\.js' -and $page -match 'valolineup\.svg')
            }
            'oap' { return ((Test-Port $CollectorPort) -and (Invoke-WebRequest "$url/healthcheck" -UseBasicParsing -TimeoutSec 4).StatusCode -eq 200) }
            'seata' { return Test-Port $SeataConsole }
            'nacos' { return (Invoke-WebRequest "$url/nacos/v1/console/health/readiness" -UseBasicParsing -TimeoutSec 4).StatusCode -eq 200 }
            default { return $true }
        }
    } catch { return $false }
}

function Test-Catalog {
    try {
        $reply = Invoke-RestMethod "$ApiBase/catalog/maps" -UseBasicParsing -TimeoutSec 5
        return ($null -ne $reply.code -and $reply.code -eq 0 -and $reply.data.Count -gt 0)
    } catch { return $false }
}

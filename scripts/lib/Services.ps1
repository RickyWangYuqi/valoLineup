function Get-AgentJar([string]$Name) {
    if ($Name -eq 'gateway') { return "$MiddlewareRoot\skywalking-agent\gateway-agent\skywalking-agent.jar" }
    return "$MiddlewareRoot\skywalking-agent\distribution-9.5.0\skywalking-agent\skywalking-agent.jar"
}

function Test-TraceAgent([string]$Name) {
    $owners = @(Get-ListenerIds $Services[$Name])
    if ($owners.Count -ne 1) { return $false }
    $line = (Get-ProcessInfo $owners[0]).CommandLine
    $serviceName = [regex]::Escape("skywalking.agent.service_name=valolineup-$Name")
    return ($line -match '-javaagent:.*skywalking-agent\.jar' -and $line -match "$serviceName(?:\s|$)")
}

function Test-BackendPrerequisites([string[]]$Names, [switch]$SkyWalking) {
    Get-Command java.exe -ErrorAction Stop | Out-Null
    foreach ($key in $Names) {
        $port = $Services[$key]
        if (Test-Port $port) {
            if ($SkyWalking -and !(Test-TraceAgent $key)) {
                throw "$key 已运行但未检测到匹配的 SkyWalking Agent。请从原启动入口停止后，再带 -SkyWalking 启动。"
            }
            continue
        }
        $jar = Get-AppJar $key
        if (!(Test-Path -LiteralPath "$ProjectRoot\$jar" -PathType Leaf)) { throw "缺少 $jar，请先执行 scripts\构建.cmd" }
        if ($SkyWalking -and !(Test-Path -LiteralPath (Get-AgentJar $key) -PathType Leaf)) { throw "$key 缺少 SkyWalking Agent" }
    }
}

function Start-Backend([string]$Service, [switch]$SkyWalking) {
    $names = @(Get-ServiceNames $Service)
    Test-BackendPrerequisites $names -SkyWalking:$SkyWalking
    if (!$Service) { Start-Dependencies }
    if ($SkyWalking) { Start-Tracing }
    foreach ($key in $names) {
        $opts = @()
        if ($SkyWalking) {
            $opts += "`"-javaagent:$(Get-AgentJar $key)`""
            $opts += "-Dskywalking.agent.service_name=valolineup-$key"
            $opts += "-Dskywalking.collector.backend_service=127.0.0.1:$CollectorPort"
        }
        $opts += $JavaOptions + @('-jar',(Get-AppJar $key))
        Start-ManagedProcess $key java $opts
    }
    if (!$Service) {
        Wait-Ready 'gateway' { Test-Catalog } 45
        Write-Host "[OK] 网关地图接口 $ApiBase/catalog/maps"
    }
}

function Start-Web {
    $webRoot = Join-Path $ProjectRoot 'web'
    $vite = 'node_modules\vite\bin\vite.js'
    if (!(Test-Port $WebPort) -and (!(Test-Path -LiteralPath "$webRoot\$vite") -or
        !(Test-Path -LiteralPath "$webRoot\node_modules\vite\dist\node\cli.js"))) {
        throw '请先进入 web 目录执行 npm ci'
    }
    # 直接记录 Node 的身份，不终止父级 cmd 或其他项目的 Vite。
    Start-ManagedProcess web node @($vite,'--port',"$WebPort",'--strictPort') $webRoot 60
    Write-Host "前端 $WebUrl"
    Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notmatch '^(127\.|169\.254\.)' } |
        ForEach-Object { Write-Host "局域网 http://$($_.IPAddress):$WebPort" }
}

function Get-BackendStopOrder {
    $names = @($Services.Keys)
    [array]::Reverse($names)
    return $names
}

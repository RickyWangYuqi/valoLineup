function Start-Dependencies {
    $mw = $MiddlewareRoot
    if (!(Test-Port $Dependencies.mysql)) {
        $mysql = Get-Service -Name MySQL80 -ErrorAction SilentlyContinue
        if (!$mysql) { throw '请先启动 MySQL，未找到本机 MySQL80 服务' }
        if ($mysql.Status -ne 'Running') { Start-Service -Name MySQL80 }
        Wait-Ready 'mysql' { Test-Port $Dependencies.mysql } 30
    }
    Write-Host "[外部] MySQL :$($Dependencies.mysql)，停止时始终保留"
    Start-ManagedProcess redis "$mw\redis\redis-server.exe" @('redis.windows.conf') "$mw\redis" 25
    Start-ManagedProcess nacos 'cmd.exe' @('/d','/c','startup.cmd','-m','standalone') "$mw\nacos\bin" 140 'nacos-server.jar'
    Start-ManagedProcess seaweed "$mw\seaweedfs\weed.exe" @(
        'server', "-dir=`"$mw\seaweedfs\data`"", '-ip=127.0.0.1','-filer','-s3',
        "-s3.port=$($Dependencies.seaweed)",'-master.port=9333','-volume.port=9334','-filer.port=8888','-volume.max=100'
    ) "$mw\seaweedfs" 60
    # 保留 Sentinel 本地配置的登录策略，不由脚本关闭认证。
    $dashboard = "$mw\sentinel\sentinel-dashboard-1.8.8.jar"
    Start-ManagedProcess sentinel java @(
        "-Dserver.port=$($Dependencies.sentinel)", "-Dcsp.sentinel.dashboard.server=127.0.0.1:$($Dependencies.sentinel)",
        '-Dproject.name=sentinel-dashboard','-jar',"`"$dashboard`""
    ) $ProjectRoot 60
    Start-ManagedProcess seata 'cmd.exe' @('/d','/c','seata-server.bat','-p',"$($Dependencies.seata)",'-m','file') "$mw\seata\bin" 90 'seata-server.jar'
    Write-Host "Nacos http://127.0.0.1:$($Dependencies.nacos)/nacos/  Sentinel http://127.0.0.1:$($Dependencies.sentinel)  Seata http://127.0.0.1:$SeataConsole"
}

function Start-Tracing {
    $sw = "$MiddlewareRoot\skywalking"
    Start-ManagedProcess oap java @(
        '-Xms256M','-Xmx512M',"-Doap.logDir=`"$sw\logs`"",
        '-cp',"`"$sw\config;$sw\oap-libs\*`"",'org.apache.skywalking.oap.server.starter.OAPServerStartUp'
    ) $sw 160
    $previousPort = $env:SW_SERVER_PORT
    $previousOap = $env:SW_OAP_ADDRESS
    try {
        $env:SW_SERVER_PORT = "$($Tracing.skyui)"
        $env:SW_OAP_ADDRESS = "http://127.0.0.1:$($Tracing.oap)"
        Start-ManagedProcess skyui java @(
            "-Dwebapp.logDir=`"$sw\logs`"",'-cp',"`"$sw\webapp\skywalking-webapp.jar;$sw\webapp`"",
            'org.apache.skywalking.oap.server.webapp.ApplicationStartUp'
        ) $sw 90
    } finally {
        $env:SW_SERVER_PORT = $previousPort
        $env:SW_OAP_ADDRESS = $previousOap
    }
    Write-Host "SkyWalking http://localhost:$($Tracing.skyui)  已检查 OAP /healthcheck 和接收端口 $CollectorPort"
}

function Stop-Dependencies([switch]$Preview) {
    if (!$Preview) {
        foreach ($key in $Services.Keys) {
            if (Test-Port $Services[$key]) { throw "$key 仍在监听端口 $($Services[$key])，保留中间件，请先核对相关服务" }
        }
    }
    Stop-Components @(Get-MiddlewareStopOrder) -Preview:$Preview
}

function Get-MiddlewareStopOrder {
    'skyui','oap','seata','sentinel','seaweed','nacos','redis'
}

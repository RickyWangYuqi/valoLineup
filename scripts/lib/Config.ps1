# 统一开发环境配置。这里只声明参数，不启动进程，也不读取账号密码。
$ProjectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$LogDir = Join-Path $ProjectRoot 'runtime\logs'
$PidDir = Join-Path $ProjectRoot 'runtime\pids'
$MiddlewareRoot = if ($env:VALO_MIDDLEWARE_DIR) { $env:VALO_MIDDLEWARE_DIR } else { 'D:\microServiceMiddleWare' }
$Services = [ordered]@{
    catalog = 8083; lineup = 8084; user = 8082; auth = 8081
    interaction = 8085; content = 8086; mall = 8087; admin = 8088; gateway = 8080
}
$Dependencies = [ordered]@{
    mysql = 3306; redis = 6379; nacos = 8848; seaweed = 8333; sentinel = 8089; seata = 8091
}
$Tracing = [ordered]@{ oap = 12800; skyui = 8090 }
$WebPort = 5173
$SeataConsole = 7091
$CollectorPort = 11800
$WebUrl = "http://localhost:$WebPort"
$ApiBase = "http://127.0.0.1:$($Services.gateway)/api/v1"
$JavaOptions = @('-Xms64m','-Xmx256m','-Dfile.encoding=UTF-8','-Duser.timezone=Asia/Shanghai')

function Get-ServiceNames([string]$Name) {
    if (!$Name) { return $Services.Keys }
    if (!$Services.Contains($Name)) { throw "未知服务 $Name，可选 $($Services.Keys -join ', ')" }
    return $Name.ToLowerInvariant()
}

function Get-AppJar([string]$Name) {
    $version = ([xml](Get-Content -LiteralPath "$ProjectRoot\pom.xml" -Raw -Encoding UTF8)).project.version
    return "valolineup-$Name\target\valolineup-$Name-$version.jar"
}

function Get-ComponentPort([string]$Name) {
    if ($Name -eq 'web') { return $WebPort }
    foreach ($group in $Services,$Dependencies,$Tracing) {
        if ($group.Contains($Name)) { return $group[$Name] }
    }
    throw "没有配置组件 $Name"
}

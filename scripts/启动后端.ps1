param([switch]$SkyWalking)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'

$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }
$mw = 'D:\microServiceMiddleWare'
$runtime = Join-Path $root 'runtime'
$logs = Join-Path $runtime 'logs'
$pids = Join-Path $runtime 'pids'
New-Item -ItemType Directory -Force -Path $logs, $pids | Out-Null

function Test-Port([int]$port, [int]$timeoutMs = 500) {
  try {
    $client = New-Object System.Net.Sockets.TcpClient
    $iar = $client.BeginConnect('127.0.0.1', $port, $null, $null)
    $ok = $iar.AsyncWaitHandle.WaitOne($timeoutMs)
    if ($ok -and $client.Connected) { $client.Close(); return $true }
    $client.Close()
    return $false
  } catch {
    return $false
  }
}

function Wait-Port([int]$port, [string]$name, [int]$timeoutSec = 120) {
  for ($i = 0; $i -lt $timeoutSec; $i++) {
    if (Test-Port $port 400) { Write-Host "  [OK] $name :$port"; return $true }
    Start-Sleep -Seconds 1
  }
  Write-Host "  [TIMEOUT] $name :$port"
  return $false
}

Write-Host '=== 1/3 基础设施 ==='

$mysql = Get-Service -Name 'MySQL80' -ErrorAction SilentlyContinue
if ($mysql -and $mysql.Status -ne 'Running') { Start-Service MySQL80 }
if (Test-Port 3306) { Write-Host '  [OK] MySQL :3306' } else { Write-Host '  [FAIL] MySQL 未启动' }

if (-not (Test-Port 6379)) {
  Write-Host '  启动 Redis ...'
  Start-Process -FilePath (Join-Path $mw 'redis\redis-server.exe') `
    -ArgumentList 'redis.windows.conf' -WorkingDirectory (Join-Path $mw 'redis') -WindowStyle Hidden
}
[void](Wait-Port 6379 'Redis' 20)

if (-not (Test-Port 8848)) {
  Write-Host '  启动 Nacos ...'
  Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', (Join-Path $mw 'nacos\bin\startup.cmd'), '-m', 'standalone' `
    -WorkingDirectory (Join-Path $mw 'nacos\bin') -WindowStyle Hidden
}
[void](Wait-Port 8848 'Nacos' 120)

if (-not (Test-Port 8333)) {
  Write-Host '  启动 SeaweedFS ...'
  $weed = Join-Path $mw 'seaweedfs\weed.exe'
  $dataDir = Join-Path $mw 'seaweedfs\data'
  Start-Process -FilePath $weed -ArgumentList @(
    'server', "-dir=$dataDir", '-ip=127.0.0.1', '-filer', '-s3',
    '-s3.port=8333', '-master.port=9333', '-volume.port=9334',
    '-filer.port=8888', '-volume.max=100'
  ) -WindowStyle Hidden
}
[void](Wait-Port 8333 'SeaweedFS' 60)

# Sentinel Dashboard（8089）与 Seata Server（8091 / 控制台 7091）
if (-not (Test-Port 8089)) {
  $sentinelJar = Join-Path $mw 'sentinel\sentinel-dashboard-1.8.8.jar'
  if (Test-Path -LiteralPath $sentinelJar) {
    Write-Host '  启动 Sentinel Dashboard ...'
    Start-Process -FilePath 'java' -ArgumentList @(
      '-Dserver.port=8089', '-Dcsp.sentinel.dashboard.server=127.0.0.1:8089',
      '-Dproject.name=sentinel-dashboard', '-jar', $sentinelJar
    ) -WindowStyle Hidden
  }
}
[void](Wait-Port 8089 'Sentinel' 60)

if (-not (Test-Port 8091)) {
  $seataBat = Join-Path $mw 'seata\bin\seata-server.bat'
  if (Test-Path -LiteralPath $seataBat) {
    Write-Host '  启动 Seata Server ...'
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $seataBat, '-p', '8091', '-m', 'file' `
      -WorkingDirectory (Join-Path $mw 'seata\bin') -WindowStyle Hidden
  }
}
[void](Wait-Port 8091 'Seata' 60)
Write-Host ''
if ($SkyWalking) { Write-Host '  [SkyWalking] 已启用 agent，链路数据上报 127.0.0.1:11800' }
Write-Host '=== 2/3 业务服务 ==='

$services = @(
  @{ name = 'catalog';     port = 8083 },
  @{ name = 'lineup';      port = 8084 },
  @{ name = 'user';        port = 8082 },
  @{ name = 'auth';        port = 8081 },
  @{ name = 'interaction'; port = 8085 },
  @{ name = 'content';     port = 8086 },
  @{ name = 'mall';        port = 8087 },
  @{ name = 'admin';       port = 8088 },
  @{ name = 'gateway';     port = 8080 }
)

foreach ($s in $services) {
  if (Test-Port $s.port 300) {
    Write-Host "  [SKIP] $($s.name) 已在 :$($s.port) 运行"
    continue
  }
  # 用相对路径传 -jar：项目目录含中文，绝对路径经 Start-Process 传给 java 会乱码
  $relJar = "valolineup-{0}\target\valolineup-{0}-0.1.0-SNAPSHOT.jar" -f $s.name
  if (-not (Test-Path -LiteralPath (Join-Path $root $relJar))) {
    Write-Host "  [MISS] $($s.name) 缺少 jar，先执行 构建.cmd"
    continue
  }
  $logFile = Join-Path $logs ("{0}.log" -f $s.name)
  $jvmArgs = @()
  if ($SkyWalking) {
    # 网关用带 spring-cloud-gateway 插件的专用 agent，普通服务用标准 agent
    if ($s.name -eq 'gateway') {
      $agentJar = Join-Path $mw 'skywalking-agent\gateway-agent\skywalking-agent.jar'
    } else {
      $agentJar = Join-Path $mw 'skywalking-agent\distribution-9.5.0\skywalking-agent\skywalking-agent.jar'
    }
    if (Test-Path -LiteralPath $agentJar) {
      $jvmArgs += "-javaagent:$agentJar"
      $jvmArgs += "-Dskywalking.agent.service_name=valolineup-$($s.name)"
      $jvmArgs += "-Dskywalking.collector.backend_service=127.0.0.1:11800"
    }
  }
  $argList = $jvmArgs + @('-Xms64m', '-Xmx256m', '-Dfile.encoding=UTF-8', '-Duser.timezone=Asia/Shanghai', '-jar', $relJar)
  $p = Start-Process -FilePath 'java' -ArgumentList $argList -WorkingDirectory $root `
    -RedirectStandardOutput $logFile -RedirectStandardError ($logFile + '.err') -WindowStyle Hidden -PassThru
  Set-Content -LiteralPath (Join-Path $pids ("{0}.pid" -f $s.name)) -Value $p.Id
  Write-Host "  [START] $($s.name) pid=$($p.Id)"
  for ($w = 0; $w -lt 90; $w++) {
    if (Test-Port $s.port 300) { Write-Host "  [OK] $($s.name) :$($s.port)"; break }
    if ($p.HasExited) { Write-Host "  [EXIT] $($s.name) 进程退出，见 runtime\logs\$($s.name).log"; break }
    Start-Sleep -Seconds 1
  }
}

Write-Host ''
Write-Host '=== 3/3 健康检查 ==='
$targets = @(
  @{ name = 'gateway';    port = 8080 },
  @{ name = 'auth';       port = 8081 },
  @{ name = 'user';       port = 8082 },
  @{ name = 'catalog';    port = 8083 },
  @{ name = 'lineup';     port = 8084 },
  @{ name = 'interaction';port = 8085 },
  @{ name = 'content';    port = 8086 },
  @{ name = 'mall';       port = 8087 },
  @{ name = 'admin';      port = 8088 }
)
foreach ($t in $targets) {
  $up = Test-Port $t.port 400
  $mark = if ($up) { 'UP  ' } else { 'DOWN' }
  Write-Host ("  {0} {1,-12} :{2}" -f $mark, $t.name, $t.port)
}
Write-Host ''
Write-Host '网关入口: http://127.0.0.1:8080'
Write-Host '地图接口: http://127.0.0.1:8080/api/v1/catalog/maps'
Write-Host '点位接口: http://127.0.0.1:8080/api/v1/lineups?size=3'



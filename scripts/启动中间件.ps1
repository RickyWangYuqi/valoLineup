param([switch]$NoSkyWalking)
# ============================================================================
#  无畏点位库 · 启动中间件（双击即可，默认连 SkyWalking 一起起）
#
#  默认行为：启动 MySQL / Redis / Nacos / SeaweedFS / Sentinel / Seata / SkyWalking，
#            不启动任何业务服务，也不占用 8080–8088（业务服务请在 IDEA 里起）。
#            已启动的会自动跳过，可重复双击。
#
#  双击想跳过 SkyWalking（省内存）：命令行执行
#            scripts\启动中间件.cmd -NoSkyWalking
#
#  控制台：
#            Nacos      http://127.0.0.1:8848/nacos/    （无需登录）
#            Sentinel   http://127.0.0.1:8089/          （已关闭登录，直接进）
#            Seata      http://127.0.0.1:7091/          （seata / seata）
#            SkyWalking http://localhost:8090            （无需登录，需业务服务上报后才有数据）
#
#  两个容易踩的坑（本脚本已处理）：
#   1) OAP 不用 bin\oapService.bat 启动——它内部 `start` 会另开一个
#      标题为 Skywalking-Collector 的窗口，那个窗口一关 OAP 就没了，8090 会一直转圈。
#      这里改为直接以隐藏的 java 进程拉起，不产生窗口。
#   2) OAP 的 health-checker 模块必须启用（config\application.yml 里
#      health-checker.selector 为 default），否则 /healthcheck 返回 404，
#      SkyWalking UI 的健康检查永远过不去，页面同样一直 loading。脚本末尾会自检这一条。
# ============================================================================
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'

$mw = 'D:\microServiceMiddleWare'
$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }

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
  Write-Host "  [TIMEOUT] $name :$port 未就绪，请检查 $mw 下的日志"
  return $false
}

Write-Host ''
Write-Host '=== 无畏点位库 · 启动中间件（不含业务服务）==='
Write-Host "  中间件目录：$mw"
if ($NoSkyWalking) { Write-Host '  本次跳过 SkyWalking（-NoSkyWalking）' }
Write-Host ''

# ---------------------------------------------------------------- 1/7 MySQL
Write-Host '=== 1/7 MySQL（Windows 服务 MySQL80）==='
$mysqlSvc = Get-Service -Name 'MySQL80' -ErrorAction SilentlyContinue
if (-not $mysqlSvc) {
  Write-Host '  [WARN] 未找到服务 MySQL80，请确认 MySQL 已安装；若服务名不同，手工启动即可'
} elseif ($mysqlSvc.Status -ne 'Running') {
  Write-Host '  启动 MySQL80 ...（若提示权限不足，请用管理员身份运行一次本脚本）'
  try { Start-Service MySQL80 } catch { Write-Host "  [WARN] 启动失败：$($_.Exception.Message)" }
}
if (Test-Port 3306) { Write-Host '  [OK] MySQL :3306' } else { Write-Host '  [FAIL] MySQL :3306 未监听' }

# ---------------------------------------------------------------- 2/7 Redis
Write-Host ''
Write-Host '=== 2/7 Redis ==='
if (Test-Port 6379) {
  Write-Host '  [SKIP] 已在 :6379 运行'
} else {
  $redisExe = Join-Path $mw 'redis\redis-server.exe'
  if (Test-Path -LiteralPath $redisExe) {
    Write-Host '  启动 Redis ...'
    Start-Process -FilePath $redisExe -ArgumentList 'redis.windows.conf' `
      -WorkingDirectory (Join-Path $mw 'redis') -WindowStyle Hidden
  } else {
    Write-Host "  [FAIL] 找不到 $redisExe"
  }
}
[void](Wait-Port 6379 'Redis' 20)

# ---------------------------------------------------------------- 3/7 Nacos
Write-Host ''
Write-Host '=== 3/7 Nacos（单机模式，控制台 8848/nacos，免登录）==='
if (Test-Port 8848) {
  Write-Host '  [SKIP] 已在 :8848 运行'
} else {
  $nacosCmd = Join-Path $mw 'nacos\bin\startup.cmd'
  if (Test-Path -LiteralPath $nacosCmd) {
    Write-Host '  启动 Nacos ...'
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $nacosCmd, '-m', 'standalone' `
      -WorkingDirectory (Join-Path $mw 'nacos\bin') -WindowStyle Hidden
  } else {
    Write-Host "  [FAIL] 找不到 $nacosCmd"
  }
}
[void](Wait-Port 8848 'Nacos' 120)

# ---------------------------------------------------------------- 4/7 SeaweedFS
Write-Host ''
Write-Host '=== 4/7 SeaweedFS（S3 8333 / filer 8888）==='
if (Test-Port 8333) {
  Write-Host '  [SKIP] 已在 :8333 运行'
} else {
  $weed = Join-Path $mw 'seaweedfs\weed.exe'
  if (Test-Path -LiteralPath $weed) {
    Write-Host '  启动 SeaweedFS ...'
    Start-Process -FilePath $weed -ArgumentList @(
      'server', "-dir=$(Join-Path $mw 'seaweedfs\data')", '-ip=127.0.0.1', '-filer', '-s3',
      '-s3.port=8333', '-master.port=9333', '-volume.port=9334',
      '-filer.port=8888', '-volume.max=100'
    ) -WindowStyle Hidden
  } else {
    Write-Host "  [FAIL] 找不到 $weed"
  }
}
[void](Wait-Port 8333 'SeaweedFS' 60)

# ---------------------------------------------------------------- 5/7 Sentinel
Write-Host ''
Write-Host '=== 5/7 Sentinel Dashboard（控制台 8089，已关闭登录）==='
if (Test-Port 8089) {
  Write-Host '  [SKIP] 已在 :8089 运行'
} else {
  $sentinelJar = Join-Path $mw 'sentinel\sentinel-dashboard-1.8.8.jar'
  if (Test-Path -LiteralPath $sentinelJar) {
    Write-Host '  启动 Sentinel Dashboard ...'
    # -Dauth.enabled=false：关闭控制台登录页（默认账号 sentinel/sentinel，本地演示不必每次输入）
    Start-Process -FilePath 'java' -ArgumentList @(
      '-Dserver.port=8089', '-Dcsp.sentinel.dashboard.server=127.0.0.1:8089',
      '-Dproject.name=sentinel-dashboard', '-Dauth.enabled=false', '-jar', $sentinelJar
    ) -WindowStyle Hidden
  } else {
    Write-Host "  [WARN] 找不到 $sentinelJar，跳过（不影响业务，只是看不到流控控制台）"
  }
}
[void](Wait-Port 8089 'Sentinel' 60)

# ---------------------------------------------------------------- 6/7 Seata
Write-Host ''
Write-Host '=== 6/7 Seata Server（事务 8091 / 控制台 7091，账号 seata / seata）==='
if (Test-Port 8091) {
  Write-Host '  [SKIP] 已在 :8091 运行'
} else {
  $seataBat = Join-Path $mw 'seata\bin\seata-server.bat'
  if (Test-Path -LiteralPath $seataBat) {
    Write-Host '  启动 Seata Server ...'
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $seataBat, '-p', '8091', '-m', 'file' `
      -WorkingDirectory (Join-Path $mw 'seata\bin') -WindowStyle Hidden
  } else {
    Write-Host "  [WARN] 找不到 $seataBat，跳过（兑换链路会失去全局事务能力）"
  }
}
[void](Wait-Port 8091 'Seata' 60)

# ---------------------------------------------------------------- 7/7 SkyWalking
if (-not $NoSkyWalking) {
  Write-Host ''
  Write-Host '=== 7/7 SkyWalking（OAP 12800 / UI 8090，默认启动，用于看链路拓扑）==='
  $sw = Join-Path $mw 'skywalking'

  if (Test-Port 12800) {
    Write-Host '  [SKIP] OAP 已在 :12800 运行'
  } else {
    if (Test-Path -LiteralPath (Join-Path $sw 'oap-libs')) {
      Write-Host '  启动 OAP（首次约 60–120 秒）...'
      Start-Process -FilePath 'java' -ArgumentList @(
        '-Xms256M', '-Xmx512M', "-Doap.logDir=$sw\logs",
        '-cp', "$sw\config;$sw\oap-libs\*",
        'org.apache.skywalking.oap.server.starter.OAPServerStartUp'
      ) -WorkingDirectory $sw -WindowStyle Hidden
    } else {
      Write-Host "  [WARN] 找不到 $sw\oap-libs"
    }
  }
  [void](Wait-Port 12800 'OAP' 150)

  # 关键自检：/healthcheck 不通的话，8090 会一直转圈
  if (Test-Port 12800) {
    try {
      $h = Invoke-WebRequest -Uri 'http://127.0.0.1:12800/healthcheck' -UseBasicParsing -TimeoutSec 8
      if ($h.StatusCode -eq 200) {
        Write-Host '  [OK] OAP /healthcheck 200（SkyWalking UI 可以正常加载）'
      } else {
        Write-Host ("  [WARN] /healthcheck 返回 " + $h.StatusCode)
      }
    } catch {
      $code = -1
      if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
      Write-Host ("  [WARN] /healthcheck 不可用（HTTP $code）：8090 会一直 loading")
      Write-Host ("        处理：把 $sw\config\application.yml 里 health-checker.selector 改成 default 后重启 OAP")
    }
  }

  if (Test-Port 8090) {
    Write-Host '  [SKIP] UI 已在 :8090 运行'
  } else {
    $webapp = Join-Path $sw 'webapp\skywalking-webapp.jar'
    if (Test-Path -LiteralPath $webapp) {
      Write-Host '  启动 UI ...'
      $cp = "$sw\webapp\skywalking-webapp.jar;$sw\webapp"
      $argLine = 'set SW_SERVER_PORT=8090&& set SW_OAP_ADDRESS=http://127.0.0.1:12800&& ' +
                 "java -Dwebapp.logDir=$sw\logs -cp `"$cp`" org.apache.skywalking.oap.server.webapp.ApplicationStartUp"
      Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $argLine `
        -WorkingDirectory $sw -WindowStyle Hidden
    } else {
      Write-Host "  [WARN] 找不到 $webapp"
    }
  }
  [void](Wait-Port 8090 'SkyWalking UI' 90)
}

# ---------------------------------------------------------------- 汇总
Write-Host ''
Write-Host '=== 中间件状态 ==='
$mwList = @(
  @{ name = 'MySQL';        port = 3306 },
  @{ name = 'Redis';        port = 6379 },
  @{ name = 'Nacos';        port = 8848 },
  @{ name = 'SeaweedFS';    port = 8333 },
  @{ name = 'Sentinel';     port = 8089 },
  @{ name = 'Seata';        port = 8091 },
  @{ name = 'Seata 控制台';  port = 7091 }
)
if (-not $NoSkyWalking) {
  $mwList += @{ name = 'SW OAP';  port = 12800 }
  $mwList += @{ name = 'SW UI';   port = 8090 }
}
$down = 0
foreach ($m in $mwList) {
  $up = Test-Port $m.port 400
  if (-not $up) { $down++ }
  Write-Host ("  {0} {1,-14} :{2}" -f $(if ($up) { 'UP  ' } else { 'DOWN' }), $m.name, $m.port)
}

# 业务端口若被占用，提示先停掉（避免 IDEA 启动时端口冲突）
$busy = @()
foreach ($p in 8080..8088) {
  if (Test-Port $p 300) { $busy += $p }
}
if ($busy.Count -gt 0) {
  Write-Host ''
  Write-Host ("  [提示] 业务端口已被占用：{0}，IDEA 启动对应服务前请先停掉这些进程" -f ($busy -join ', '))
}

Write-Host ''
if ($down -eq 0) {
  Write-Host '中间件已全部就绪，接下来到 IDEA 启动业务服务。'
} else {
  Write-Host "有 $down 个中间件未就绪，请先看上面的 [FAIL]/[TIMEOUT] 提示。"
}

Write-Host ''
Write-Host '=== 控制台入口 ==='
Write-Host '  Nacos       http://127.0.0.1:8848/nacos/    免登录'
Write-Host '  Sentinel    http://127.0.0.1:8089/          已关闭登录，直接进'
Write-Host '  Seata       http://127.0.0.1:7091/          seata / seata'
if ($NoSkyWalking) {
  Write-Host '  SkyWalking  本次未启动（需要拓扑时去掉 -NoSkyWalking 重跑一次）'
} else {
  Write-Host '  SkyWalking  http://localhost:8090           免登录（服务上报后才有数据）'
}
Write-Host '  前端         http://localhost:5173           （需另起前端：scripts\启动前端.cmd）'
Write-Host '  网关         http://127.0.0.1:8080'
Write-Host ''

Write-Host '=== 下一步：在 IDEA 里启动 9 个业务服务 ==='
Write-Host '  启动顺序（按依赖，网关必须最后）：'
Write-Host '    catalog → lineup → user → auth → interaction → content → mall → admin → gateway'
Write-Host ''
Write-Host '  每个服务点对应启动类的 main 方法左侧绿三角（Run）：'
Write-Host '    catalog     :8083  cn.valolineup.catalog.CatalogApplication'
Write-Host '    lineup      :8084  cn.valolineup.lineup.LineupApplication'
Write-Host '    user        :8082  cn.valolineup.user.UserApplication'
Write-Host '    auth        :8081  cn.valolineup.auth.AuthApplication'
Write-Host '    interaction :8085  cn.valolineup.interaction.InteractionApplication'
Write-Host '    content     :8086  cn.valolineup.content.ContentApplication'
Write-Host '    mall        :8087  cn.valolineup.mall.MallApplication'
Write-Host '    admin       :8088  cn.valolineup.admin.AdminApplication'
Write-Host '    gateway     :8080  cn.valolineup.gateway.GatewayApplication'
Write-Host ''
Write-Host '  启动成功的判断（控制台日志）：'
Write-Host '    Tomcat started on port 808x / Netty started on port 8080'
Write-Host '    nacos registry, DEFAULT_GROUP valolineup-xxx ... register finished'
Write-Host '    Started XxxApplication in N seconds'
Write-Host ''
if (-not $NoSkyWalking) {
  Write-Host '  要看 SkyWalking 拓扑：IDEA 的 Run Configuration → VM options 里加'
  Write-Host '    -javaagent:D:\microServiceMiddleWare\skywalking-agent\distribution-9.5.0\skywalking-agent\skywalking-agent.jar'
  Write-Host '    -Dskywalking.agent.service_name=valolineup-<服务名>'
  Write-Host '    -Dskywalking.collector.backend_service=127.0.0.1:11800'
  Write-Host '  网关要换用 gateway-agent 那份 agent。仓库里 .idea\runConfigurations 的 9 个配置已带好这些参数。'
  Write-Host ''
  Write-Host '  打开 http://localhost:8090 → Services / Topology；服务没上报时页面是空的，先起业务服务再刷新。'
} else {
  Write-Host '  需要链路拓扑时，重跑本脚本（不带 -NoSkyWalking）即可补起 OAP 与 UI。'
}
Write-Host ''
Write-Host '  9 个服务起齐后，另开一个窗口跑 scripts\冒烟自检.cmd 自检（15 项）。'
Write-Host ''

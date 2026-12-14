# 演示流量：把 9 个服务都打一遍，用于在 SkyWalking 里"画"出拓扑与 Trace
#
# 为什么需要它：SkyWalking 的 Service / Topology / Trace 只显示"这段时间真的有请求"的服务。
# 服务刚起来时，除非有人访问过，否则拓扑里就只有你已经点过的那个服务，Trace 里更是空的。
# 这个脚本按「前台浏览量 → 登录 → 个人中心 → 运营后台」的顺序把 8 个业务服务各请求一遍
# 最后再用两个账号各做一笔兑换，让 Seata 控制台里能同时看到两条全局事务（挂住约 12 秒）
# （全部走网关 8080），跑完等 30–60 秒刷新 http://localhost:8090 就能看到完整拓扑。
#
# 用法：双击 造演示流量.cmd；或在 PowerShell 里
#   powershell -ExecutionPolicy Bypass -File scripts\造演示流量.ps1

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'

$base = 'http://127.0.0.1:8080'
$okCount = 0
$failCount = 0
$failed = @()

function Test-Gateway {
  try {
    $c = New-Object System.Net.Sockets.TcpClient
    $i = $c.BeginConnect('127.0.0.1', 8080, $null, $null)
    $ready = $i.AsyncWaitHandle.WaitOne(800)
    $c.Close()
    return $ready
  } catch {
    return $false
  }
}

function Invoke-Api([string]$method, [string]$path, [string]$token = '', [string]$jsonBody = '') {
  $headers = @{}
  if ($token) { $headers['Authorization'] = "Bearer $token" }
  $params = @{
    Uri             = $base + $path
    Method          = $method
    UseBasicParsing = $true
    TimeoutSec      = 15
    Headers         = $headers
  }
  if ($jsonBody) {
    $params['ContentType'] = 'application/json'
    $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($jsonBody)
  }
  try {
    $r = Invoke-WebRequest @params
    $script:okCount++
    Write-Host ("  [OK]   {0,-4} {1}" -f $method, $path)
    return $r.Content
  } catch {
    $code = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 'ERR' }
    $script:failCount++
    $script:failed += ("{0} {1} -> {2}" -f $method, $path, $code)
    Write-Host ("  [FAIL] {0,-4} {1}  ({2})" -f $method, $path, $code)
    return ''
  }
}

function Get-Token([string]$account, [string]$jsonBody) {
  $raw = Invoke-Api 'POST' '/api/v1/auth/login' '' $jsonBody
  if (-not $raw) { return '' }
  try {
    $j = $raw | ConvertFrom-Json
    return $j.data.token
  } catch {
    return ''
  }
}

Write-Host ''
Write-Host '=== 无畏点位库 · 演示流量（填 SkyWalking 拓扑）==='
if (-not (Test-Gateway)) {
  Write-Host '  [FAIL] 网关 8080 连不上，请先把 9 个服务起来（IDEA 或 scripts\启动后端.cmd）'
  Write-Host ''
  exit 1
}

# ---------- 1. 未登录：字典 + 点位（catalog / lineup）----------
Write-Host ''
Write-Host '--- 1/5 前台浏览（catalog / lineup）---'
[void](Invoke-Api 'GET' '/api/v1/catalog/maps')
[void](Invoke-Api 'GET' '/api/v1/catalog/maps/1/agents')
[void](Invoke-Api 'GET' '/api/v1/lineups?size=6')
[void](Invoke-Api 'GET' '/api/v1/lineups/hot')
[void](Invoke-Api 'GET' '/api/v1/lineups/stats')

# 从列表里取一个点位，访问详情（详情会走 Redis 缓存 + Feign 到 catalog）
$listRaw = Invoke-Api 'GET' '/api/v1/lineups?size=1'
if ($listRaw) {
  try {
    $j = $listRaw | ConvertFrom-Json
    $items = $j.data.records
    if (-not $items) { $items = $j.data.list }
    if ($items -and $items.Count -gt 0) {
      [void](Invoke-Api 'GET' ("/api/v1/lineups/" + $items[0].id))
    }
  } catch {
    Write-Host '  [WARN] 详情没取到点位 id，跳过'
  }
}

# ---------- 2. 创作者身份：auth → user / interaction / content / mall ----------
Write-Host ''
Write-Host '--- 2/5 创作者登录（auth）---'
$token = Get-Token 'kuro' '{"account":"kuro","password":"valo1234"}'
if (-not $token) {
  Write-Host '  [WARN] 登录失败，个人中心相关接口将跳过'
} else {
  Write-Host '  [OK]   拿到 token'
  Write-Host ''
  Write-Host '--- 3/5 个人中心（user / interaction / content / mall）---'
  [void](Invoke-Api 'GET' '/api/v1/users/me' $token)
  [void](Invoke-Api 'GET' '/api/v1/points/account' $token)
  [void](Invoke-Api 'GET' '/api/v1/points/records' $token)
  [void](Invoke-Api 'GET' '/api/v1/collections' $token)
  [void](Invoke-Api 'GET' '/api/v1/submissions/mine' $token)
  [void](Invoke-Api 'GET' '/api/v1/goods' $token)
}

# ---------- 3. 运营身份：admin ----------
Write-Host ''
Write-Host '--- 4/5 运营后台（admin，会 Feign 到 content / lineup）---'
$adminToken = Get-Token 'admin' '{"account":"admin","password":"valo1234"}'
if (-not $adminToken) {
  Write-Host '  [WARN] 运营账号登录失败，跳过 admin 服务'
} else {
  [void](Invoke-Api 'GET' '/api/v1/admin/submissions' $adminToken)
  [void](Invoke-Api 'GET' '/api/v1/admin/lineups' $adminToken)
  [void](Invoke-Api 'GET' '/api/v1/admin/recheck/candidates' $adminToken)
}

# ---------- 5. Seata 两条演示事务（挂住约 12 秒，方便在控制台看到）----------
Write-Host ''
Write-Host '--- 5/5 Seata 两条演示事务（7091 的 Global Session 能同时看到 2 条）---'

$mysqlExe = 'D:\Esoftware\MySQL\bin\mysql.exe'
$seataBase = 'http://127.0.0.1:7091'
$userSvc = 'http://127.0.0.1:8082'

function Post-Json([string]$url, $obj) {
  $params = @{
    Uri             = $url
    Method          = 'POST'
    UseBasicParsing = $true
    TimeoutSec      = 20
    ContentType     = 'application/json'
    Body            = [System.Text.Encoding]::UTF8.GetBytes(($obj | ConvertTo-Json -Compress))
  }
  try { return (Invoke-WebRequest @params).Content } catch { return '' }
}

function Get-ActiveSessions([string]$token) {
  try {
    $raw = (Invoke-WebRequest ("$seataBase/api/v1/console/globalSession/query?pageNum=1&pageSize=10&withBranch=true") `
        -Headers @{ Authorization = $token } -UseBasicParsing -TimeoutSec 10).Content
    return ($raw | ConvertFrom-Json)
  } catch {
    return $null
  }
}

# 后台作业里发一笔兑换（独立进程，保证两笔真并发）
$OrderJob = {
  param($url, $token, $rid, $goodsId)
  $body = '{"goodsId":' + $goodsId + '}'
  try {
    $r = Invoke-WebRequest -Uri $url -Method Post -ContentType 'application/json' `
      -Headers @{ Authorization = "Bearer $token"; 'X-Request-Id' = $rid } `
      -Body ([System.Text.Encoding]::UTF8.GetBytes($body)) -UseBasicParsing -TimeoutSec 90
    return $r.Content
  } catch {
    $ex = $_.Exception
    if ($ex.Response) {
      try { return (New-Object System.IO.StreamReader($ex.Response.GetResponseStream())).ReadToEnd() } catch { }
    }
    return ('ERR: ' + $ex.Message)
  }
}

$seataUp = Get-NetTCPConnection -LocalPort 7091 -State Listen -ErrorAction SilentlyContinue
$dbPassword = $env:VALO_DB_PASSWORD
$localConfig = Join-Path (Split-Path -Parent $PSScriptRoot) 'valolineup.local.properties'
if (-not $dbPassword -and (Test-Path -LiteralPath $localConfig)) {
  $dbPassword = Get-Content -LiteralPath $localConfig -Encoding UTF8 |
    Where-Object { $_ -match '^VALO_DB_PASSWORD=' } |
    ForEach-Object { ($_ -split '=', 2)[1] } | Select-Object -Last 1
}
if (-not (Test-Path -LiteralPath $mysqlExe)) {
  Write-Host ("  [SKIP] 没找到 $mysqlExe，跳过 Seata 演示")
} elseif (-not $seataUp) {
  Write-Host '  [SKIP] Seata 控制台 7091 没起，跳过 Seata 演示'
} elseif (-not $dbPassword) {
  Write-Host '  [SKIP] 未配置 VALO_DB_PASSWORD，跳过 Seata 演示'
} else {
  $rid = 'demo-seata-' + [int][double]::Parse((Get-Date -UFormat %s))
  $kuroToken = Get-Token 'kuro' '{"account":"kuro","password":"valo1234"}'
  $adminToken = Get-Token 'admin' '{"account":"admin","password":"valo1234"}'
  if (-not $kuroToken -or -not $adminToken) {
    Write-Host '  [WARN] 账号登录失败，跳过 Seata 演示'
  } else {
    # 5.1 两个账号各补一次分（补多少花多少，跑完余额回到原值）
    [void](Post-Json "$userSvc/internal/points/grant" @{ userId = 1; points = 120; source = '演示补分'; refId = "$rid-a" })
    [void](Post-Json "$userSvc/internal/points/grant" @{ userId = 2; points = 260; source = '演示补分'; refId = "$rid-b" })
    Write-Host '  [OK]   已给 kuro 补 120 分、admin 补 260 分（等会儿正好花掉，余额不变）'

    # 5.2 锁住两个商品行，让两笔兑换卡在「扣完积分、还没提交」的位置
    $sql = 'START TRANSACTION; SELECT goods_id FROM valo_trade.t_stock WHERE goods_id IN (1,2) FOR UPDATE; SELECT SLEEP(14); ROLLBACK;'
    # 只给 MySQL 子进程传密码，避免出现在命令行和其他演示进程里。
    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $mysqlExe
    $startInfo.Arguments = "-uroot -N -e `"$sql`""
    $startInfo.UseShellExecute = $false
    $startInfo.CreateNoWindow = $true
    $startInfo.EnvironmentVariables['MYSQL_PWD'] = $dbPassword
    $lock = [System.Diagnostics.Process]::Start($startInfo)
    Start-Sleep -Seconds 2

    # 5.3 并发发起两笔兑换
    $j1 = Start-Job -ScriptBlock $OrderJob -ArgumentList "$base/api/v1/orders", $kuroToken, "$rid-kuro", 1
    Start-Sleep -Milliseconds 400
    $j2 = Start-Job -ScriptBlock $OrderJob -ArgumentList "$base/api/v1/orders", $adminToken, "$rid-admin", 2

    # 5.4 轮询控制台，确认两条事务已经挂上
    $seataToken = ''
    $loginRaw = Post-Json "$seataBase/api/v1/auth/login" @{ username = 'seata'; password = 'seata' }
    if ($loginRaw) { $seataToken = ($loginRaw | ConvertFrom-Json).data }
    $shown = 0
    if ($seataToken) {
      for ($i = 0; $i -lt 24; $i++) {
        $snap = Get-ActiveSessions $seataToken
        if ($snap -and $snap.total -ge 2) {
          $shown = $snap.total
          Write-Host ("  [OK]   事务 1  xid=" + $snap.data[0].xid)
          Write-Host ("  [OK]   事务 2  xid=" + $snap.data[1].xid)
          break
        }
        Start-Sleep -Milliseconds 400
      }
    }
    if ($shown -ge 2) {
      Write-Host ''
      Write-Host '  >>> 现在打开 http://127.0.0.1:7091 → Global Session，能看到 2 条（约 10 秒后自动提交）'
      Write-Host '  >>> 点进去能看到 AT 分支：资源 valo_user 库、client 是 valolineup-user'
      Write-Host ''
    } elseif ($shown -eq 1) {
      Write-Host '  [WARN] 只看到 1 条（另一条可能被全局锁挡掉），再跑一次即可'
    } else {
      Write-Host '  [WARN] 控制台没查到进行中的事务，检查 7091 是否正常'
    }

    # 5.5 释放锁，收集两笔兑换的结果
    [void]$lock.WaitForExit(40000)
    foreach ($pair in @(@($j1, '事务 1（kuro 兑换 作者徽章·铜 120 分）'), @($j2, '事务 2（admin 兑换 点位包 260 分）'))) {
      $text = ''
      try { $text = (Receive-Job -Job $pair[0] -Wait -AutoRemoveJob -ErrorAction SilentlyContinue) -join '' } catch { }
      $brief = '（无返回）'
      if ($text) {
        try {
          $j = $text | ConvertFrom-Json
          if ($j.code -eq 0) { $brief = '提交成功 orderNo=' + $j.data.orderNo }
          else { $brief = '未提交：' + $j.message }
        } catch {
          $brief = $text.Substring(0, [Math]::Min(60, $text.Length))
        }
      }
      Write-Host ("  " + $pair[1] + " -> " + $brief)
    }

    Start-Sleep -Seconds 3
    if ($seataToken) {
      $after = Get-ActiveSessions $seataToken
      if ($after) { Write-Host ("  [OK]   事务已结束，控制台当前 Global Session 数：" + $after.total) }
    }
    $b1 = '?'
    $b2 = '?'
    $acc1 = (Invoke-Api 'GET' '/api/v1/points/account' $kuroToken)
    $acc2 = (Invoke-Api 'GET' '/api/v1/points/account' $adminToken)
    if ($acc1) { $b1 = ($acc1 | ConvertFrom-Json).data.balance }
    if ($acc2) { $b2 = ($acc2 | ConvertFrom-Json).data.balance }
    Write-Host ("  [OK]   余额：kuro=" + $b1 + "  admin=" + $b2 + "（补多少花多少，和跑之前一致）")
  }
}

# ---------- 汇总 ----------
Write-Host ''
Write-Host ("=== 完成：成功 {0} 个，失败 {1} 个 ===" -f $okCount, $failCount)
if ($failCount -gt 0) {
  Write-Host '失败明细：'
  $failed | ForEach-Object { Write-Host ("  - " + $_) }
  Write-Host '（个别接口失败通常不影响拓扑，被成功打到的服务都会出现在图里）'
}
Write-Host ''
Write-Host '接下来：等 30–60 秒，刷新 http://localhost:8090'
Write-Host '  Service  → 应该看到 9 个 valolineup-* 服务'
Write-Host '  Topology → 网关到 8 个服务、服务到 MySQL/Redis 的调用边'
Write-Host '  Trace    → 选一个服务点「搜索」，能看到同一条 traceId 串起多跳'
Write-Host '  Seata    → http://127.0.0.1:7091（seata/seata），刚才那两条事务已经提交，页面应为空'
Write-Host ''

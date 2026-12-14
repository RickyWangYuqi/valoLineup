[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'

# 一键自检：冒烟验收脚本，全部通过退出码 0
$Base = 'http://127.0.0.1:8080/api/v1'
$script:results = @()

function Add-Result([string]$name, [bool]$ok, [string]$detail) {
  $script:results += [pscustomobject]@{
    项目 = $name
    结果 = if ($ok) { 'PASS' } else { 'FAIL' }
    详情 = $detail
  }
}

function Invoke-Api {
  param([string]$Method, [string]$Path, $Body, [string]$Token)
  $headers = @{}
  if ($Token) { $headers['Authorization'] = "Bearer $Token" }
  $params = @{
    Uri = $Base + $Path
    Method = $Method
    Headers = $headers
    UseBasicParsing = $true
    TimeoutSec = 15
  }
  if ($Body) {
    $json = $Body | ConvertTo-Json -Depth 8 -Compress
    $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($json)
    $params['ContentType'] = 'application/json; charset=utf-8'
  }
  try {
    $r = Invoke-WebRequest @params
    $text = [System.Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray())
    return [pscustomobject]@{ Status = $r.StatusCode; Body = ($text | ConvertFrom-Json) }
  } catch {
    $resp = $_.Exception.Response
    $status = if ($resp) { [int]$resp.StatusCode } else { 0 }
    $text = $_.ErrorDetails.Message
    if (-not $text -and $resp) {
      $stream = $resp.GetResponseStream()
      $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
      $text = $reader.ReadToEnd()
    }
    $body = $null
    try { $body = $text | ConvertFrom-Json } catch { }
    return [pscustomobject]@{ Status = $status; Body = $body }
  }
}

Write-Host '=== 无畏点位库 · 冒烟自检 ===' -ForegroundColor Cyan

# 1. 网关与字典
$maps = Invoke-Api GET '/catalog/maps'
Add-Result '网关 / 地图字典' ($maps.Body.code -eq 0 -and @($maps.Body.data).Count -ge 8) ("{0} 张地图" -f @($maps.Body.data).Count)

$lineups = Invoke-Api GET '/lineups?size=1'
Add-Result '点位列表' ($lineups.Body.code -eq 0 -and $lineups.Body.data.total -ge 34) ("total={0}" -f $lineups.Body.data.total)

# 2. 检索
$search = Invoke-Api GET ('/lineups?q=' + [uri]::EscapeDataString('A大') + '&size=5')
Add-Result '中文检索 q=A大' ($search.Body.code -eq 0 -and $search.Body.data.total -gt 0) ("命中 {0}" -f $search.Body.data.total)

$pinyin = Invoke-Api GET '/lineups?q=ad&size=5'
Add-Result '拼音检索 q=ad' ($pinyin.Body.code -eq 0 -and $pinyin.Body.data.total -gt 0) ("命中 {0}" -f $pinyin.Body.data.total)

$hot = Invoke-Api GET '/lineups/hot?limit=8'
Add-Result '热门搜索' ($hot.Body.code -eq 0) ("{0} 个热词" -f @($hot.Body.data).Count)

# 3. 详情
$detail = Invoke-Api GET '/lineups/91'
$imgCount = if ($detail.Body -and $detail.Body.data) { @($detail.Body.data.images).Count } else { 0 }
Add-Result '点位详情与截图' ($detail.Body.code -eq 0 -and $imgCount -ge 1) ("{0} 张截图" -f $imgCount)

# 4. 账号与积分
$login = Invoke-Api POST '/auth/login' @{ account = 'kuro'; password = 'valo1234' }
$token = $login.Body.data.token
Add-Result '创作者登录' ($login.Body.code -eq 0 -and $token) 'kuro'

$admin = Invoke-Api POST '/auth/login' @{ account = 'admin'; password = 'valo1234' }
$adminToken = $admin.Body.data.token
Add-Result '管理员登录' ($admin.Body.code -eq 0 -and $adminToken) 'admin'

$points = Invoke-Api GET '/points/account' $null $token
Add-Result '积分账户' ($points.Body.code -eq 0) ("余额 {0}" -f $points.Body.data.balance)

$goods = Invoke-Api GET '/goods' $null $token
Add-Result '积分商城' ($goods.Body.code -eq 0 -and @($goods.Body.data).Count -ge 1) ("{0} 个商品" -f @($goods.Body.data).Count)

# 5. 收藏
$col = Invoke-Api GET '/collections' $null $token
Add-Result '点位夹' ($col.Body.code -eq 0) ("{0} 个分组 / {1} 条收藏" -f @($col.Body.data.groups).Count, $col.Body.data.total)

# 6. 运营
$adminList = Invoke-Api GET '/admin/lineups?size=1' $null $adminToken
Add-Result '运营点位列表' ($adminList.Body.code -eq 0 -and $adminList.Body.data.total -ge 34) ("total={0}" -f $adminList.Body.data.total)

$cand = Invoke-Api GET '/admin/recheck/candidates?mapIds=1' $null $adminToken
Add-Result '版本复核候选' ($cand.Body.code -eq 0 -and @($cand.Body.data).Count -ge 1) ("{0} 条候选" -f @($cand.Body.data).Count)

$deny = Invoke-Api GET '/admin/lineups' $null $token
Add-Result '权限拦截（创作者访问运营）' ($deny.Status -eq 403 -and $deny.Body.code -eq 20003) ("HTTP {0} / {1}" -f $deny.Status, $deny.Body.code)

# 7. 前端
try {
  $web = Invoke-WebRequest -Uri 'http://127.0.0.1:5173/' -UseBasicParsing -TimeoutSec 10
  Add-Result '前端页面' ($web.StatusCode -eq 200) 'http://localhost:5173'
} catch {
  Add-Result '前端页面' $false '前端未启动'
}

$results | Format-Table -AutoSize | Out-String -Width 120 | Write-Host

$failed = @($results | Where-Object { $_.结果 -eq 'FAIL' }).Count
if ($failed -eq 0) {
  Write-Host ("全部通过：{0} 项" -f $results.Count) -ForegroundColor Green
  exit 0
} else {
  Write-Host ("失败 {0} 项 / 共 {1} 项" -f $failed, $results.Count) -ForegroundColor Red
  exit 1
}

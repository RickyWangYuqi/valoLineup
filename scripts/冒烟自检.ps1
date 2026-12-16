[CmdletBinding(PositionalBinding=$false)]
param([switch]$PublicOnly, [switch]$CheckPointsAccount)
. "$PSScriptRoot\lib\Runtime.ps1"
$results = @()
function Add-Result([string]$Title, [bool]$Passed, [string]$Note='') {
    $script:results += [pscustomobject]@{
        项目=$Title; 结果=$(if ($Passed) { 'PASS' } else { 'FAIL' }); 说明=$Note
    }
}

$maps = Invoke-Api '/catalog/maps'
Add-Result '网关与地图' ($maps.Ok -and $maps.Data.Count -gt 0) "$($maps.Data.Count) 张"
$sample = Get-DemoSample
Add-Result '点位列表' ($sample.Total -gt 0) "$($sample.Total) 条"
if ($sample.Suppressed) {
    # 从实际标题和区域选中文及对应的首字母，找不到常见片段时保留原检索用例。
    $words = [ordered]@{ 'A大'='ad'; 'B大'='bd'; '防守'='fs'; '进攻'='jg'; '前点'='qd'; '后点'='hd'; '包点'='bd'; '中路'='zl'; '烟'='y'; '箭'='j'; '点'='d'; '眼'='y' }
    $term = 'A大'
    foreach ($word in $words.Keys) {
        if (("$($sample.Item.title) $($sample.Item.area)").Contains($word)) { $term = $word; break }
    }
    foreach ($query in $term,$words[$term]) {
        $reply = Invoke-Api ("/lineups?q=" + [uri]::EscapeDataString($query) + '&size=5') -Headers @{'X-Record-Search'='false'}
        Add-Result "检索 $query" ($reply.Ok -and $reply.Record -eq 'false' -and $reply.Data.total -gt 0) "命中 $($reply.Data.total)"
    }
} else {
    Add-Result '中文检索' $false '当前服务未确认跳过统计，未发送关键词。请重新构建并启动点位服务'
    Add-Result '拼音检索' $false '未发送关键词，防止污染热搜'
}
$hot = Invoke-Api '/lineups/hot?limit=8'
Add-Result '热门搜索' ($hot.Ok -and $null -ne $hot.Data) "$($hot.Data.Count) 个热词"
$detail = Invoke-Api "/lineups/$($sample.Item.id)"
Add-Result '点位详情与截图' ($detail.Ok -and $detail.Data.images.Count -gt 0 -and (Test-ImageObject $detail.Data.images[0].objectKey)) "点位 $($sample.Item.id)，验证首图"
Add-Result '前端页面' (Test-Component 'web') $WebUrl
if (!$PublicOnly) {
    $player = $null
    $admin = $null
    try { $player = Get-DemoLogin USER } catch { Write-Warning $_.Exception.Message }
    try { $admin = Get-DemoLogin ADMIN } catch { Write-Warning $_.Exception.Message }
    Add-Result '创作者登录' ([bool]$player)
    Add-Result '运营登录' ([bool]$admin)
    if ($player) {
        # /points/account 对全新账号会初始化积分账户。默认从个人信息读取积分。
        if ($CheckPointsAccount) {
            $points = Invoke-Api '/points/account' $player.token
            Add-Result '积分账户' ($points.Ok -and $null -ne $points.Data.balance)
        } else {
            $me = Invoke-Api '/users/me' $player.token
            Add-Result '个人信息与积分' ($me.Ok -and $null -ne $me.Data.points)
        }
        $goods = Invoke-Api '/goods' $player.token
        Add-Result '积分商城' ($goods.Ok -and $goods.Data.Count -gt 0)
        $groups = Invoke-Api '/collections' $player.token
        Add-Result '点位夹' ($groups.Ok -and $null -ne $groups.Data.total)
        $deny = Invoke-Api '/admin/lineups' $player.token
        Add-Result '运营权限拦截' ($deny.Status -eq 403 -and $deny.Code -eq 20003) "HTTP $($deny.Status)"
    }
    if ($admin) {
        $rows = Invoke-Api '/admin/lineups?size=1' $admin.token
        Add-Result '运营点位列表' ($rows.Ok -and $rows.Data.total -gt 0)
        $review = Invoke-Api "/admin/recheck/candidates?mapIds=$($sample.Item.mapId)" $admin.token
        Add-Result '版本复核候选' ($review.Ok -and $null -ne $review.Data) "$($review.Data.Count) 条候选"
    }
}
$results | Format-Table -AutoSize | Out-String -Width 140 | Write-Host
$failed = @($results | Where-Object 结果 -eq 'FAIL').Count
if ($failed) { throw "已检查 $($results.Count) 项，失败 $failed 项。登录失败时跳过该身份的后续检查。" }
Write-Host "全部通过：$($results.Count) 项" -ForegroundColor Green

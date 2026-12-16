# 仅用于独占的可重置演示库。两笔真实订单相互独立，锁持有事务回滚不会撤销订单。
[CmdletBinding(PositionalBinding=$false)]
param(
    [switch]$Execute, [switch]$GrantShortfall, [switch]$HoldStock, [switch]$Observe,
    [ValidateRange(1,2147483647)][int]$FirstGoodsId=1,
    [ValidateRange(1,2147483647)][int]$SecondGoodsId=2
)
. "$PSScriptRoot\..\lib\Runtime.ps1"
if ($FirstGoodsId -eq $SecondGoodsId) { throw '请指定两件不同的有库存商品' }
if (!(Test-Component seata)) { throw 'Seata 服务及控制台需要先就绪' }
$users = @((Get-DemoLogin USER),(Get-DemoLogin SECOND))
if (!$users[0].userId -or !$users[1].userId -or $users[0].userId -eq $users[1].userId) {
    throw '需要两个不同的普通演示账号'
}
$goods = Invoke-Api '/goods' $users[0].token
if (!$goods.Ok) { throw '读取商品失败' }
$batch = 'demo-' + [Guid]::NewGuid().ToString('N')
$ids = @($FirstGoodsId,$SecondGoodsId)
$plan = foreach ($i in 0,1) {
    $me = Invoke-Api '/users/me' $users[$i].token
    $item = $goods.Data | Where-Object id -eq $ids[$i]
    if (!$me.Ok -or $null -eq $me.Data.points -or $me.Data.id -ne $users[$i].userId -or $item.stock -le 0 -or $item.points -le 0) {
        throw '账号、积分或库存不满足演示条件'
    }
    [pscustomobject]@{
        UserId=$me.Data.id; GoodsId=$ids[$i]; Stock=$item.stock; Price=$item.points
        Balance=$me.Data.points; Shortfall=[Math]::Max(0,[int]$item.points-[int]$me.Data.points)
    }
}
$plan | Format-Table | Out-Host
if (!$Execute) {
    Write-Host '当前为预览，仅登录并读取。未补分、未锁库、未下单。真实演示需显式 -Execute 并再次确认。'
    return
}
if (!$GrantShortfall -and ($plan | Where-Object Shortfall -gt 0)) { throw '余额不够。请先准备积分或显式允许 -GrantShortfall' }
if ($GrantShortfall -and ($plan | Where-Object Shortfall -gt 1000)) { throw '演示自动补分每人最多 1000 分' }
if ($Observe) { $consoleToken = Get-DemoLogin SEATA }
if ($HoldStock) {
    $mysql = (Get-Command mysql.exe -ErrorAction Stop).Source
    $dbUser = $env:VALO_DEMO_DB_USER
    $secret = $env:VALO_DB_PASSWORD
    if (!$dbUser -or $dbUser -notmatch '^[a-zA-Z0-9_.-]+$' -or !$secret) {
        throw '锁库存演示需单独设置 VALO_DEMO_DB_USER 和 VALO_DB_PASSWORD，仅限本机独立数据库。'
    }
}
Write-Warning "将真实兑换两件商品。补差额=$GrantShortfall，锁库存约14秒=$HoldStock。可能新增流水、订单、永久扣库存或只成功一笔。"
if ((Read-Host '确认已核对演示库、商品和用户编号，请输入 REDEEM 继续') -cne 'REDEEM') {
    Write-Host '已取消，未执行交易'
    return
}
Write-Host "核对批次 $batch"
$jobs = @()
$locker = $null
try {
    if ($GrantShortfall) {
        foreach ($row in $plan) {
            if ($row.Shortfall -eq 0) { continue }
            $grant = Invoke-Api '/internal/points/grant' -Base "http://127.0.0.1:$($Services.user)" -Body @{
                userId=$row.UserId; points=$row.Shortfall; source='演示补分'; refId="$batch-$($row.UserId)"
            }
            if (!$grant.Ok) { throw '补分结果异常，请先查流水，先前的补分不会自动撤销' }
        }
    }
    if ($HoldStock) {
        $query = "START TRANSACTION; SELECT goods_id FROM valo_trade.t_stock WHERE goods_id IN ($FirstGoodsId,$SecondGoodsId) FOR UPDATE; SELECT SLEEP(14); ROLLBACK;"
        $info = [Diagnostics.ProcessStartInfo]::new()
        $info.FileName = $mysql
        $info.Arguments = "--no-defaults -h127.0.0.1 -P$($Dependencies.mysql) -u$dbUser -N -e `"$query`""
        $info.UseShellExecute = $false
        $info.CreateNoWindow = $true
        $info.EnvironmentVariables['MYSQL_PWD'] = $secret
        $locker = [Diagnostics.Process]::Start($info)
        if ($locker.WaitForExit(1500)) { throw '库存锁定提前退出，未下单，请核对已补积分' }
    }
    foreach ($i in 0,1) {
        $jobs += Start-Job -ArgumentList "$PSScriptRoot\..\lib\Runtime.ps1",$users[$i].token,$ids[$i],"$batch-$i" -ScriptBlock {
            param($runtime,$token,$goodsId,$rid)
            . $runtime
            $r = Invoke-Api '/orders' $token @{goodsId=$goodsId} -Headers @{'X-Request-Id'=$rid} -TimeoutSec 90
            [pscustomobject]@{ Ok=$r.Ok; Order=$r.Data.orderNo; Code=$r.Code; Request=$rid }
        }
    }
    if ($Observe) {
        $seen = 0
        for ($i=0; $i -lt 20; $i++) {
            $snapshot = Invoke-Api '/console/globalSession/query?pageNum=1&pageSize=10&withBranch=true' -Base "http://127.0.0.1:$SeataConsole/api/v1" -Headers @{Authorization=$consoleToken} -TimeoutSec 3
            $seen = [Math]::Max($seen,[int]$snapshot.Data.total)
            if ($seen -ge 2 -or !($jobs | Where-Object State -eq 'Running')) { break }
            Start-Sleep -Milliseconds 400
        }
        Write-Host "控制台观察到的全局会话峰值 $seen，按时间核对本批事务。"
    }
    $orders = @($jobs | Receive-Job -Wait)
    $orders | Select-Object Request,Ok,Code,Order | Format-Table | Out-Host
    if ($orders.Count -ne 2 -or ($orders | Where-Object { !$_.Ok -or !$_.Order })) {
        throw '至少一笔未确认成功。请核对订单、积分和库存，不要直接重跑。'
    }
    foreach ($u in $users) {
        $after = Invoke-Api '/users/me' $u.token
        if ($after.Ok) { Write-Host "用户 $($u.userId) 当前余额 $($after.Data.points)" }
    }
} finally {
    if ($locker) { [void]$locker.WaitForExit(30000); $locker.Dispose() }
    $jobs | Remove-Job -Force -ErrorAction SilentlyContinue
}

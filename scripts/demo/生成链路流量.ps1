[CmdletBinding(PositionalBinding=$false)]
param([switch]$PublicOnly)
. "$PSScriptRoot\..\lib\Runtime.ps1"
if (!(Test-Catalog)) { throw '网关地图接口未就绪，请先检查服务状态' }
if (!(Test-Component 'oap')) { Write-Warning 'OAP 未就绪。本次仍可检查接口，但可能没有追踪记录。' }
$sample = Get-DemoSample
$counts = @{ ok=0; failed=0 }
function Send-Read([string]$Path, [string]$Token) {
    $reply = Invoke-Api $Path $Token
    if ($reply.Ok) {
        $counts.ok++
        Write-Host "[OK] GET $Path"
    } else {
        $counts.failed++
        Write-Warning "GET $Path HTTP $($reply.Status) 业务码 $($reply.Code)"
    }
}
foreach ($path in '/catalog/maps',"/catalog/maps/$($sample.Item.mapId)/agents",'/lineups?size=6','/lineups/hot','/lineups/stats',"/lineups/$($sample.Item.id)") {
    Send-Read $path
}
if (!$PublicOnly) {
    $player = Get-DemoLogin USER
    foreach ($path in '/users/me','/collections','/submissions/mine','/goods') { Send-Read $path $player.token }
    $operator = Get-DemoLogin ADMIN
    foreach ($path in '/admin/submissions','/admin/lineups',"/admin/recheck/candidates?mapIds=$($sample.Item.mapId)") { Send-Read $path $operator.token }
}
Write-Host "业务读取成功 $($counts.ok) 项，失败 $($counts.failed) 项。不含预检和登录。"
if ($counts.failed) { throw '有业务请求失败，请核对上面的路径和业务码' }
Write-Host "请等待数据上报后打开 http://localhost:$($Tracing.skyui) 查看拓扑。此脚本不执行兑换。"

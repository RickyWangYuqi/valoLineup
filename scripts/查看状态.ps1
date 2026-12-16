[CmdletBinding(PositionalBinding=$false)]
param([switch]$SkyWalking)
. "$PSScriptRoot\lib\Runtime.ps1"

$problems = @()
foreach ($key in @($Dependencies.Keys) + @($Services.Keys) + @('web') + @($Tracing.Keys)) {
    $port = Get-ComponentPort $key
    $listening = Test-Port $port
    $optional = $Tracing.Contains($key) -and !$SkyWalking
    $state = if (!$listening) { '未监听' } elseif (Test-Component $key) { '通过' } else { '未就绪' }
    $scope = if ($Services.Contains($key)) { 'Actuator' }
             elseif ($key -in 'oap','web','nacos') { 'HTTP' }
             else { 'TCP' }
    if ($SkyWalking -and $Services.Contains($key) -and $state -eq '通过') {
        $scope = '健康 + Agent'
        if (!(Test-TraceAgent $key)) { $state = '未确认 Agent' }
    }
    $owner = '外部/未知'
    try {
        $managed = Get-ManagedProcess $key
        if ($managed) { $owner = "登记 PID=$($managed.Id)" }
        elseif (!$listening) { $owner = '-' }
    } catch { $owner = '登记已失效' }
    if ($optional) { $scope += ' 可选' }
    elseif ($state -ne '通过') { $problems += $key }
    Write-Host ("{0,-13} :{1,-6} {2,-12} {3,-7} {4}" -f $key,$port,$scope,$state,$owner)
}
foreach ($p in $SeataConsole,$CollectorPort) {
    $label = if ($p -eq $SeataConsole) { 'Seata 控制台' } else { 'SkyWalking 接收' }
    if (Test-Port $p) { Write-Host "[TCP] $label :$p 已监听" }
    else { Write-Host "[TCP] $label :$p 未监听" }
}
$maps = Invoke-Api '/catalog/maps' -TimeoutSec 6
$list = Invoke-Api '/lineups?size=1' -TimeoutSec 6
if ($maps.Ok -and $maps.Data.Count) { Write-Host "[OK] 地图 $($maps.Data.Count) 张" }
else { $problems += '网关地图接口' }
if ($list.Ok -and $null -ne $list.Data.total) { Write-Host "[OK] 上架点位 $($list.Data.total) 条" }
else { $problems += '网关点位接口' }
if ($problems.Count) { throw "检查未通过：$($problems -join ', ')。请查看 $LogDir" }
Write-Host "[OK] 必需检查已通过。TCP 只表示端口可达，业务验证请用冒烟自检。"

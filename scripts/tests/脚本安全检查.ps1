# 独立运行，只在本脚本作用域模拟进程和端口。不会启动、停止服务或读取真实 PID。
[CmdletBinding()]
param()
. "$PSScriptRoot\..\lib\Runtime.ps1"

function Assert-Rejected([scriptblock]$Action, [string]$Expected) {
    try { & $Action }
    catch {
        if ($_.Exception.Message -notmatch $Expected) { throw }
        return
    }
    throw "未按预期拒绝操作，期望信息包含 $Expected"
}

if (@(Get-ServiceNames).Count -ne 9 -or (Get-ServiceNames 'INTERACTION') -ne 'interaction') {
    throw '服务选择异常'
}
Assert-Rejected { Get-ServiceNames 'unknown' } '未知服务'
if ((Get-BackendStopOrder)[0] -ne 'gateway') { throw '应先停止网关' }

& {
    $fake = [pscustomobject]@{ Id=123; Handle=1; StartTime=[DateTime]::UtcNow }
    $data = @{
        name='interaction'; port=8085; root=$ProjectRoot; id=$fake.Id
        started=$fake.StartTime.ToFileTimeUtc().ToString()
        exe='java.exe'; command=(Get-CommandDigest 'java -jar app.jar')
    }
    $hasOwner = $false
    $listener = 123
    function Test-Path($LiteralPath) { return ($hasOwner -or $LiteralPath -like '*.pid') }
    function Get-Content($LiteralPath, [switch]$Raw, $Encoding) { $data | ConvertTo-Json }
    function Get-Process($Id) { return $fake }
    function Get-ProcessInfo($Id) { [pscustomobject]@{ ExecutablePath='java.exe'; CommandLine='java -jar app.jar' } }
    function Get-ListenerIds($Port) { return $listener }
    function Test-Port($Port) { return ($Port -eq 8085) }
    function Stop-Components { throw '不应执行中间件停止' }

    if (Get-ManagedProcess interaction) { throw '不得仅凭旧 PID 接管进程' }
    $hasOwner = $true
    Stop-ManagedProcess interaction -Preview
    $listener = 456
    Assert-Rejected { Stop-ManagedProcess interaction -Preview } '监听进程不符'
    foreach ($field in 'started','exe','command','root','port','name') {
        $original = $data[$field]
        $data[$field] = '0'
        Assert-Rejected { Get-ManagedProcess interaction } '身份改变|项目不匹配'
        $data[$field] = $original
    }
    Assert-Rejected { Stop-Dependencies } '保留中间件'
}
Write-Host '[OK] 服务选择、停止顺序、旧版 PID、进程身份、端口归属及中间件保护检查通过。'

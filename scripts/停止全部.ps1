[CmdletBinding(PositionalBinding=$false)]
param([switch]$KeepMiddleware, [switch]$Preview)
. "$PSScriptRoot\lib\Runtime.ps1"
$names = @('web') + @(Get-BackendStopOrder)
Invoke-ManagedChange {
    Stop-Components $names -Preview:$Preview
    if (!$KeepMiddleware) { Stop-Dependencies -Preview:$Preview }
}
Write-Host '仅处理本项目登记且身份匹配的进程。MySQL 和外部进程保留。'

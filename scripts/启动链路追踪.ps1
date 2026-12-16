[CmdletBinding(PositionalBinding=$false)]
param()
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange { Start-Tracing }
Write-Host '这里只启动追踪平台。业务服务需在首次启动时指定 -SkyWalking 或在 IDEA 中配置 Agent。'

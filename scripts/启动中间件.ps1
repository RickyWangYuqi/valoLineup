[CmdletBinding(PositionalBinding=$false)]
param([switch]$NoSkyWalking)
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange {
    Start-Dependencies
    if (!$NoSkyWalking) { Start-Tracing }
}
Write-Host "IDEA 启动顺序：$($Services.Keys -join ' → ')"
foreach ($key in $Services.Keys) {
    if (Test-Port $Services[$key]) { Write-Warning "$key 端口 $($Services[$key]) 已被占用，避免重复启动" }
}
if (!$NoSkyWalking) { Write-Host '追踪需在 IDEA 配置 Agent，或用 启动后端.cmd -SkyWalking 启动 JAR。' }

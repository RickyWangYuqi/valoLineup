[CmdletBinding(PositionalBinding=$false)]
param([switch]$SkyWalking)
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange {
    Start-Backend -SkyWalking:$SkyWalking
    Start-Web
}

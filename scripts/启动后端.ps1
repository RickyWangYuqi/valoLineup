[CmdletBinding(PositionalBinding=$false)]
param([ValidateNotNullOrEmpty()][string]$Service, [switch]$SkyWalking)
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange { Start-Backend -Service $Service -SkyWalking:$SkyWalking }

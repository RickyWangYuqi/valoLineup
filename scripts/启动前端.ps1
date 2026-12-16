[CmdletBinding(PositionalBinding=$false)]
param()
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange { Start-Web }

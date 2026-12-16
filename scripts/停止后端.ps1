[CmdletBinding(PositionalBinding=$false)]
param([ValidateNotNullOrEmpty()][string]$Service, [switch]$Preview)
. "$PSScriptRoot\lib\Runtime.ps1"
$names = @(if ($Service) { Get-ServiceNames $Service } else { Get-BackendStopOrder })
Invoke-ManagedChange { Stop-Components $names -Preview:$Preview }

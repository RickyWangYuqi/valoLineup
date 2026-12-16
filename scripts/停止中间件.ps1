[CmdletBinding(PositionalBinding=$false)]
param([switch]$Preview)
. "$PSScriptRoot\lib\Runtime.ps1"
Invoke-ManagedChange {
    Stop-Dependencies -Preview:$Preview
}
Write-Host '始终保留 MySQL 和外部进程。'

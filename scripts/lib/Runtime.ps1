$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
. "$PSScriptRoot\Config.ps1"
. "$PSScriptRoot\Network.ps1"
. "$PSScriptRoot\Process.ps1"
. "$PSScriptRoot\Middleware.ps1"
. "$PSScriptRoot\Services.ps1"
. "$PSScriptRoot\Api.ps1"

# 同一台开发机的入口共用端口，禁止两个窗口同时改写运行记录。
function Invoke-ManagedChange([scriptblock]$Action) {
    $lock = [Threading.Mutex]::new($false,'Local\ValoLineup.ScriptManager')
    try {
        try { $acquired = $lock.WaitOne(0) } catch [Threading.AbandonedMutexException] { $acquired = $true }
        if (!$acquired) { throw '另一窗口正在启停项目，请稍后再试' }
        try { & $Action } finally { $lock.ReleaseMutex() }
    } finally { $lock.Dispose() }
}

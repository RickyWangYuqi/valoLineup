[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'

$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }
$web = Join-Path $root 'web'
$logs = Join-Path $root 'runtime\logs'
$pids = Join-Path $root 'runtime\pids'
New-Item -ItemType Directory -Force -Path $logs, $pids | Out-Null

function Test-Port([int]$port) {
  try {
    $c = New-Object System.Net.Sockets.TcpClient
    $i = $c.BeginConnect('127.0.0.1', $port, $null, $null)
    $ok = $i.AsyncWaitHandle.WaitOne(400)
    if ($ok -and $c.Connected) { $c.Close(); return $true }
    $c.Close(); return $false
  } catch { return $false }
}

if (Test-Port 5173) {
  Write-Host '  [SKIP] 前端已在 :5173 运行'
} else {
  $log = Join-Path $logs 'web.log'
  $p = Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', 'npm run dev' -WorkingDirectory $web `
    -RedirectStandardOutput $log -RedirectStandardError ($log + '.err') -WindowStyle Hidden -PassThru
  Set-Content -LiteralPath (Join-Path $pids 'web.pid') -Value $p.Id
  Write-Host "  [START] 前端 pid=$($p.Id)"
  for ($i = 0; $i -lt 90; $i++) {
    if (Test-Port 5173) { break }
    Start-Sleep -Seconds 1
  }
}

if (Test-Port 5173) {
  Write-Host ''
  Write-Host '前端已就绪：'
  Write-Host '  http://localhost:5173'
  Write-Host '  http://127.0.0.1:5173'
  Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' -and $_.IPAddress -notlike '192.168.5*' -and $_.IPAddress -notlike '192.168.11*' } |
    ForEach-Object { Write-Host ("  http://{0}:5173" -f $_.IPAddress) }
} else {
  Write-Host '  [FAIL] 前端未能启动，见 runtime\logs\web.log'
}

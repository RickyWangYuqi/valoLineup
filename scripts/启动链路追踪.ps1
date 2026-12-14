[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

Write-Host '启动 SkyWalking（OAP 12800 / UI 8090）...'
$ErrorActionPreference = 'Continue'
$sw = 'D:\microServiceMiddleWare\skywalking'
$logs = 'D:\microServiceMiddleWare\skywalking\logs'
New-Item -ItemType Directory -Force -Path $logs | Out-Null

function Test-Port([int]$port) {
  try {
    $c = New-Object System.Net.Sockets.TcpClient
    $i = $c.BeginConnect('127.0.0.1', $port, $null, $null)
    $ok = $i.AsyncWaitHandle.WaitOne(400)
    if ($ok -and $c.Connected) { $c.Close(); return $true }
    $c.Close(); return $false
  } catch { return $false }
}

if (-not (Test-Port 12800)) {
  Write-Host '  启动 OAP ...'
  # 直接起 java，避免 oapService.bat 里 start 出来的 Skywalking-Collector 窗口（关掉会带走 OAP）
  Start-Process -FilePath 'java' -ArgumentList @(
    '-Xms256M', '-Xmx512M', "-Doap.logDir=$sw\logs",
    '-cp', "$sw\config;$sw\oap-libs\*",
    'org.apache.skywalking.oap.server.starter.OAPServerStartUp'
  ) -WorkingDirectory $sw -WindowStyle Hidden
  for ($i = 0; $i -lt 60; $i++) { if (Test-Port 12800) { break }; Start-Sleep -Seconds 2 }
}
if (Test-Port 12800) { Write-Host '  [OK] OAP :12800' } else { Write-Host '  [FAIL] OAP 未启动' }

if (-not (Test-Port 8090)) {
  Write-Host '  启动 UI ...'
  $cp = "$sw\webapp\skywalking-webapp.jar;$sw\webapp"
  $args = @('/c', "set SW_SERVER_PORT=8090&& set SW_OAP_ADDRESS=http://127.0.0.1:12800&& java -Dwebapp.logDir=$logs -cp `"$cp`" org.apache.skywalking.oap.server.webapp.ApplicationStartUp")
  Start-Process -FilePath 'cmd.exe' -ArgumentList $args -WorkingDirectory $sw -WindowStyle Hidden
  for ($i = 0; $i -lt 40; $i++) { if (Test-Port 8090) { break }; Start-Sleep -Seconds 2 }
}
if (Test-Port 8090) { Write-Host '  [OK] UI :8090  http://localhost:8090' } else { Write-Host '  [FAIL] UI 未启动' }
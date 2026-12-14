param([switch]$KeepMiddleware)

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

Write-Host '停止本项目启动的全部内容：9 个业务服务 + 前端 + SkyWalking + Redis/Nacos/SeaweedFS'
Write-Host '（MySQL 服务与磁盘文件不做处理）'
$ErrorActionPreference = 'Continue'

# 停止本项目启动脚本拉起的一切：9 个业务服务、前端、SkyWalking、Redis / Nacos / SeaweedFS
# 不处理 MySQL（Windows 服务，开机自启），也不删除任何磁盘文件
$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }
$scripts = Join-Path $root 'scripts'
$mw = 'D:\microServiceMiddleWare'

function Test-Port([int]$port) {
  try {
    $c = New-Object System.Net.Sockets.TcpClient
    $i = $c.BeginConnect('127.0.0.1', $port, $null, $null)
    $ok = $i.AsyncWaitHandle.WaitOne(400)
    if ($ok -and $c.Connected) { $c.Close(); return $true }
    $c.Close(); return $false
  } catch { return $false }
}

Write-Host '=== 1/4 停止 9 个业务服务 ==='
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $scripts '停止后端.ps1')
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
  Where-Object { $_.CommandLine -match 'valolineup-' } |
  ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Host "  [KILL] $($_.ProcessId) 残留业务进程"
  }

# 清理启动脚本留下的 cmd / powershell 包装进程（不影响正在运行的 停止全部 自身）
Get-CimInstance Win32_Process -Filter "Name='cmd.exe'" |
  Where-Object { $_.CommandLine -match 'scripts\\(启动全部|启动后端|启动前端)\.cmd' } |
  ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Host "  [KILL] 启动脚本包装 cmd pid=$($_.ProcessId)"
  }
Get-CimInstance Win32_Process -Filter "Name='powershell.exe'" |
  Where-Object { $_.CommandLine -match 'scripts\\(启动全部|启动后端|启动前端)\.ps1' } |
  ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }

Write-Host ''
Write-Host '=== 2/4 停止前端 dev server ==='
$web = Get-CimInstance Win32_Process -Filter "Name='node.exe'" | Where-Object { $_.CommandLine -match 'vite' }
if ($web) {
  $web | ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Host "  [STOP] vite pid=$($_.ProcessId)"
  }
} else {
  Write-Host '  [SKIP] 没有运行中的 vite'
}

Write-Host ''
Write-Host '=== 3/4 停止 SkyWalking（若启动过）==='
$sw = Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'skywalking' }
if ($sw) {
  $sw | ForEach-Object {
    Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Host "  [STOP] skywalking pid=$($_.ProcessId)"
  }
} else {
  Write-Host '  [SKIP] SkyWalking 未运行'
}

Write-Host ''
if ($KeepMiddleware) {
  Write-Host '=== 4/4 中间件保留（-KeepMiddleware）==='
  Write-Host '  Redis / Nacos / SeaweedFS 仍在运行'
} else {
  Write-Host '=== 4/4 停止中间件（Redis / Nacos / SeaweedFS）==='
  Get-Process weed -ErrorAction SilentlyContinue | ForEach-Object {
    Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue
    Write-Host "  [STOP] SeaweedFS pid=$($_.Id)"
  }
  $redisCli = Join-Path $mw 'redis\redis-cli.exe'
  if (Test-Path -LiteralPath $redisCli) { & $redisCli shutdown 2>$null | Out-Null }
  Get-Process redis-server -ErrorAction SilentlyContinue | ForEach-Object {
    Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue
    Write-Host "  [STOP] Redis pid=$($_.Id)"
  }
  Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -match 'nacos' } |
    ForEach-Object {
      Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
      Write-Host "  [STOP] Nacos pid=$($_.ProcessId)"
    }
  Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -match 'sentinel-dashboard' } |
    ForEach-Object {
      Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
      Write-Host "  [STOP] Sentinel Dashboard pid=$($_.ProcessId)"
    }
  Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
    Where-Object { $_.CommandLine -match 'seata-server|seata.*Server' } |
    ForEach-Object {
      Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue
      Write-Host "  [STOP] Seata Server pid=$($_.ProcessId)"
    }
  Get-CimInstance Win32_Process -Filter "Name='cmd.exe'" |
    Where-Object { $_.CommandLine -match 'seata-server' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
  Get-CimInstance Win32_Process -Filter "Name='cmd.exe'" |
    Where-Object { $_.CommandLine -match 'nacos' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
}

Start-Sleep -Seconds 2
Write-Host ''
Write-Host '=== 残留检查（本项目相关）==='
$left = @()
$left += Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'valolineup-' } | ForEach-Object { "业务服务 java pid=$($_.ProcessId)" }
$left += Get-CimInstance Win32_Process -Filter "Name='node.exe'" | Where-Object { $_.CommandLine -match 'vite' } | ForEach-Object { "前端 vite pid=$($_.ProcessId)" }
$left += Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'skywalking' } | ForEach-Object { "SkyWalking pid=$($_.ProcessId)" }
if (-not $KeepMiddleware) {
  $left += Get-Process weed -ErrorAction SilentlyContinue | ForEach-Object { "SeaweedFS pid=$($_.Id)" }
  $left += Get-Process redis-server -ErrorAction SilentlyContinue | ForEach-Object { "Redis pid=$($_.Id)" }
  $left += Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -match 'nacos' } | ForEach-Object { "Nacos pid=$($_.ProcessId)" }
}
if ($left) {
  Write-Host '  仍有以下进程：' -ForegroundColor Yellow
  $left | ForEach-Object { Write-Host "    - $_" }
} else {
  Write-Host '  没有发现残留的项目进程' -ForegroundColor Green
}

Write-Host ''
Write-Host '=== 端口检查 ==='
foreach ($p in 5173, 8080, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8088, 8090, 8089, 7091, 8091, 12800, 11800, 8333, 8848, 6379) {
  if (Test-Port $p) { Write-Host "  $p 仍占用" -ForegroundColor Yellow } else { Write-Host "  $p 已释放" }
}

$mysql = Get-Service MySQL80 -ErrorAction SilentlyContinue
if ($mysql) {
  Write-Host ''
  Write-Host ("MySQL80 服务保持 {0}（Windows 服务，不由本项目管理，未做任何操作）" -f $mysql.Status)
}

Write-Host ''
if ($KeepMiddleware) {
  Write-Host '项目已停止（中间件保留）。重新启动：scripts\启动后端.cmd + scripts\启动前端.cmd'
} else {
  Write-Host '项目已完全停止（业务服务 / 前端 / Redis / Nacos / SeaweedFS）。重新启动：scripts\启动后端.cmd + scripts\启动前端.cmd'
}

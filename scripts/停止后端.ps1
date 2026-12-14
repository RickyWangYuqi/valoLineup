[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }
$pids = Join-Path $root 'runtime\pids'

if (-not (Test-Path -LiteralPath $pids)) {
  Write-Host '没有找到运行记录 runtime\pids'
  exit 0
}

Get-ChildItem -LiteralPath $pids -Filter '*.pid' | ForEach-Object {
  $name = $_.BaseName
  $pidValue = (Get-Content -LiteralPath $_.FullName -ErrorAction SilentlyContinue) -as [int]
  if (-not $pidValue) { Remove-Item -LiteralPath $_.FullName -Force; return }
  $proc = Get-Process -Id $pidValue -ErrorAction SilentlyContinue
  if ($proc) {
    Stop-Process -Id $pidValue -Force -ErrorAction SilentlyContinue
    Write-Host "  [STOP] $name pid=$pidValue"
  } else {
    Write-Host "  [GONE] $name pid=$pidValue"
  }
  Remove-Item -LiteralPath $_.FullName -Force -ErrorAction SilentlyContinue
}

Write-Host ''
Write-Host '业务服务已停止。中间件（Redis / Nacos）默认保留，如需停止请手动关闭对应窗口或进程。'


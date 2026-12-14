[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$root = if ($PSScriptRoot) { Split-Path -Parent $PSScriptRoot } else { 'D:\1.学习\1.专业课\3-1. 微服务与分布式架构\valolineup' }

function Test-Port([int]$port) {
  try {
    $c = New-Object System.Net.Sockets.TcpClient
    $i = $c.BeginConnect('127.0.0.1', $port, $null, $null)
    $ok = $i.AsyncWaitHandle.WaitOne(400)
    if ($ok -and $c.Connected) { $c.Close(); return $true }
    $c.Close(); return $false
  } catch { return $false }
}

Write-Host '=== 基础设施 ==='
foreach ($x in @(@{n='MySQL';p=3306}, @{n='Redis';p=6379}, @{n='Nacos';p=8848})) {
  $mark = if (Test-Port $x.p) { 'UP  ' } else { 'DOWN' }
  Write-Host ("  {0} {1,-8} :{2}" -f $mark, $x.n, $x.p)
}

Write-Host ''
Write-Host '=== 业务服务 ==='
foreach ($x in @(
  @{n='gateway';p=8080}, @{n='auth';p=8081}, @{n='user';p=8082}, @{n='catalog';p=8083},
  @{n='lineup';p=8084}, @{n='interaction';p=8085}, @{n='content';p=8086},
  @{n='mall';p=8087}, @{n='admin';p=8088})) {
  $mark = if (Test-Port $x.p) { 'UP  ' } else { 'DOWN' }
  Write-Host ("  {0} {1,-12} :{2}" -f $mark, $x.n, $x.p)
}

Write-Host ''
Write-Host '=== 网关连通性 ==='
try {
  $r = Invoke-WebRequest -Uri 'http://127.0.0.1:8080/api/v1/catalog/maps' -UseBasicParsing -TimeoutSec 5
  $json = $r.Content | ConvertFrom-Json
  Write-Host ("  code={0} maps={1}" -f $json.code, @($json.data).Count)
} catch {
  Write-Host "  网关不可用: $($_.Exception.Message)"
}


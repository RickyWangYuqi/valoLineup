[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'
$scripts = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path -Parent $MyInvocation.MyCommand.Path }

Write-Host '=== 后端（MySQL / Redis / Nacos / 9 个服务）==='
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $scripts '启动后端.ps1')

Write-Host ''
Write-Host '=== 前端 ==='
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $scripts '启动前端.ps1')

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$ErrorActionPreference = 'Continue'
$scripts = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path -Parent $MyInvocation.MyCommand.Path }

Write-Host '============================================'
Write-Host '  无畏点位库 · 一键演示'
Write-Host '============================================'
Write-Host ''
Write-Host '[1/3] 启动中间件与后端服务（已启动的会跳过）...'
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $scripts '启动全部.ps1')

Write-Host ''
Write-Host '[2/3] 打开前台...'
Start-Process 'http://localhost:5173'
Write-Host '[3/3] 演示动线：'
Write-Host '   1. 首页：8 张地图底图、点位总数 34'
Write-Host '   2. 点位库：左侧四层筛选、顶部热门搜索、搜索「A大」'
Write-Host '   3. 详情：多张截图画廊、左右翻页、收藏到点位夹'
Write-Host '   4. 投稿：选地图/英雄/技能，上传 1-10 张截图，提交'
Write-Host '   5. 运营后台 http://localhost:5173/admin （admin / valo1234）'
Write-Host '      - 点位管理：编辑已发布点位、上下架'
Write-Host '      - 投稿审核：通过（上架 + 作者 +50 分）/ 驳回'
Write-Host '      - 版本复核：圈定候选 -> 判定有效/失效 -> 提交'
Write-Host '      - 地图底图：上传/替换地图底图'
Write-Host ''
Write-Host '详细步骤见 docs/演示动线.md，验收项见 docs/验收清单.md'
Write-Host '自检命令：scripts/冒烟自检.cmd'
Write-Host ''

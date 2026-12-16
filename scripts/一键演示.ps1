[CmdletBinding(PositionalBinding=$false)]
param([switch]$SkyWalking, [switch]$NoBrowser, [string]$Guide)
. "$PSScriptRoot\lib\Runtime.ps1"
& "$PSScriptRoot\启动全部.ps1" -SkyWalking:$SkyWalking
& "$PSScriptRoot\查看状态.ps1" -SkyWalking:$SkyWalking
$sample = Get-DemoSample
$detail = Invoke-Api "/lineups/$($sample.Item.id)"
if (!$detail.Ok -or !$detail.Data.images.Count -or !(Test-ImageObject $detail.Data.images[0].objectKey)) {
    throw '未能确认样本截图，请核对点位详情、图片服务、存储基址和素材。'
}
Write-Host "演示就绪：$($sample.Total) 条上架点位，已验证首条详情和封面。"
if (!$Guide) { $Guide = Join-Path (Split-Path -Parent $ProjectRoot) '3. 项目讲解、答辩\最终答辩\答辩终稿\现场答辩.md' }
if (!$NoBrowser) {
    Start-Process $WebUrl
    if (!(Test-Path -LiteralPath $Guide -PathType Leaf)) {
        Write-Warning '未找到现场导航。可用 -Guide 指定本地 Markdown 文档。'
    } elseif ($Guide -match '\.md$') {
        $editor = @($env:VALO_MD_EDITOR, 'D:\Software\Typora\Typora.exe', "$env:ProgramFiles\Typora\Typora.exe") |
            Where-Object { $_ -and (Test-Path -LiteralPath $_ -PathType Leaf) } | Select-Object -First 1
        if ($editor) { Start-Process -FilePath $editor -ArgumentList ('"' + (Resolve-Path -LiteralPath $Guide).Path + '"') }
        else { Invoke-Item -LiteralPath $Guide }
    } elseif ($Guide -match '\.html?$') { Invoke-Item -LiteralPath $Guide }
    else { Write-Warning '导航文件请使用 Markdown 或 HTML 格式。' }
}

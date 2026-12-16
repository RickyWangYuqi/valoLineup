[CmdletBinding(PositionalBinding=$false)]
param([switch]$PublicOnly)
# 保留旧入口。只生成浏览及登录读取流量，不补分、不锁库存、不下单。
& "$PSScriptRoot\demo\生成链路流量.ps1" -PublicOnly:$PublicOnly

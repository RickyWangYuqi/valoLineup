function Invoke-Api {
    param([string]$Path, [string]$Token, $Body, [hashtable]$Headers=@{},
          [string]$Base=$ApiBase, [int]$TimeoutSec=15)
    if ($Token) { $Headers['Authorization'] = "Bearer $Token" }
    $options = @{
        Uri = $Base + $Path; Method = 'GET'; Headers = $Headers; UseBasicParsing = $true
        TimeoutSec = $TimeoutSec; ErrorAction = 'Stop'; MaximumRedirection = 0
    }
    if ($null -ne $Body) {
        $options.Method = 'POST'
        $options.ContentType = 'application/json; charset=utf-8'
        $options.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 8 -Compress))
    }
    $status = 0
    $raw = ''
    $record = ''
    try {
        $response = Invoke-WebRequest @options
        $status = [int]$response.StatusCode
        $record = [string]$response.Headers['X-Record-Search']
        $raw = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    } catch {
        $response = $_.Exception.Response
        if ($response) {
            $status = [int]$response.StatusCode
            $raw = $_.ErrorDetails.Message
            if (!$raw -and $response.PSObject.Methods['GetResponseStream']) {
                $reader = [IO.StreamReader]::new($response.GetResponseStream(),[Text.Encoding]::UTF8)
                try { $raw = $reader.ReadToEnd() } finally { $reader.Dispose() }
            }
        }
    }
    $result = $null
    if ($raw) {
        try { $result = $raw | ConvertFrom-Json -ErrorAction Stop } catch { $result = $null }
    }
    $ok = $status -eq 200 -and $null -ne $result.code -and $result.code -eq 0
    [pscustomobject]@{ Ok=$ok; Status=$status; Code=$result.code; Data=$result.data; Record=$record }
}

function Get-DemoLogin([ValidateSet('USER','ADMIN','SECOND','SEATA')][string]$Role) {
    # 仅在演示或自检时读取。不要把密码拼进命令行、请求日志或 PID 文件。
    $key = "VALO_DEMO_$Role"
    $account = [Environment]::GetEnvironmentVariable($key)
    if (!$account) { $account = Read-Host "请输入 $Role 演示账号" }
    if (!$account) { throw "缺少 $Role 演示账号" }
    $password = [Environment]::GetEnvironmentVariable($key + '_PASSWORD')
    if (!$password) {
        $secure = Read-Host "请输入 $Role 演示密码" -AsSecureString
        $password = [Net.NetworkCredential]::new('', $secure).Password
    }
    if (!$password) { throw "缺少 $Role 演示密码" }
    if ($Role -eq 'SEATA') {
        $reply = Invoke-Api '/auth/login' -Base "http://127.0.0.1:$SeataConsole/api/v1" -Body @{username=$account;password=$password}
        if ($reply.Status -ne 200 -or !$reply.Data) { throw 'Seata 控制台登录失败' }
        return $reply.Data
    }
    $reply = Invoke-Api '/auth/login' -Body @{account=$account;password=$password}
    if (!$reply.Ok -or !$reply.Data.token) { throw "$Role 登录失败，HTTP $($reply.Status)，业务码 $($reply.Code)" }
    if (($Role -eq 'ADMIN') -ne ($reply.Data.role -eq 'admin')) { throw "$Role 角色不匹配，请检查演示账号" }
    return $reply.Data
}

function Get-DemoSample {
    $sample = Invoke-Api '/lineups?size=20' -Headers @{'X-Record-Search'='false'}
    if (!$sample.Ok -or !$sample.Data.list.Count) { throw '没有取得已上架点位，请检查网关、点位服务和演示数据' }
    $item = $sample.Data.list | Select-Object -First 1
    [pscustomobject]@{ Item=$item; Total=$sample.Data.total; Suppressed=($sample.Record -eq 'false') }
}

function Test-ImageObject([string]$Key) {
    if (!$Key) { return $false }
    $base = if ($env:VITE_STORAGE_BASE) { $env:VITE_STORAGE_BASE.TrimEnd('/') } else { "http://127.0.0.1:$($Dependencies.seaweed)/valolineup" }
    try {
        $r = Invoke-WebRequest "$base/$Key" -Method Head -TimeoutSec 6 -UseBasicParsing
        return ($r.StatusCode -eq 200 -and [long]$r.Headers['Content-Length'] -gt 0)
    } catch { return $false }
}

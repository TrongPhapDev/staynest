param([string]$WeedPath = '', [string]$RunDirectory = '', [switch]$SeedDemoAlbums)
$ErrorActionPreference = 'Stop'
$root = [IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot))
if (!$RunDirectory) { $RunDirectory = (Get-Content -LiteralPath (Join-Path $root 'target/sandbox-verification-current.txt') -Raw).Trim() }
$run = [IO.Path]::GetFullPath($RunDirectory)
if ((Split-Path -Parent $run) -ne (Join-Path $root 'target') -or (Split-Path -Leaf $run) -notmatch '^sandbox-live-[a-f0-9]+$') { throw 'Refusing non-isolated runtime' }
$manifestPath = Join-Path $run 'manifest.json'
$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
if ($manifest.backendUrl -ne 'http://127.0.0.1:18080' -or $manifest.dbPort -eq 3306) { throw 'Refusing application database or unexpected backend' }
if (!$WeedPath) { $WeedPath = Join-Path $root 'target/tools/seaweedfs-4.52/weed.exe' }
$WeedPath = (Resolve-Path -LiteralPath $WeedPath).Path
$media = Join-Path $run 'media'
New-Item -ItemType Directory -Force -Path $media | Out-Null
$settingsPath = Join-Path $media 'settings.json'
if (!(Test-Path -LiteralPath $settingsPath)) {
    @{access='staynest-isolated'; secret=[Guid]::NewGuid().ToString('N')+[Guid]::NewGuid().ToString('N')} | ConvertTo-Json | Set-Content -LiteralPath $settingsPath
}
$credentials = Get-Content -LiteralPath $settingsPath -Raw | ConvertFrom-Json
$saved = @{}
$storage = $null
try {
    $values = @{AWS_ACCESS_KEY_ID=$credentials.access; AWS_SECRET_ACCESS_KEY=$credentials.secret; S3_BUCKET='staynest-images'}
    foreach ($key in $values.Keys) { $saved[$key]=[Environment]::GetEnvironmentVariable($key,'Process'); [Environment]::SetEnvironmentVariable($key,$values[$key],'Process') }
    $ownedStorage = @($manifest.processes | Where-Object match -EQ $media)
    if (!$ownedStorage.Count -or !(Get-CimInstance Win32_Process -Filter "ProcessId=$($ownedStorage[0].id)" -ErrorAction SilentlyContinue | Where-Object {$_.CommandLine -and $_.CommandLine.Contains($media)})) {
        foreach ($port in @(7333,12535,22535,23646,33646,18333,28333,19333,29333,18888,28888,19340,29340)) { if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) { throw "Media port $port is already in use" } }
        $storage = Start-Process $WeedPath -WindowStyle Hidden -WorkingDirectory $media -ArgumentList @('mini',"-dir=$media",'-ip=127.0.0.1','-ip.bind=127.0.0.1','-master.port=19333','-filer.port=18888','-volume.port=19340','-s3.port=18333','-s3.port.iceberg=0','-s3.port.lance=0','-admin.ui=false','-master.volumeSizeLimitMB=64','-volume.max=4') -PassThru -RedirectStandardOutput "$media/server.log" -RedirectStandardError "$media/server.err"
        $manifest.processes = @($manifest.processes | Where-Object match -NE $media) + @{id=$storage.Id;match=$media}
        $manifest | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $manifestPath
    }
    $ready=$false
    for ($i=0;$i -lt 45;$i++) {
        if (Get-NetTCPConnection -LocalPort 18333 -State Listen -ErrorAction SilentlyContinue) {$ready=$true;break}
        if ($storage -and $storage.HasExited) {throw 'Native media process exited; inspect media/server.err'}
        Start-Sleep -Seconds 1
    }
    if (!$ready) {throw 'Native media was not ready'}
    $jar = Join-Path $root 'backend/target/staynest-backend-0.0.1-SNAPSHOT.jar'
    $owned = @($manifest.processes | Where-Object match -EQ $jar)
    if ($owned.Count -ne 1) {throw 'Expected one owned sandbox backend'}
    $backendProcess = Get-CimInstance Win32_Process -Filter "ProcessId=$($owned[0].id)"
    if ($backendProcess -and (!$backendProcess.CommandLine -or !$backendProcess.CommandLine.Contains($jar) -or !$backendProcess.CommandLine.Contains('--server.port=18080'))) {
        if (Get-NetTCPConnection -LocalPort 18080 -State Listen -ErrorAction SilentlyContinue) {throw 'Backend ownership check failed'}
        $backendProcess=$null
    }
    if (!$backendProcess -and (Get-NetTCPConnection -LocalPort 18080 -State Listen -ErrorAction SilentlyContinue)) {throw 'Backend port belongs to another process'}
    $merchant=@{}
    foreach($line in Get-Content -LiteralPath (Join-Path $root '.env')) {if($line -match '^\s*(VNPAY_TERMINAL|VNPAY_SECRET)\s*=\s*(.*?)\s*$') {$merchant[$Matches[1]]=$Matches[2].Trim('"').Trim("'")}}
    if (!$merchant.VNPAY_TERMINAL -or !$merchant.VNPAY_SECRET) {throw 'Missing local sandbox merchant settings'}
    $values=@{SPRING_DATASOURCE_URL="jdbc:mysql://127.0.0.1:$($manifest.dbPort)/staynest_sandbox_verify?allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC";SPRING_DATASOURCE_USERNAME='root';SPRING_DATASOURCE_PASSWORD='';APP_MEDIA_ENDPOINT='http://127.0.0.1:18333';APP_MEDIA_ACCESS_KEY=$credentials.access;APP_MEDIA_SECRET_KEY=$credentials.secret;APP_MEDIA_BUCKET='staynest-images';APP_PAYMENT_VNPAY_ENABLED='true';APP_PAYMENT_VNPAY_TERMINAL=$merchant.VNPAY_TERMINAL;APP_PAYMENT_VNPAY_SECRET=$merchant.VNPAY_SECRET;APP_PAYMENT_VNPAY_RETURN_URL="$($manifest.frontendUrl)/payment/return"}
    foreach ($key in $values.Keys) { $saved[$key]=[Environment]::GetEnvironmentVariable($key,'Process'); [Environment]::SetEnvironmentVariable($key,$values[$key],'Process') }
    if ($backendProcess) {Stop-Process -Id $owned[0].id}
    $siteOnly = (-not $SeedDemoAlbums).ToString().ToLowerInvariant()
    $backend = Start-Process 'C:\Program Files\Java\jdk-25.0.4\bin\java.exe' -WindowStyle Hidden -WorkingDirectory (Join-Path $root 'backend') -ArgumentList @('-jar',$jar,'--server.port=18080','--server.address=127.0.0.1','--spring.profiles.active=dev,migrations','--spring.jpa.show-sql=false','--app.media.seed=true',"--app.media.seed-site-only=$siteOnly",'--app.booking.expiry.enabled=true') -PassThru -RedirectStandardOutput "$run/backend-media.log" -RedirectStandardError "$run/backend-media.err"
    $manifest.processes = @($manifest.processes | Where-Object match -NE $jar) + @{id=$backend.Id;match=$jar}
    $manifest | Add-Member -NotePropertyName mediaEndpoint -NotePropertyValue 'http://127.0.0.1:18333' -Force
    $manifest | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $manifestPath
    $ready=$false
    for ($i=0;$i -lt 60;$i++) {
        if ($backend.HasExited) {throw 'Sandbox backend exited; inspect backend-media.log'}
        try {if ((Invoke-WebRequest "$($manifest.backendUrl)/api/v1/public/properties?size=1" -TimeoutSec 2).StatusCode -eq 200) {$ready=$true;break}} catch {}
        Start-Sleep -Seconds 1
    }
    if (!$ready) {throw 'Sandbox backend not ready after media configuration'}
    'Native media and isolated backend ready. Existing database retained; Docker untouched.'
} finally {
    foreach ($key in $saved.Keys) {[Environment]::SetEnvironmentVariable($key,$saved[$key],'Process')}
}

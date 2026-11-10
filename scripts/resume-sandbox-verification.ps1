param([string]$RunDirectory = '', [switch]$RestartFrontend)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot))
if (!$RunDirectory) {$RunDirectory=(Get-Content -LiteralPath (Join-Path $root 'target/sandbox-verification-current.txt') -Raw).Trim()}
$run=[IO.Path]::GetFullPath($RunDirectory)
if ((Split-Path -Parent $run) -ne (Join-Path $root 'target') -or (Split-Path -Leaf $run) -notmatch '^sandbox-live-[a-f0-9]+$') {throw 'Refusing non-isolated runtime'}
$manifestPath=Join-Path $run 'manifest.json'
$m=Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
if ($m.backendUrl -ne 'http://127.0.0.1:18080' -or $m.frontendUrl -ne 'http://127.0.0.1:13006' -or $m.dbPort -eq 3306) {throw 'Unexpected runtime addresses'}
$data=Join-Path $run 'data'
if (!(Test-Path -LiteralPath (Join-Path $data 'auto.cnf'))) {throw 'Existing MySQL data required; will not initialize or replace it'}
$owned=@($m.processes | Where-Object match -EQ $data)
if ($owned.Count -ne 1) {throw 'Expected owned MySQL record'}
$db=Get-CimInstance Win32_Process -Filter "ProcessId=$($owned[0].id)"
if ($db -and (!$db.CommandLine -or !$db.CommandLine.Contains($data))) {
    if (Get-NetTCPConnection -LocalPort $m.dbPort -State Listen -ErrorAction SilentlyContinue) {throw 'MySQL PID has been reused'}
    $db=$null
}
if (!$db) {
    if (Get-NetTCPConnection -LocalPort $m.dbPort -State Listen -ErrorAction SilentlyContinue) {throw 'Database port belongs to another process'}
    $db=Start-Process 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqld.exe' -WindowStyle Hidden -ArgumentList @('--no-defaults',"--datadir=$data","--port=$($m.dbPort)",'--bind-address=127.0.0.1','--mysqlx=0','--innodb-buffer-pool-size=64M',"--log-error=$run/mysql.log") -PassThru
    $m.processes=@($m.processes | Where-Object match -NE $data)+@{id=$db.Id;match=$data}
    $m | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $manifestPath
}
$ready=$false
for($i=0;$i -lt 45;$i++) {
    & 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe' --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$($m.dbPort)" --user=root 'staynest_sandbox_verify' '--execute=SELECT 1' *> "$run/resume-probe.log"
    if($LASTEXITCODE -eq 0) {$ready=$true;break}
    Start-Sleep -Seconds 1
}
if(!$ready) {throw 'Existing isolated MySQL not ready'}
& (Join-Path $PSScriptRoot 'enable-sandbox-media.ps1') -RunDirectory $run
$m=Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
$frontServer=Join-Path $root 'frontend/.next/standalone/server.js'
$front=@($m.processes | Where-Object {$_.match -eq '--port 13006' -or $_.match -eq $frontServer})
$frontProcess=$null
if($front.Count -eq 1) {$frontProcess=Get-CimInstance Win32_Process -Filter "ProcessId=$($front[0].id)"}
if($frontProcess -and (!$frontProcess.CommandLine -or !$frontProcess.CommandLine.Contains($front[0].match))) {
    if(Get-NetTCPConnection -LocalPort 13006 -State Listen -ErrorAction SilentlyContinue) {throw 'Frontend PID has been reused'}
    $frontProcess=$null
}
if($RestartFrontend -and $frontProcess) {Stop-Process -Id $frontProcess.ProcessId; $frontProcess=$null}
if(!$frontProcess) {
    if(Get-NetTCPConnection -LocalPort 13006 -State Listen -ErrorAction SilentlyContinue) {throw 'Frontend port belongs to another process'}
    if(!(Test-Path -LiteralPath $frontServer)) {throw 'Build frontend production before resuming'}
    Copy-Item (Join-Path $root 'frontend/public') (Join-Path $root 'frontend/.next/standalone') -Recurse -Force
    Copy-Item (Join-Path $root 'frontend/.next/static') (Join-Path $root 'frontend/.next/standalone/.next') -Recurse -Force
    $settings=@{STAYNEST_API_URL=$m.backendUrl;APP_ORIGIN=$m.frontendUrl;PORT='13006';HOSTNAME='127.0.0.1'}
    $saved=@{}
    try {
        foreach($key in $settings.Keys) {$saved[$key]=[Environment]::GetEnvironmentVariable($key,'Process');[Environment]::SetEnvironmentVariable($key,$settings[$key],'Process')}
        $node=Join-Path $env:USERPROFILE '.cache/codex-runtimes/codex-primary-runtime/dependencies/node/bin/node.exe'
        if(!(Test-Path -LiteralPath $node)) {$node=(Get-Command node -ErrorAction Stop).Source}
        $frontProcess=Start-Process $node -WindowStyle Hidden -WorkingDirectory (Join-Path $root 'frontend') -ArgumentList @($frontServer) -PassThru -RedirectStandardOutput "$run/frontend-resume.log" -RedirectStandardError "$run/frontend-resume.err"
        $m.processes=@($m.processes | Where-Object {$_.match -ne '--port 13006' -and $_.match -ne $frontServer})+@{id=$frontProcess.Id;match=$frontServer}
        $m | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $manifestPath
    } finally {foreach($key in $saved.Keys) {[Environment]::SetEnvironmentVariable($key,$saved[$key],'Process')}}
}
$ready=$false
for($i=0;$i -lt 45;$i++) {
    try {if((Invoke-WebRequest "$($m.frontendUrl)/api/v1/public/properties?size=1" -TimeoutSec 3).StatusCode -eq 200){$ready=$true;break}} catch {}
    Start-Sleep -Seconds 1
}
if(!$ready) {throw 'Frontend proxy not ready'}
'Existing isolated web, database and media resumed. No Docker, database initialization or gateway tunnel changes.'

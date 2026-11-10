param([int]$BackendPort=18080,[int]$FrontendPort=13000)
$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$backendRoot=Join-Path $root 'backend'
$run=Join-Path $root ('target/frontend-live-'+[Guid]::NewGuid().ToString('N').Substring(0,12))
$mysqlBin='C:\Program Files\MySQL\MySQL Server 8.0\bin'
$node='C:\Users\Admin\.cache\codex-runtimes\codex-primary-runtime\dependencies\node\bin\node.exe'
$java='C:\Program Files\Java\jdk-25.0.4\bin\java.exe'
New-Item -ItemType Directory -Path $run | Out-Null
$datadir=Join-Path $run 'data'
New-Item -ItemType Directory -Path $datadir | Out-Null
$processes=@()
try {
    foreach($port in @($BackendPort,$FrontendPort)){if(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue){throw "Port $port already in use"}}
    $init=Start-Process (Join-Path $mysqlBin 'mysqld.exe') -ArgumentList @('--no-defaults','--initialize-insecure',"--datadir=$datadir") -WindowStyle Hidden -PassThru -Wait -RedirectStandardOutput "$run/init.out" -RedirectStandardError "$run/init.err"
    if($init.ExitCode -ne 0){throw "Isolated MySQL init failed: $run/init.err"}
    $listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0);$listener.Start();$dbPort=$listener.LocalEndpoint.Port;$listener.Stop()
    if($dbPort -eq 3306){throw 'Refusing service port'}
    $mysql=Start-Process (Join-Path $mysqlBin 'mysqld.exe') -ArgumentList @('--no-defaults',"--datadir=$datadir","--port=$dbPort",'--bind-address=127.0.0.1','--mysqlx=0','--innodb-buffer-pool-size=64M',"--log-error=$run/mysql.log") -WindowStyle Hidden -PassThru
    $processes+=@{id=$mysql.Id;match=$datadir}
    $ready=$false
    for($i=0;$i -lt 60;$i++){
        & (Join-Path $mysqlBin 'mysql.exe') --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$dbPort" --user=root '--execute=SELECT 1' *> "$run/probe.log"
        if($LASTEXITCODE -eq 0){$ready=$true;break};Start-Sleep -Seconds 1
    }
    if(!$ready){throw 'MySQL not ready'}
    & (Join-Path $mysqlBin 'mysql.exe') --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$dbPort" --user=root '--execute=CREATE DATABASE staynest_frontend_verify'
    if($LASTEXITCODE -ne 0){throw 'Cannot create isolated database'}
    $runtime=Get-CimInstance Win32_Process -Filter "name='java.exe'" | Where-Object {$_.CommandLine -like '*vn.staynest.StayNestApplication*' -and $_.CommandLine -notlike '*frontend-live-*'} | Select-Object -First 1
    $match=[regex]::Match($runtime.CommandLine,'@([^ ]+\.argfile)')
    if(!$match.Success){throw 'No IDE runtime classpath; compile backend first'}
    $classpath=Get-Content $match.Groups[1].Value -Raw
    $classpath=$classpath.Replace((Join-Path $backendRoot 'target\classes'),(Join-Path $backendRoot 'target\verification\classes'))
$classpath=$classpath.Replace((Join-Path $backendRoot 'target\classes').Replace('\','\\'),(Join-Path $backendRoot 'target\verification\classes').Replace('\','\\'))
if(!$classpath.Contains('verification')){throw 'Refusing to start without isolated verification classes'}
    $argsFile=Join-Path $run 'classpath.args';Set-Content $argsFile $classpath
    $backend=Start-Process $java -WorkingDirectory $backendRoot -ArgumentList @("@$argsFile",'-Dspring.devtools.restart.enabled=false','vn.staynest.StayNestApplication',"--server.port=$BackendPort",'--spring.profiles.active=dev',"--spring.datasource.url=jdbc:mysql://127.0.0.1:$dbPort/staynest_frontend_verify?allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC",'--spring.datasource.username=root','--spring.datasource.password=','--spring.jpa.hibernate.ddl-auto=create-drop','--spring.jpa.show-sql=false','--app.booking.expiry.enabled=false','--app.payment.refund.enabled=false') -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/backend.log" -RedirectStandardError "$run/backend.err"
    $processes+=@{id=$backend.Id;match=$argsFile}
    $ready=$false
    for($i=0;$i -lt 75;$i++){if($backend.HasExited){throw "Backend exited: $run/backend.log"};try{$r=Invoke-WebRequest "http://127.0.0.1:$BackendPort/api/v1/public/properties" -TimeoutSec 2;if($r.StatusCode -eq 200){$ready=$true;break}}catch{};Start-Sleep -Seconds 1}
    if(!$ready){throw 'Isolated backend not ready'}
    $oldApi=$env:STAYNEST_API_URL; $oldOrigin=$env:APP_ORIGIN
    try{$env:STAYNEST_API_URL="http://127.0.0.1:$BackendPort";$env:APP_ORIGIN="http://127.0.0.1:$FrontendPort";$frontend=Start-Process $node -WorkingDirectory (Join-Path $root 'frontend') -ArgumentList @('node_modules/next/dist/bin/next','start','--hostname','127.0.0.1','--port',"$FrontendPort") -WindowStyle Hidden -PassThru -RedirectStandardOutput "$run/frontend.log" -RedirectStandardError "$run/frontend.err"}finally{$env:STAYNEST_API_URL=$oldApi;$env:APP_ORIGIN=$oldOrigin}
    $processes+=@{id=$frontend.Id;match="--port $FrontendPort"}
    @{run=$run;dbPort=$dbPort;backendUrl="http://127.0.0.1:$BackendPort";frontendUrl="http://127.0.0.1:$FrontendPort";processes=$processes}|ConvertTo-Json -Depth 6|Set-Content "$run/manifest.json"
    New-Item -ItemType Directory -Force (Join-Path $root 'target/frontend-complete-2026-10-31') | Out-Null
    Set-Content (Join-Path $root 'target/frontend-complete-2026-10-31/live-run-path.txt') $run
    Set-Content (Join-Path $root 'target/frontend-verification-current.txt') $run
    Write-Output "Isolated verification ready: $run"
    Write-Output "Frontend http://127.0.0.1:$FrontendPort -> Backend http://127.0.0.1:$BackendPort -> isolated MySQL $dbPort"
}catch{
    foreach($owned in $processes){$p=Get-CimInstance Win32_Process -Filter "ProcessId=$($owned.id)";if($p -and $p.CommandLine.Contains($owned.match)){Stop-Process -Id $owned.id -ErrorAction SilentlyContinue}}
    throw
}



param(
    [string]$MavenCommand = '',
    [ValidateSet('AvailabilityMySqlIntegrationTest','SearchMySqlIntegrationTest','CatalogLifecycleMySqlIntegrationTest','SchemaBaselineGenerationMySqlIntegrationTest','SchemaMigrationMySqlIntegrationTest','UserAdminMySqlIntegrationTest','UserProfileMySqlIntegrationTest','UserAdminCreateMySqlIntegrationTest','AuthCredentialsMySqlIntegrationTest','AuthRotationMySqlIntegrationTest','AuthCookieMySqlIntegrationTest', 'AuthFamilyMySqlIntegrationTest','PromotionBookingMySqlIntegrationTest','UserCompletionMySqlIntegrationTest','BookingMailMySqlIntegrationTest','BackendUpgradeMySqlIntegrationTest','BookingControllerIntegrationTest','PaymentResultMySqlIntegrationTest','ConfirmedCancellationMySqlIntegrationTest','BackendFlowLoadMySqlIntegrationTest','CatalogReviewMySqlIntegrationTest')]
    [string]$TestClass = 'AvailabilityMySqlIntegrationTest',
    [string]$MySqlDirectory = 'C:\Program Files\MySQL\MySQL Server 8.0\bin'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$backendRoot = Join-Path $projectRoot 'backend'
if (!$MavenCommand) { $MavenCommand = Join-Path $backendRoot 'mvnw.cmd' }
$runDirectory = Join-Path $projectRoot ('target/inventory-native-' + [Guid]::NewGuid().ToString('N').Substring(0,12))
New-Item -ItemType Directory -Path $runDirectory | Out-Null
$dataDirectory = Join-Path $runDirectory 'data'
New-Item -ItemType Directory -Path $dataDirectory | Out-Null
$serverCommand = Join-Path $MySqlDirectory 'mysqld.exe'
$clientCommand = Join-Path $MySqlDirectory 'mysql.exe'
$oldUrl = $env:STAYNEST_MYSQL_TEST_URL
$oldPassword = $env:STAYNEST_MYSQL_TEST_PASSWORD
$oldTemp = $env:TMP
$oldTempLong = $env:TEMP
$serverProcess = $null
$result = 1
Push-Location $backendRoot
try {

    $env:TMP=$runDirectory; $env:TEMP=$runDirectory
    $init = Start-Process -FilePath $serverCommand -WindowStyle Hidden -PassThru -Wait `
        -ArgumentList @('--no-defaults','--initialize-insecure',"--datadir=$dataDirectory") `
        -RedirectStandardOutput (Join-Path $runDirectory 'initialize.out') -RedirectStandardError (Join-Path $runDirectory 'initialize.err')
    if ($init.ExitCode -ne 0) { throw "MySQL initialization failed: $runDirectory/initialize.err" }
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0)
    $listener.Start(); $testPort=$listener.LocalEndpoint.Port; $listener.Stop()
    if ($testPort -eq 3306) { throw 'Refusing service port' }
    $serverProcess = Start-Process -FilePath $serverCommand -WindowStyle Hidden -PassThru `
        -ArgumentList @('--no-defaults',"--datadir=$dataDirectory","--port=$testPort",'--bind-address=127.0.0.1',
            '--mysqlx=0','--innodb-buffer-pool-size=64M',"--tmpdir=$runDirectory", "--log-error=$runDirectory/server.log")
    $ready=$false
    for($attempt=0;$attempt -lt 60;$attempt++) {
        if($serverProcess.HasExited) { throw 'Isolated MySQL exited; inspect server.log' }
        $probe = Start-Process -FilePath $clientCommand -WindowStyle Hidden -PassThru -Wait `
            -ArgumentList @('--no-defaults','--protocol=TCP','--host=127.0.0.1',"--port=$testPort",'--user=root','--execute="SELECT 1"') `
            -RedirectStandardOutput (Join-Path $runDirectory 'probe.out') -RedirectStandardError (Join-Path $runDirectory 'probe.err')
        if($probe.ExitCode -eq 0) { $ready=$true;break }
        Start-Sleep -Seconds 1
    }
    if(!$ready) { throw 'Isolated MySQL did not become ready' }
    & $clientCommand --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$testPort" --user=root '--execute=CREATE DATABASE staynest_inventory_it'
    if($LASTEXITCODE -ne 0) { throw 'Cannot create isolated schema' }
    $env:STAYNEST_MYSQL_TEST_URL="jdbc:mysql://127.0.0.1:${testPort}/staynest_inventory_it?allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC"
    $env:STAYNEST_MYSQL_TEST_PASSWORD=''
    Write-Output "Real MySQL isolated on port $testPort. Logs: $runDirectory"
    & $MavenCommand -o '-Dmaven.repo.local=C:\Users\Admin\.m2\repository' "-Dtest=$TestClass" test *> (Join-Path $runDirectory 'tests.log')
    $result=$LASTEXITCODE
    Get-Content (Join-Path $runDirectory 'tests.log') -Tail 28
} finally {
    $env:STAYNEST_MYSQL_TEST_URL=$oldUrl; $env:STAYNEST_MYSQL_TEST_PASSWORD=$oldPassword
    $env:TMP=$oldTemp; $env:TEMP=$oldTempLong
    if($serverProcess -and !$serverProcess.HasExited) {

        Stop-Process -Id $serverProcess.Id
        Write-Output 'Stopped this run''s isolated MySQL process; retained logs/datadir under target.'
    }
    Pop-Location
}
exit $result

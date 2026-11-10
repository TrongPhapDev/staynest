param([string]$MavenCommand = '',
    [ValidateSet('CatalogReviewMySqlIntegrationTest','AvailabilityMySqlIntegrationTest','SearchMySqlIntegrationTest','CatalogLifecycleMySqlIntegrationTest','SchemaBaselineGenerationMySqlIntegrationTest','SchemaMigrationMySqlIntegrationTest','SearchMySqlIntegrationTest','BookingModelMySqlIntegrationTest','BookingControllerIntegrationTest','BookingReadIntegrationTest','BookingCancellationIntegrationTest','PaymentModelMySqlIntegrationTest','PaymentInitiationMySqlIntegrationTest','PaymentHistoryMySqlIntegrationTest','AcceptedPaymentMySqlIntegrationTest','PaymentResultMySqlIntegrationTest','ConfirmedCancellationMySqlIntegrationTest','ConfirmedCancellationMySqlIntegrationTest','RefundAdminMySqlIntegrationTest','RefundDispatchMySqlIntegrationTest','BookingCheckInMySqlIntegrationTest','BookingCompleteMySqlIntegrationTest','BookingNoShowMySqlIntegrationTest','AdminStatsMySqlIntegrationTest','AuthRotationMySqlIntegrationTest','AuthFamilyMySqlIntegrationTest')]
    [string]$TestClass='AvailabilityMySqlIntegrationTest')
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$backendRoot = Join-Path $projectRoot 'backend'
if (!$MavenCommand) { $MavenCommand = Join-Path $backendRoot 'mvnw.cmd' }
$dockerCommand = (Get-Command docker.exe -ErrorAction SilentlyContinue).Source
if (!$dockerCommand) { $dockerCommand = 'C:\Program Files\Docker\Docker\resources\bin\docker.exe' }
$runId = [Guid]::NewGuid().ToString('N').Substring(0,12)
$containerName = 'staynest-inventory-it-' + $runId
$evidencePrefix=switch($TestClass) {'CatalogReviewMySqlIntegrationTest' {'catalog-review'} 'SearchMySqlIntegrationTest' {'search'} 'BookingModelMySqlIntegrationTest' {'booking-model'} 'BookingControllerIntegrationTest' {'booking-create'} 'BookingReadIntegrationTest' {'booking-read'} 'BookingCancellationIntegrationTest' {'booking-cancel'} 'PaymentModelMySqlIntegrationTest' {'payment-model'} 'PaymentInitiationMySqlIntegrationTest' {'payment-initiate'} 'PaymentHistoryMySqlIntegrationTest' {'payment-history'} 'AcceptedPaymentMySqlIntegrationTest' {'accepted-payment'} 'PaymentResultMySqlIntegrationTest' {'payment-result'} 'ConfirmedCancellationMySqlIntegrationTest' {'confirmed-cancel'} 'ConfirmedCancellationMySqlIntegrationTest' {'refund'} 'RefundAdminMySqlIntegrationTest' {'refund-admin'} 'RefundDispatchMySqlIntegrationTest' {'refund-dispatch'} 'BookingCheckInMySqlIntegrationTest' {'booking-checkin'} 'BookingCompleteMySqlIntegrationTest' {'booking-complete'} 'BookingNoShowMySqlIntegrationTest' {'booking-noshow'} 'AdminStatsMySqlIntegrationTest' {'admin-stats'} 'AuthRotationMySqlIntegrationTest' {'auth-rotation'} 'AuthFamilyMySqlIntegrationTest' {'auth-family'} default {'inventory'}}
$runDirectory = Join-Path $projectRoot ('target/'+$evidencePrefix+'-docker-' + $runId)
New-Item -ItemType Directory -Path $runDirectory | Out-Null
$testPassword = [Guid]::NewGuid().ToString('N')
$oldUrl = $env:STAYNEST_MYSQL_TEST_URL
$oldPassword = $env:STAYNEST_MYSQL_TEST_PASSWORD
$created = $false
$result = 1
function Invoke-TestDocker([string[]]$DockerArguments) {
    $savedPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference='Continue'
        $output = & $dockerCommand --context desktop-linux @DockerArguments 2> (Join-Path $runDirectory 'docker-last-stderr.log')
        $dockerExit = $LASTEXITCODE
    } finally { $ErrorActionPreference=$savedPreference }
    if($dockerExit -ne 0) { throw "Docker failed ($dockerExit); inspect $runDirectory/docker-last-stderr.log" }
    return $output
}
Push-Location $backendRoot
try {

    $imageId = Invoke-TestDocker -DockerArguments @('image','inspect','mysql:8.4','--format','{{.Id}}')
    Invoke-TestDocker -DockerArguments @('run','--detach','--rm','--pull=never','--name',$containerName,
        '--label',"staynest.inventory-it=$runId",'--publish','127.0.0.1::3306',
        '--env',"MYSQL_ROOT_PASSWORD=$testPassword",'--env','MYSQL_ROOT_HOST=%',
        '--env','MYSQL_DATABASE=staynest_inventory_it','mysql:8.4') | Out-Null
    $created=$true
    $ready=$false
    for($attempt=0;$attempt -lt 90;$attempt++) {
        try {
            Invoke-TestDocker -DockerArguments @('exec','--env',"MYSQL_PWD=$testPassword",$containerName,'mysql',
                '--protocol=TCP','--host=127.0.0.1','--user=root','--execute=SELECT 1','staynest_inventory_it') | Out-Null
            $ready=$true; break
        } catch { Start-Sleep -Seconds 2 }
    }
    if(!$ready) { throw 'MySQL container not ready after 180 seconds' }
    $binding=Invoke-TestDocker -DockerArguments @('port',$containerName,'3306/tcp')
    if($binding -notmatch '^127\.0\.0\.1:(\d+)$') { throw 'Unexpected port binding' }
    $testPort=$Matches[1]
    if($testPort -eq '3306') { throw 'Refusing learning database port' }
    $env:STAYNEST_MYSQL_TEST_URL="jdbc:mysql://127.0.0.1:${testPort}/staynest_inventory_it?allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC"
    $env:STAYNEST_MYSQL_TEST_PASSWORD=$testPassword
    $mysqlVersion=Invoke-TestDocker -DockerArguments @('exec',$containerName,'mysqld','--version')
    @{imageId=$imageId; mysqlVersion=$mysqlVersion; container=$containerName; port=$testPort; schema='staynest_inventory_it'} |
        ConvertTo-Json | Set-Content (Join-Path $runDirectory 'environment.json') -Encoding UTF8
    Write-Output "MySQL container on loopback port $testPort. Evidence: $runDirectory"
    & $MavenCommand -o '-Pisolated-verification' "-Dmaven.repo.local=$env:USERPROFILE\.m2\repository" "-Dtest=$TestClass" test *> (Join-Path $runDirectory 'tests.log')
    $result=$LASTEXITCODE
    Get-Content (Join-Path $runDirectory 'tests.log') -Tail 20
    $testPackage=switch($TestClass) {'CatalogReviewMySqlIntegrationTest' {'booking'} 'SearchMySqlIntegrationTest' {'search'} 'BookingModelMySqlIntegrationTest' {'booking'} 'BookingControllerIntegrationTest' {'booking'} 'BookingReadIntegrationTest' {'booking'} 'BookingCancellationIntegrationTest' {'booking'} 'PaymentModelMySqlIntegrationTest' {'booking'} 'PaymentInitiationMySqlIntegrationTest' {'booking'} 'PaymentHistoryMySqlIntegrationTest' {'booking'} 'AcceptedPaymentMySqlIntegrationTest' {'booking'} 'PaymentResultMySqlIntegrationTest' {'booking'} 'ConfirmedCancellationMySqlIntegrationTest' {'booking'} 'ConfirmedCancellationMySqlIntegrationTest' {'booking'} 'RefundAdminMySqlIntegrationTest' {'booking'} 'RefundDispatchMySqlIntegrationTest' {'booking'} 'BookingCheckInMySqlIntegrationTest' {'booking'} 'BookingCompleteMySqlIntegrationTest' {'booking'} 'BookingNoShowMySqlIntegrationTest' {'booking'} 'AdminStatsMySqlIntegrationTest' {'booking'} 'AuthRotationMySqlIntegrationTest' {'auth'} default {'availability'}}
    $report=Join-Path $backendRoot "target/verification/surefire-reports/TEST-vn.staynest.feature.$testPackage.$TestClass.xml"
    if(Test-Path -LiteralPath $report) { Copy-Item -LiteralPath $report -Destination (Join-Path $runDirectory 'test-report.xml') }
} finally {
    $env:STAYNEST_MYSQL_TEST_URL=$oldUrl; $env:STAYNEST_MYSQL_TEST_PASSWORD=$oldPassword
    try {
        if($created) {
            $owner=Invoke-TestDocker -DockerArguments @('inspect','--format','{{index .Config.Labels "staynest.inventory-it"}}',$containerName)
            if($owner -eq $runId -and $containerName -match '^staynest-inventory-it-[a-f0-9]{12}$') {
                Invoke-TestDocker -DockerArguments @('logs',$containerName) | Set-Content (Join-Path $runDirectory 'mysql-stdout.log')
                Copy-Item (Join-Path $runDirectory 'docker-last-stderr.log') (Join-Path $runDirectory 'mysql-stderr.log')
                Invoke-TestDocker -DockerArguments @('rm','--force','--volumes',$containerName) | Out-Null
                Write-Output 'Removed only this run''s container and anonymous volume.'
            } else { Write-Warning 'Ownership mismatch; left container untouched.' }
        }
    } finally { Pop-Location }
}
exit $result


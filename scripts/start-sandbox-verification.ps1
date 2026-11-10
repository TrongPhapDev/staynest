param([int]$BackendPort=18080,[int]$FrontendPort=13006)
$ErrorActionPreference='Stop'
if($BackendPort -lt 1024 -or $BackendPort -gt 65535 -or $FrontendPort -lt 1024 -or $FrontendPort -gt 65535 -or $BackendPort -eq $FrontendPort){throw 'Use distinct valid local ports'}
$root=Split-Path -Parent $PSScriptRoot
$run=Join-Path $root ('target/sandbox-live-'+[Guid]::NewGuid().ToString('N').Substring(0,12))
$mysqlBin='C:\Program Files\MySQL\MySQL Server 8.0\bin'
$jar=Join-Path $root 'backend/target/staynest-backend-0.0.1-SNAPSHOT.jar'
$java='C:\Program Files\Java\jdk-25.0.4\bin\java.exe'
if(!(Test-Path -LiteralPath $jar)){throw 'Build backend JAR first'}
foreach($port in @($BackendPort,$FrontendPort,18081)){if(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue){throw "Port $port already in use"}}
New-Item -ItemType Directory -Path $run | Out-Null
$data=Join-Path $run 'data';New-Item -ItemType Directory -Path $data | Out-Null
$owned=@()
$environment=@{}
try {
 $init=Start-Process (Join-Path $mysqlBin 'mysqld.exe') -WindowStyle Hidden -ArgumentList @('--no-defaults','--initialize-insecure',"--datadir=$data") -PassThru -Wait -RedirectStandardOutput "$run/init.out" -RedirectStandardError "$run/init.err"
 if($init.ExitCode -ne 0){throw 'Isolated MySQL init failed'}
 $listener=[Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback,0);$listener.Start();$dbPort=$listener.LocalEndpoint.Port;$listener.Stop()
 if($dbPort -eq 3306){throw 'Refusing service port'}
 $mysql=Start-Process (Join-Path $mysqlBin 'mysqld.exe') -WindowStyle Hidden -ArgumentList @('--no-defaults',"--datadir=$data","--port=$dbPort",'--bind-address=127.0.0.1','--mysqlx=0','--innodb-buffer-pool-size=64M',"--log-error=$run/mysql.log") -PassThru
 $owned+=@{id=$mysql.Id;match=$data}
 $ready=$false
 for($i=0;$i -lt 60;$i++) { & (Join-Path $mysqlBin 'mysql.exe') --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$dbPort" --user=root '--execute=SELECT 1' *> "$run/probe.log";if($LASTEXITCODE -eq 0){$ready=$true;break};Start-Sleep -Seconds 1 }
 if(!$ready){throw 'Isolated MySQL not ready'}
 & (Join-Path $mysqlBin 'mysql.exe') --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$dbPort" --user=root '--execute=CREATE DATABASE staynest_sandbox_verify'
 if($LASTEXITCODE -ne 0){throw 'Cannot create isolated schema'}
 $values=@{}
 foreach($line in Get-Content -LiteralPath (Join-Path $root '.env')){if($line -match '^\s*(VNPAY_TERMINAL|VNPAY_SECRET)\s*=\s*(.*?)\s*$'){$values[$Matches[1]]=$Matches[2].Trim('"').Trim("'")}}
 if(!$values.VNPAY_TERMINAL -or !$values.VNPAY_SECRET){throw 'Missing sandbox merchant in local .env'}
 $settings=@{SPRING_DATASOURCE_URL="jdbc:mysql://127.0.0.1:$dbPort/staynest_sandbox_verify?allowPublicKeyRetrieval=true&useSSL=false&connectionTimeZone=UTC";SPRING_DATASOURCE_USERNAME='root';SPRING_DATASOURCE_PASSWORD='';APP_PAYMENT_VNPAY_ENABLED='true';APP_PAYMENT_VNPAY_TERMINAL=$values.VNPAY_TERMINAL;APP_PAYMENT_VNPAY_SECRET=$values.VNPAY_SECRET;APP_PAYMENT_VNPAY_RETURN_URL="http://127.0.0.1:$FrontendPort/payment/return"}
 foreach($key in $settings.Keys){$environment[$key]=[Environment]::GetEnvironmentVariable($key,'Process');[Environment]::SetEnvironmentVariable($key,$settings[$key],'Process')}
 $backend=Start-Process $java -WindowStyle Hidden -WorkingDirectory (Join-Path $root 'backend') -ArgumentList @('-jar',$jar,"--server.port=$BackendPort",'--server.address=127.0.0.1','--spring.profiles.active=dev,migrations','--spring.jpa.show-sql=false','--app.media.seed=false','--app.booking.expiry.enabled=true') -PassThru -RedirectStandardOutput "$run/backend.log" -RedirectStandardError "$run/backend.err"
 $owned+=@{id=$backend.Id;match=$jar}
 foreach($key in $environment.Keys){[Environment]::SetEnvironmentVariable($key,$environment[$key],'Process')};$environment=@{}
 $ready=$false
 for($i=0;$i -lt 60;$i++){if($backend.HasExited){throw "Backend exited: $run/backend.log"};try{$r=Invoke-WebRequest "http://127.0.0.1:$BackendPort/api/v1/public/properties?size=1" -TimeoutSec 2;if($r.StatusCode -eq 200){$ready=$true;break}}catch{};Start-Sleep -Seconds 1}
 if(!$ready){throw 'Sandbox backend not ready'}
 @{run=$run;dbPort=$dbPort;backendUrl="http://127.0.0.1:$BackendPort";frontendUrl="http://127.0.0.1:$FrontendPort";processes=$owned}|ConvertTo-Json -Depth 5|Set-Content "$run/manifest.json"
 Set-Content (Join-Path $root 'target/sandbox-verification-current.txt') $run
 "Sandbox isolated ready: $run"
 "Backend: http://127.0.0.1:$BackendPort; MySQL port $dbPort; no app DB changes"
}catch{
 foreach($key in $environment.Keys){[Environment]::SetEnvironmentVariable($key,$environment[$key],'Process')}
 foreach($process in $owned){$p=Get-CimInstance Win32_Process -Filter "ProcessId=$($process.id)";if($p -and $p.CommandLine.Contains($process.match)){Stop-Process -Id $process.id}}
 throw
}

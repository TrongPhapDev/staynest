param([Parameter(Mandatory=$true)][string]$RunDirectory)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot))
$resolved=[IO.Path]::GetFullPath($RunDirectory)
if(!$resolved.StartsWith((Join-Path $root 'target/sandbox-live-'),[StringComparison]::OrdinalIgnoreCase)){throw 'Refusing path outside sandbox verification directory'}
$manifest=Get-Content -LiteralPath (Join-Path $resolved 'manifest.json') -Raw|ConvertFrom-Json
$processes=@($manifest.processes)
[array]::Reverse($processes)
foreach($owned in $processes){
 $p=Get-CimInstance Win32_Process -Filter "ProcessId=$($owned.id)"
 if($p -and $p.CommandLine -and $p.CommandLine.Contains($owned.match)){
  if($p.Name -eq 'mysqld.exe'){
   & 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqladmin.exe' --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$($manifest.dbPort)" --user=root shutdown
   if($LASTEXITCODE -ne 0){throw 'Could not cleanly stop owned sandbox MySQL'}
  }else{Stop-Process -Id $owned.id}
  "Stopped owned sandbox process $($owned.id)"
 }
}
'Logs and isolated data retained. Application DB and Docker untouched.'

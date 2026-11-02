param([Parameter(Mandatory=$true)][string]$RunDirectory)
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot))
$resolved=[IO.Path]::GetFullPath($RunDirectory)
$allowed=Join-Path $root 'target/frontend-live-'
if(!$resolved.StartsWith($allowed,[StringComparison]::OrdinalIgnoreCase)){throw 'Refusing path outside isolated test prefix'}
$manifest=Get-Content (Join-Path $resolved 'manifest.json') -Raw|ConvertFrom-Json
foreach($owned in @($manifest.processes)[2,1,0]){
    $p=Get-CimInstance Win32_Process -Filter "ProcessId=$($owned.id)"
    if($p -and $p.CommandLine.Contains($owned.match)){Stop-Process -Id $owned.id;Write-Output "Stopped owned verification process $($owned.id)"}
}
Write-Output 'Logs/datadir retained under target. No learning DB or service process was stopped.'

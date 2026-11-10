param(
    [int]$Port = 13006,
    [string]$ApiUrl = 'http://127.0.0.1:8081'
)
$ErrorActionPreference = 'Stop'
if ($Port -lt 1024 -or $Port -gt 65535 -or $ApiUrl -notmatch '^http://(127\.0\.0\.1|localhost):[0-9]{1,5}$') {
    throw 'Use a valid local port and loopback backend URL.'
}
$root = Split-Path $PSScriptRoot -Parent
$server = Join-Path $root 'frontend/.next/standalone/server.js'
if (-not (Test-Path -LiteralPath $server)) { throw 'Build the frontend first: pnpm --dir frontend build' }
$runtime = (Get-Command node -ErrorAction SilentlyContinue).Source
if (-not $runtime -or [int](& $runtime -p 'process.versions.node.split(".")[0]') -lt 24) {
    $runtime = Join-Path $env:USERPROFILE '.cache/codex-runtimes/codex-primary-runtime/dependencies/node/bin/node.exe'
    if (-not (Test-Path -LiteralPath $runtime)) { throw 'Node.js 24 or newer is required.' }
}
try {
    $null = Invoke-WebRequest -Uri "$ApiUrl/api/v1/public/properties?size=1" -TimeoutSec 10
} catch {
    throw "Backend $ApiUrl is not ready. Start StayNest Docker containers first, or specify -ApiUrl for your local backend."
}
Copy-Item (Join-Path $root 'frontend/public') (Join-Path $root 'frontend/.next/standalone') -Recurse -Force
Copy-Item (Join-Path $root 'frontend/.next/static') (Join-Path $root 'frontend/.next/standalone/.next') -Recurse -Force
$env:PORT = "$Port"
$env:HOSTNAME = '127.0.0.1'
$env:STAYNEST_API_URL = $ApiUrl
$env:APP_ORIGIN = "http://127.0.0.1:$Port"
Write-Host "Frontend http://127.0.0.1:$Port -> backend $ApiUrl"
& $runtime $server

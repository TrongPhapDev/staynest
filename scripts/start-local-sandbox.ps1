param(
    [int]$Port = 18082,
    [string]$FrontendOrigin = 'http://127.0.0.1:13006'
)
$ErrorActionPreference = 'Stop'
if ($Port -lt 1024 -or $Port -gt 65535 -or $FrontendOrigin -notmatch '^http://(127\.0\.0\.1|localhost):[0-9]{1,5}$') {
    throw 'Use a valid local backend port and loopback frontend origin.'
}
$root = Split-Path $PSScriptRoot -Parent
$values = @{}
foreach ($line in Get-Content -LiteralPath (Join-Path $root '.env')) {
    if ($line -match '^\s*(VNPAY_TERMINAL|VNPAY_SECRET)\s*=\s*(.*?)\s*$') {
        $values[$Matches[1]] = $Matches[2].Trim('"').Trim("'")
    }
}
if (-not $values.VNPAY_TERMINAL -or -not $values.VNPAY_SECRET) {
    throw 'Missing VNPAY_TERMINAL/VNPAY_SECRET in local .env.'
}
$env:APP_PAYMENT_VNPAY_ENABLED = 'true'
$env:APP_PAYMENT_VNPAY_TERMINAL = $values.VNPAY_TERMINAL
$env:APP_PAYMENT_VNPAY_SECRET = $values.VNPAY_SECRET
$env:APP_PAYMENT_VNPAY_RETURN_URL = "$FrontendOrigin/payment/return"
$jar = Join-Path $root 'backend/target/staynest-backend-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build the backend JAR first.' }
Push-Location (Join-Path $root 'backend')
try {
    & java -jar $jar "--server.port=$Port" '--spring.jpa.show-sql=false'
    if ($LASTEXITCODE -ne 0) { throw 'Local sandbox backend stopped with an error.' }
} finally {
    Pop-Location
}

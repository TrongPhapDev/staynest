$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $maven = if ($env:MAVEN_CMD) { $env:MAVEN_CMD } elseif (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } elseif ($IsWindows) { './mvnw.cmd' } else { './mvnw' }
    Push-Location backend
    try {
        & $maven -B -DskipTests package
        if ($LASTEXITCODE -ne 0) { throw 'Backend build failed' }
    } finally { Pop-Location }
    Push-Location frontend
    try {
        pnpm exec tsc --noEmit
        if ($LASTEXITCODE -ne 0) { throw 'Frontend typecheck failed' }
        pnpm typecheck:tests
        if ($LASTEXITCODE -ne 0) { throw 'Frontend test typecheck failed' }
        pnpm build
        if ($LASTEXITCODE -ne 0) { throw 'Frontend build failed' }
    } finally { Pop-Location }
} finally { Pop-Location }

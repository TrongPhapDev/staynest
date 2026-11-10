$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '../backend')
try {
    $classes = @(Get-ChildItem src/test/java -Recurse -Filter '*Test.java' | Where-Object {
        $candidateSource = Get-Content -LiteralPath $_.FullName -Raw
        $_.Name -notmatch 'IntegrationTest' -and
        $candidateSource -match '@ExtendWith|@WebMvcTest|@Test\b' -and
        $candidateSource -notmatch '@SpringBootTest|@DataJpaTest|@JdbcTest|@DataJdbcTest|@SpringJUnitConfig|@ContextConfiguration'
    } | ForEach-Object {
        $source = Get-Content -LiteralPath $_.FullName -Raw
        if ($source -notmatch '(?m)^package\s+([\w.]+);') { throw "Missing package: $($_.FullName)" }
        $Matches[1] + '.' + $_.BaseName
    })
    if ($classes.Count -eq 0) { throw 'No unit/MVC tests found' }
    $maven = if ($env:MAVEN_CMD) { $env:MAVEN_CMD } elseif (Get-Command mvn -ErrorAction SilentlyContinue) { 'mvn' } elseif ($IsWindows) { './mvnw.cmd' } else { './mvnw' }
    & $maven -B "-Dtest=$($classes -join ',')" test
    if ($LASTEXITCODE -ne 0) { throw 'Backend verification failed' }
} finally {
    Pop-Location
}

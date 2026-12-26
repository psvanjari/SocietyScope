param (
    [string]$PostgresService = "postgres",
    [string]$DbUser = "societyscope_user",
    [string]$DbName = "societyscope"
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$infraDir = Resolve-Path (Join-Path $scriptDir "..")
$sqlFile = Join-Path $scriptDir "seed-demo-data.sql"

if (-not (Test-Path $sqlFile)) {
    throw "Seed SQL file not found: $sqlFile"
}

Write-Host "Seeding PMR demo data into '$DbName' via Docker service '$PostgresService'..." -ForegroundColor Cyan

Push-Location $infraDir
try {
    Get-Content -Raw -Path $sqlFile | docker compose exec -T $PostgresService psql -v ON_ERROR_STOP=1 -U $DbUser -d $DbName
    if ($LASTEXITCODE -ne 0) {
        throw "psql failed with exit code $LASTEXITCODE"
    }
}
finally {
    Pop-Location
}

Write-Host "Demo seed complete!" -ForegroundColor Green

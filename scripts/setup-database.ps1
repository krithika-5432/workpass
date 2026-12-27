# Creates the database and its limited user, then saves the settings in .env.
# MySQL asks for your root password. This script never sees or stores it.
$ErrorActionPreference = 'Stop'

$projectFolder = Split-Path $PSScriptRoot -Parent
$envFile = Join-Path $projectFolder '.env'

if (Test-Path $envFile) {
    Write-Host 'A .env file already exists, so nothing was changed.'
    Write-Host 'To start again, rename or delete .env and run this script once more.'
    exit 0
}

# Make a random password for the website's own database user.
$bytes = New-Object byte[] 24
$generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$generator.GetBytes($bytes)
$generator.Dispose()
$appPassword = [System.BitConverter]::ToString($bytes).Replace('-', '')

$sql = Get-Content (Join-Path $PSScriptRoot 'create-database.sql') -Raw
$sql = $sql.Replace('__APP_PASSWORD__', $appPassword)

Write-Host 'Enter your MySQL root password when asked.'
$sql | mysql --host=localhost --port=3306 --user=root --password
if ($LASTEXITCODE -ne 0) {
    Write-Host 'The database was not created. Check the MySQL message above.'
    exit 1
}

@(
    'DB_URL=jdbc:mysql://localhost:3306/contractor_passport'
    'DB_USERNAME=passport_app'
    "DB_PASSWORD=$appPassword"
) | Set-Content $envFile -Encoding ascii

Write-Host 'Done. The database is ready and its settings are saved in .env.'

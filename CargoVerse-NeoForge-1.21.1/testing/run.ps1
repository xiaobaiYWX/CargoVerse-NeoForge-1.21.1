param(
    [ValidateSet('unit', 'verify', 'game')]
    [string]$Suite = 'verify',
    [switch]$Clean
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$gradle = Join-Path $projectRoot 'gradlew.bat'

if ($Clean) {
    & $gradle -p $projectRoot clean --no-daemon --configuration-cache
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

$task = switch ($Suite) {
    'unit' { 'test' }
    'verify' { 'verifyCargoVerse' }
    'game' { 'runGameTestServer' }
}

& $gradle -p $projectRoot '-PwithTests' $task --no-daemon --configuration-cache
exit $LASTEXITCODE

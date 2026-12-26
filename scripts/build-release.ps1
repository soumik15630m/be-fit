# Run under the Windows account that protected the signing password.
[CmdletBinding()]
param(
    [ValidateRange(1, 2100000000)][int]$BuildNumber = 1,
    [ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')][string]$ReleaseName = '1.0.0'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$store = Join-Path $root '.signing/repform.p12'
$passwordFile = Join-Path $root '.signing/password.dpapi'
if (!(Test-Path -LiteralPath $store) -or !(Test-Path -LiteralPath $passwordFile)) {
    throw 'Missing local signing files. Restore the original key before building an update.'
}

$original = @{}
foreach ($name in 'REPFORM_STORE','REPFORM_ALIAS','REPFORM_PASSWORD','REPFORM_KEY_PASSWORD') {
    $original[$name] = [Environment]::GetEnvironmentVariable($name)
}
Push-Location -LiteralPath $root
try {
    $passwordBytes = [Security.Cryptography.ProtectedData]::Unprotect(
        [IO.File]::ReadAllBytes($passwordFile), $null, [Security.Cryptography.DataProtectionScope]::CurrentUser)
    $env:REPFORM_STORE = $store
    $env:REPFORM_ALIAS = 'repform'
    $env:REPFORM_PASSWORD = [Text.Encoding]::UTF8.GetString($passwordBytes)
    $env:REPFORM_KEY_PASSWORD = $env:REPFORM_PASSWORD
    [Array]::Clear($passwordBytes, 0, $passwordBytes.Length)

    & .\gradlew.bat --no-daemon :app:assembleRelease :wear:assembleRelease "-PbuildNumber=$BuildNumber" "-PreleaseName=$ReleaseName"
    if ($LASTEXITCODE -ne 0) { throw 'Gradle release build failed.' }
    $output = New-Item -ItemType Directory -Force -Path "app/build/distributions/$BuildNumber"
    Copy-Item -LiteralPath 'app/build/outputs/apk/release/app-release.apk' -Destination (Join-Path $output.FullName "Repform-$BuildNumber.apk")
    Copy-Item -LiteralPath 'app/build/outputs/mapping/release/mapping.txt' -Destination $output.FullName
    Copy-Item -LiteralPath 'wear/build/outputs/apk/release/wear-release.apk' -Destination (Join-Path $output.FullName "Repform-Wear-$BuildNumber.apk")
    Copy-Item -LiteralPath 'wear/build/outputs/mapping/release/mapping.txt' -Destination (Join-Path $output.FullName "wear-mapping.txt")
    Write-Output "Signed phone and watch APKs and R8 mappings saved in $($output.FullName)"
} finally {
    foreach ($name in $original.Keys) {
        # PowerShell coerces $null to an empty string for this .NET overload.
        # Gradle treats an empty REPFORM_STORE as a configured keystore path.
        if ($null -eq $original[$name]) {
            [Environment]::SetEnvironmentVariable($name, [NullString]::Value)
        } else {
            [Environment]::SetEnvironmentVariable($name, $original[$name])
        }
    }
    Pop-Location
}

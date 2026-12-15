# Copyright 2026 host4ideas (https://github.com/host4ideas)
# Copyright 2026 LocalWarmEdge contributors
# SPDX-License-Identifier: Apache-2.0
#
# Loads the LocalWarmEdge release signing keystore and password from Azure Key Vault,
# exposes them to Gradle through the LWE_* environment variables, and runs Gradle.
#
# Usage (from anywhere):
#   .\scripts\build-release-azure.ps1                                # bundleRelease + assembleRelease
#   .\scripts\build-release-azure.ps1 testDebugUnitTest bundleRelease
#
# Requires Azure CLI logged in (`az login`) or AZURE_TENANT_ID / AZURE_CLIENT_ID /
# AZURE_CLIENT_SECRET for a service principal, with Key Vault Secrets User or Officer on the vault.

param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$GradleArgs
)

$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent $PSScriptRoot
$propertiesPath = Join-Path $repoRoot 'keystore.properties'

$VaultName = $env:LWE_AZURE_KEYVAULT
if (-not $VaultName -and (Test-Path $propertiesPath)) {
    $match = Get-Content $propertiesPath -ErrorAction SilentlyContinue |
        Select-String -Pattern '^\s*azureKeyVault\s*=\s*(.+?)\s*$' |
        Select-Object -First 1
    if ($match) {
        $VaultName = $match.Matches[0].Groups[1].Value.Trim()
    }
}
if (-not $VaultName) {
    $VaultName = 'localwarmedge-signing-kv'
}

$keystoreSecret = if ($env:LWE_AZURE_KEYSTORE_SECRET) { $env:LWE_AZURE_KEYSTORE_SECRET } else { 'localwarmedge-upload-keystore' }
$passwordSecret = if ($env:LWE_AZURE_PASSWORD_SECRET) { $env:LWE_AZURE_PASSWORD_SECRET } else { 'localwarmedge-upload-password' }
$aliasSecret = if ($env:LWE_AZURE_ALIAS_SECRET) { $env:LWE_AZURE_ALIAS_SECRET } else { 'localwarmedge-upload-alias' }

function Get-KeyVaultSecret([string]$Name) {
    $value = & az keyvault secret show --vault-name $VaultName --name $Name --query value -o tsv 2>$null
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($value)) {
        throw "Could not read Azure Key Vault secret '$Name' from '$VaultName'. Run 'az login' and check Key Vault Secrets User/Officer access."
    }
    return $value.Trim()
}

Write-Host "Loading signing secrets from Azure Key Vault '$VaultName'..."
$keystoreBase64 = Get-KeyVaultSecret $keystoreSecret
$password = Get-KeyVaultSecret $passwordSecret
$alias = Get-KeyVaultSecret $aliasSecret

try {
    $keystoreBytes = [Convert]::FromBase64String($keystoreBase64)
} catch {
    throw "Secret '$keystoreSecret' in '$VaultName' is not valid base64."
}

$keystoreDir = Join-Path $env:USERPROFILE '.localwarmedge\azure'
New-Item -ItemType Directory -Force -Path $keystoreDir | Out-Null
$keystorePath = Join-Path $keystoreDir 'localwarmedge-upload.jks'
[IO.File]::WriteAllBytes($keystorePath, $keystoreBytes)

$env:LWE_KEYSTORE_PATH = $keystorePath
$env:LWE_KEYSTORE_PASSWORD = $password
$env:LWE_KEY_ALIAS = $alias
$env:LWE_KEY_PASSWORD = $password

if (-not $GradleArgs -or $GradleArgs.Count -eq 0) {
    $GradleArgs = @('bundleRelease', 'assembleRelease')
}

Push-Location $repoRoot
try {
    & (Join-Path $repoRoot 'gradlew.bat') @GradleArgs
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $code

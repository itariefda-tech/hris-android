$ErrorActionPreference = "Stop"

$artifact = Join-Path $PSScriptRoot "..\app\build\outputs\bundle\release\app-release.aab"
if (-not (Test-Path -LiteralPath $artifact -PathType Leaf)) {
    throw "Release AAB not found: $artifact"
}

$hash = Get-FileHash -LiteralPath $artifact -Algorithm SHA256
Write-Output "AAB: $($hash.Path)"
Write-Output "SHA-256: $($hash.Hash.ToLowerInvariant())"

$verification = & jarsigner -verify -verbose -certs $artifact 2>&1
if ($LASTEXITCODE -ne 0 -or -not ($verification -match "jar verified")) {
    throw "AAB signature verification failed or the bundle is unsigned."
}

Write-Output "Signature: verified"

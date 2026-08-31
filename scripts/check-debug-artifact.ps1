$ErrorActionPreference = "Stop"
$artifact = "app/build/outputs/apk/debug/app-debug.apk"

if (-not (Test-Path $artifact -PathType Leaf)) {
    throw "Debug APK not found: $artifact"
}

Get-FileHash -Algorithm SHA256 $artifact


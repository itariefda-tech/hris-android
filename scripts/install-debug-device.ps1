param(
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$repository = Split-Path $PSScriptRoot -Parent
$propertiesPath = Join-Path $repository "local.properties"
$apkPath = Join-Path $repository "app\build\outputs\apk\debug\app-debug.apk"

$connected = @(adb devices | Select-Object -Skip 1 | ForEach-Object {
    if ($_ -match '^(\S+)\s+device$') { $Matches[1] }
})
if ($Serial) {
    if ($connected -notcontains $Serial) { throw "Requested Android device is not connected and authorized." }
    $device = $Serial
} elseif ($connected.Count -eq 1) {
    $device = $connected[0]
} elseif ($connected.Count -eq 0) {
    throw "No authorized Android device is connected."
} else {
    throw "Multiple devices are connected; pass -Serial explicitly."
}

if (-not (Test-Path -LiteralPath $apkPath -PathType Leaf)) {
    throw "Debug APK is missing. Run assembleDebug first."
}

$baseUrlLine = Get-Content -LiteralPath $propertiesPath -ErrorAction SilentlyContinue |
    Where-Object { $_ -match '^hrisDebugBaseUrl=' } |
    Select-Object -First 1
if ($baseUrlLine) {
    $encodedUrl = ($baseUrlLine -split '=', 2)[1].Trim()
    $configuredUrl = $encodedUrl.Replace('\:', ':').Replace('\\', '\')
    $uri = [Uri]$configuredUrl
    if ($uri.Host -in @('127.0.0.1', 'localhost')) {
        adb -s $device reverse "tcp:$($uri.Port)" "tcp:$($uri.Port)" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "USB reverse bridge could not be configured." }
        Write-Output "USB_REVERSE_PORT=$($uri.Port)"
    }
}

adb -s $device install -r $apkPath
if ($LASTEXITCODE -ne 0) { throw "Debug APK installation failed." }

$hash = (Get-FileHash -LiteralPath $apkPath -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Output "DEVICE=$device"
Write-Output "APK_SHA256=$hash"

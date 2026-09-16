param(
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$packageName = "id.my.feira.app.hris.mobile.debug"
$activityName = "id.my.feira.app.hris.mobile.MainActivity"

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

$model = (adb -s $device shell getprop ro.product.model).Trim()
$sdk = (adb -s $device shell getprop ro.build.version.sdk).Trim()
$package = adb -s $device shell dumpsys package $packageName
$packageText = $package -join "`n"
if ($LASTEXITCODE -ne 0 -or $packageText -notmatch 'versionCode=8') {
    throw "Expected A13 debug candidate versionCode 8 is not installed."
}
$versionName = ([regex]::Match($packageText, 'versionName=([^\s]+)')).Groups[1].Value

adb -s $device shell am force-stop $packageName | Out-Null
$launch = adb -s $device shell am start -W -n "$packageName/$activityName"
if ($LASTEXITCODE -ne 0 -or -not ($launch -match 'Status: ok')) {
    throw "Cold launch did not report Status: ok."
}
$resumed = adb -s $device shell dumpsys activity activities
if (($resumed -join "`n") -notmatch [regex]::Escape("$packageName/$activityName")) {
    throw "MainActivity is not present in the resumed activity state."
}

$launchTime = ([regex]::Match(($launch -join "`n"), 'TotalTime:\s*(\d+)')).Groups[1].Value
Write-Output "A13_DEVICE_SMOKE=PASS"
Write-Output "SERIAL=$device"
Write-Output "MODEL=$model"
Write-Output "API=$sdk"
Write-Output "VERSION=$versionName"
Write-Output "COLD_LAUNCH_MS=$launchTime"

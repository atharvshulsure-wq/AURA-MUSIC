<#
.SYNOPSIS
    AURA | One-Click Native Android APK Builder & Samsung Device Installer
    Designed for Atharv's Windows setup (Dell Latitude 3410 + Samsung Galaxy F16 5G).
#>

$ErrorActionPreference = "Stop"
Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "  AURA | NATIVE ANDROID MUSIC ECOSYSTEM APK BUILDER" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Detect Android SDK on Windows
$DefaultSdkPath = "$env:LOCALAPPDATA\Android\Sdk"
if (-not $env:ANDROID_HOME -and (Test-Path $DefaultSdkPath)) {
    $env:ANDROID_HOME = $DefaultSdkPath
}

if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) {
    $EscapedSdk = $env:ANDROID_HOME -replace "\\", "\\"
    Set-Content -Path "local.properties" -Value "sdk.dir=$EscapedSdk" -Encoding UTF8
    Write-Host "[OK] Found Android SDK at: $env:ANDROID_HOME" -ForegroundColor Green
} else {
    Write-Host "[INFO] Android SDK not found in default path. Opening project in Android Studio will auto-configure local.properties." -ForegroundColor Yellow
}

# 2. Check Gradle Wrapper or local Gradle / Android Studio JBR
if (Test-Path ".\gradlew.bat") {
    Write-Host "[BUILD] Running Unit Tests & Assembling Debug + Release APKs..." -ForegroundColor Cyan
    .\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
} elseif (Get-Command "gradle" -ErrorAction SilentlyContinue) {
    Write-Host "[BUILD] Generating Gradle Wrapper and building APKs..." -ForegroundColor Cyan
    gradle wrapper
    .\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
} else {
    Write-Host "[ACTION REQUIRED] Open this folder in Android Studio and click Build -> Build Bundle(s) / APK(s) -> Build APK(s)." -ForegroundColor Yellow
    exit 0
}

$DebugApk = "app\build\outputs\apk\debug\app-debug.apk"
$ReleaseApk = "app\build\outputs\apk\release\app-release.apk"

if (Test-Path $DebugApk) {
    Write-Host "`n[SUCCESS] Debug APK generated at:   $((Resolve-Path $DebugApk).Path)" -ForegroundColor Green
}
if (Test-Path $ReleaseApk) {
    Write-Host "[SUCCESS] Release APK generated at: $((Resolve-Path $ReleaseApk).Path)" -ForegroundColor Green
}

# 3. Optional Auto-Install onto connected Samsung Galaxy F16 5G via ADB
$AdbPath = "$env:ANDROID_HOME\platform-tools\adb.exe"
if ((Test-Path $AdbPath) -and (Test-Path $DebugApk)) {
    $Devices = & $AdbPath devices | Select-String -Pattern "\tdevice$"
    if ($Devices) {
        Write-Host "`n[INSTALL] Samsung device detected via ADB. Installing AURA Debug APK..." -ForegroundColor Cyan
        & $AdbPath install -r $DebugApk
        Write-Host "[INSTALLED] AURA is now installed on your phone!" -ForegroundColor Green
    } else {
        Write-Host "`n[TIP] Connect your Samsung phone with USB Debugging enabled (or copy $DebugApk to your phone) to install." -ForegroundColor Yellow
    }
}

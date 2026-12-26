param(
  [Parameter(Mandatory = $true)][string]$Tag,
  [string]$Notes = "Cập nhật và cải thiện DepthClock."
)

$ErrorActionPreference = "Stop"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = "$env:LOCALAPPDATA\Android\Sdk"

Write-Host "Running unit tests and assembling release APK..." -ForegroundColor Cyan
.\gradlew.bat testDebugUnitTest assembleRelease --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Gradle build failed!" }

$srcApk = "app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $srcApk)) { throw "Release APK not found at $srcApk" }

$assetName = "DepthClock-$Tag-release.apk"
$dstApk = "build\$assetName"
New-Item -ItemType Directory -Force -Path "build" | Out-Null
Copy-Item -LiteralPath $srcApk -Destination $dstApk -Force

Write-Host "Creating GitHub Release $Tag with $assetName..." -ForegroundColor Cyan
$gh = "C:\Program Files\GitHub CLI\gh.exe"
& $gh release create $Tag $dstApk --title "DepthClock $Tag" --notes $Notes --latest
if ($LASTEXITCODE -ne 0) { throw "gh release create failed!" }

Write-Host "Done! Release $Tag is live — DepthClock app will detect it automatically." -ForegroundColor Green

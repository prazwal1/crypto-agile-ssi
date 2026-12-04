<#
.SYNOPSIS
  Builds the ML-DSA keystore spike APK without Gradle, installs it on the phone,
  runs it and saves the results under evidence\.

.DESCRIPTION
  Toolchain: JDK 17-21 (env\wallet\find-jdk.ps1), Android SDK build-tools (aapt2, d8,
  zipalign, apksigner) and an android.jar from platforms\. Compiles against the newest
  installed platform; the ML-DSA algorithm names are plain strings, so API 37 headers are
  not required. Does not touch the wallet working copy.

  Run from anywhere:
    powershell -ExecutionPolicy Bypass -File spikes\keystore-mldsa\run-spike.ps1
#>
param([int]$TimeoutSec = 180)
$ErrorActionPreference = "Stop"
$here = $PSScriptRoot
$repo = (Resolve-Path (Join-Path $here "..\..")).Path
. (Join-Path $repo "env\wallet\find-jdk.ps1")

function Step($m) { Write-Host "== $m" -ForegroundColor Cyan }
function Fail($m) { Write-Host $m -ForegroundColor Red; exit 1 }

# --- toolchain ---
$jdk = Find-SupportedJdk
if (-not $jdk) { Show-JdkCandidates; Fail "No JDK 17-21 found." }
$env:JAVA_HOME = $jdk.Home
$env:PATH = (Join-Path $jdk.Home "bin") + ";" + $env:PATH
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = Join-Path $sdk "platform-tools\adb.exe"
if (-not (Test-Path $adb)) { Fail "adb not found at $adb" }
$bt = Get-ChildItem (Join-Path $sdk "build-tools") -Directory | Sort-Object { [version]($_.Name -replace '[^0-9.].*$','') } -Descending | Select-Object -First 1
if (-not $bt) { Fail "No build-tools under $sdk" }
$plat = Get-ChildItem (Join-Path $sdk "platforms") -Directory | Where-Object { Test-Path (Join-Path $_.FullName "android.jar") } |
        Sort-Object { [int]([regex]::Match($_.Name,'\d+').Value) } -Descending | Select-Object -First 1
if (-not $plat) { Fail "No platforms\android-*\android.jar under $sdk" }
$androidJar = Join-Path $plat.FullName "android.jar"
Step "JDK $($jdk.Major) at $($jdk.Home); build-tools $($bt.Name); $($plat.Name)"

# --- build ---
$build = Join-Path $here "build"
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$build\classes", "$build\dex" | Out-Null

Step "javac"
$srcs = Get-ChildItem (Join-Path $here "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$javacArgs = @("-nowarn", "-source", "8", "-target", "8", "-encoding", "UTF-8", "-bootclasspath", $androidJar, "-d", "$build\classes") + $srcs
& javac $javacArgs
if ($LASTEXITCODE -ne 0) { Fail "javac failed" }

Step "d8"
$classes = Get-ChildItem "$build\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
$d8Args = @("--release", "--min-api", "28", "--lib", $androidJar, "--output", "$build\dex") + $classes
& (Join-Path $bt.FullName "d8.bat") $d8Args
if ($LASTEXITCODE -ne 0) { Fail "d8 failed" }

Step "aapt2 link"
& (Join-Path $bt.FullName "aapt2.exe") link -o "$build\base.apk" --manifest (Join-Path $here "AndroidManifest.xml") `
    -I $androidJar --min-sdk-version 28 --target-sdk-version 35 --version-code 1 --version-name 1.0
if ($LASTEXITCODE -ne 0) { Fail "aapt2 failed" }

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\base.apk", "Update")
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", "classes.dex") | Out-Null
$zip.Dispose()

Step "zipalign and sign"
& (Join-Path $bt.FullName "zipalign.exe") -p -f 4 "$build\base.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { Fail "zipalign failed" }
$ks = Join-Path $env:USERPROFILE ".android\debug.keystore"
if (-not (Test-Path $ks)) {
  New-Item -ItemType Directory -Force -Path (Split-Path $ks) | Out-Null
  & keytool -genkeypair -keystore $ks -storepass android -alias androiddebugkey -keypass android `
      -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" | Out-Null
}
& (Join-Path $bt.FullName "apksigner.bat") sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --ks-key-alias androiddebugkey --out "$build\pqc-spike.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { Fail "apksigner failed" }

# --- run on the phone ---
$pkg = "th.ac.ait.pqcspike"
if (-not (& $adb devices | Select-String "\tdevice$")) { Fail "No phone visible to adb. Connect USB or run env\wallet\connect-phone.ps1." }
Step "install and run"
& $adb install -r -t "$build\pqc-spike.apk"
if ($LASTEXITCODE -ne 0) { Fail "adb install failed" }
& $adb logcat -c
& $adb shell am force-stop $pkg
& $adb shell run-as $pkg rm -f files/result.txt 2>$null   # never read a previous run's result
& $adb shell am start -n "$pkg/.MainActivity" | Out-Null

$deadline = (Get-Date).AddSeconds($TimeoutSec)
$result = $null
while ((Get-Date) -lt $deadline) {
  Start-Sleep -Seconds 3
  $r = & $adb exec-out run-as $pkg cat files/result.txt 2>$null
  if ($r -and ($r -join "`n") -match "(?m)^DONE") { $result = $r; break }
  Write-Host "  waiting..."
}

# --- evidence ---
$ev = Join-Path $repo ("evidence\" + (Get-Date -Format "yyyy-MM-dd-HHmm") + "-keystore-mldsa")
New-Item -ItemType Directory -Force -Path $ev | Out-Null
if ($result) { $result | Set-Content -Encoding UTF8 (Join-Path $ev "result.txt") }
& $adb logcat -d -v time -s PQCSPIKE keystore2 KeyMint | Set-Content -Encoding UTF8 (Join-Path $ev "logcat.txt")
$props = "ro.product.model","ro.build.fingerprint","ro.build.version.release","ro.build.version.sdk",
         "ro.build.version.security_patch","ro.hardware.keystore","ro.boot.verifiedbootstate"
$props | ForEach-Object { "$_=" + (& $adb shell getprop $_) } | Set-Content -Encoding UTF8 (Join-Path $ev "device-props.txt")
Copy-Item (Join-Path $here "src\th\ac\ait\pqcspike\MainActivity.java") $ev

if (-not $result) { Fail "No result within $TimeoutSec s. Check the phone screen and $ev\logcat.txt" }
Step "Results ($ev)"
$result | Where-Object { $_ -match "GEN=|SIGN=|WRAP=|FAIL|^android=|^model=|feature|^#" } | ForEach-Object { Write-Host $_ }
Write-Host "`nUninstall when done: & '$adb' uninstall $pkg"

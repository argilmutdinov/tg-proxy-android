param([string]$SdkRoot)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Check-Exit([string]$Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed (exit $LASTEXITCODE)" }
}

if (-not $SdkRoot) {
    $SdkRoot = if ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT }
    elseif ($env:ANDROID_HOME) { $env:ANDROID_HOME }
    elseif (Test-Path "$env:LOCALAPPDATA\Android\Sdk") { "$env:LOCALAPPDATA\Android\Sdk" }
    elseif (Test-Path (Join-Path $PSScriptRoot '..\android-sdk')) { Join-Path $PSScriptRoot '..\android-sdk' }
    else { Join-Path $PSScriptRoot '.android-sdk' }
}
$SdkRoot = [IO.Path]::GetFullPath($SdkRoot)
$env:ANDROID_SDK_ROOT = $SdkRoot
$env:ANDROID_HOME = $SdkRoot

# Keep the preview signing identity stable across SDK reinstalls.
$projectAndroidHome = Join-Path $PSScriptRoot '.android-user'
$localDebugKey = Join-Path $projectAndroidHome 'debug.keystore'
if (Test-Path -LiteralPath $localDebugKey) {
    $env:ANDROID_USER_HOME = $projectAndroidHome
}
$manager = Join-Path $SdkRoot 'cmdline-tools\latest\bin\sdkmanager.bat'
if (-not (Test-Path -LiteralPath $manager)) {
    $existing = Get-ChildItem (Join-Path $SdkRoot 'cmdline-tools') -Directory -ErrorAction SilentlyContinue |
        ForEach-Object {Join-Path $_.FullName 'bin\sdkmanager.bat'} |
        Where-Object {Test-Path -LiteralPath $_} | Select-Object -First 1
    if ($existing) { $manager = $existing }
}
if (-not (Test-Path -LiteralPath $manager)) {
    Write-Host "Downloading official Android command-line tools into $SdkRoot"
    $download = Join-Path $SdkRoot 'commandlinetools-win-15859902_latest.zip'
    $stage = Join-Path $SdkRoot 'cmdline-tools-bootstrap'
    New-Item -ItemType Directory -Force -Path $SdkRoot | Out-Null
    Invoke-WebRequest -Uri 'https://dl.google.com/android/repository/commandlinetools-win-15859902_latest.zip' -OutFile $download
    $expected = '90ae805d20434428bffcb699c290860f19bb5f66a67e6b330067e3de801fb04a'
    if ((Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash -ne $expected) {
        throw 'Android tools archive checksum does not match.'
    }
    Expand-Archive -LiteralPath $download -DestinationPath $stage -Force
    $latest = Join-Path $SdkRoot 'cmdline-tools\latest'
    if (Test-Path -LiteralPath $latest) { throw "Incomplete SDK directory: $latest. Choose another SdkRoot." }
    New-Item -ItemType Directory -Force -Path (Split-Path $latest) | Out-Null
    Move-Item -LiteralPath (Join-Path $stage 'cmdline-tools') -Destination $latest
}
$ndkVersion = '28.2.13676358'
Write-Host 'Android SDK licenses may require your review and acceptance.'
& $manager "--sdk_root=$SdkRoot" --licenses
Check-Exit 'SDK licenses'
& $manager "--sdk_root=$SdkRoot" --install 'platforms;android-35' 'build-tools;36.0.0' "ndk;$ndkVersion"
Check-Exit 'Android SDK / NDK'

# Gradle reads sdk.dir from local.properties ahead of environment variables.
# Refresh the obsolete path without removing any other local properties.
$localProperties = Join-Path $PSScriptRoot 'local.properties'
$localText = if (Test-Path -LiteralPath $localProperties) { [IO.File]::ReadAllText($localProperties) } else { '' }
$sdkLine = 'sdk.dir=' + $SdkRoot.Replace('\','/')
$localText = [regex]::Replace($localText, '(?m)^sdk\.dir=.*(?:\r?\n|$)', '')
$localText = $localText.TrimEnd() + "`n" + $sdkLine + "`n"
[IO.File]::WriteAllText($localProperties, $localText, [Text.UTF8Encoding]::new($false))
$ndk = Join-Path $SdkRoot "ndk\$ndkVersion"
$bin = Join-Path $ndk 'toolchains\llvm\prebuilt\windows-x86_64\bin'
$env:ANDROID_NDK_HOME = $ndk
$env:NDK_HOME = $ndk

& rustup target add aarch64-linux-android armv7-linux-androideabi
Check-Exit 'Rust Android targets'

$targets = @(
    @{Target='aarch64-linux-android'; Abi='arm64-v8a'; Clang='aarch64-linux-android24-clang.cmd'; Env='AARCH64_LINUX_ANDROID'; Cc='aarch64_linux_android'},
    @{Target='armv7-linux-androideabi'; Abi='armeabi-v7a'; Clang='armv7a-linux-androideabi21-clang.cmd'; Env='ARMV7_LINUX_ANDROIDEABI'; Cc='armv7_linux_androideabi'}
)
foreach ($t in $targets) {
    $clang = Join-Path $bin $t.Clang
    if (-not (Test-Path -LiteralPath $clang)) { throw "NDK compiler missing: $clang" }
    [Environment]::SetEnvironmentVariable("CARGO_TARGET_$($t.Env)_LINKER", $clang, 'Process')
    [Environment]::SetEnvironmentVariable("CC_$($t.Cc)", $clang, 'Process')
    [Environment]::SetEnvironmentVariable("AR_$($t.Cc)", (Join-Path $bin 'llvm-ar.exe'), 'Process')
    & cargo build --locked --release --target $t.Target
    Check-Exit "Rust $($t.Target)"
    $so = Join-Path $PSScriptRoot "target\$($t.Target)\release\libtgwsproxy.so"
    if (-not (Test-Path -LiteralPath $so)) { throw "Missing freshly built library: $so" }
    $dest = Join-Path $PSScriptRoot "app\src\main\jniLibs\$($t.Abi)"
    New-Item -ItemType Directory -Force -Path $dest | Out-Null
    Copy-Item -LiteralPath $so -Destination (Join-Path $dest 'libtgwsproxy.so') -Force
}

& .\gradlew.bat :app:assembleUniversalDebug --no-daemon
Check-Exit 'Gradle APK build'
$apk = Join-Path $PSScriptRoot 'app\build\outputs\apk\universal\debug\app-universal-debug.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw "APK not found: $apk" }
$signer = Join-Path $SdkRoot 'build-tools\36.0.0\apksigner.bat'
& $signer verify --verbose $apk
Check-Exit 'APK signature verification'
$release = Join-Path $PSScriptRoot 'app\release'
New-Item -ItemType Directory -Force -Path $release | Out-Null
$output = Join-Path $release 'TG-Proxy-0.1.2-universal.apk'
Copy-Item -LiteralPath $apk -Destination $output -Force
Write-Host "APK ready: $output"
Get-FileHash -LiteralPath $output -Algorithm SHA256

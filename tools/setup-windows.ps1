# Instala el entorno de desarrollo portable. No modifica PATH ni el registro.
# Uso: pwsh tools/setup-windows.ps1 [-Root C:\Sw\live-keys-dev] [-SkipAndroid]
# Al instalar los paquetes de Android se aceptan las licencias del SDK de Google.
param(
    [string]$Root = 'C:\Sw\live-keys-dev',
    [switch]$SkipAndroid
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false

$downloads = Join-Path $Root 'downloads'
New-Item -ItemType Directory -Force $downloads | Out-Null

function Install-Archive($Name, $Url, $Algorithm, $Hash, $Destination) {
    if (Test-Path (Join-Path $Destination '.installed')) { Write-Host "ok   $Name"; return }
    $file = Join-Path $downloads ([uri]::UnescapeDataString(($Url -split '/')[-1]))
    if (-not (Test-Path $file)) {
        Write-Host "baja $Name"
        curl.exe -sSfL --retry 3 -o "$file.part" $Url
        if ($LASTEXITCODE) { throw "Descarga fallida: $Url" }
        Move-Item "$file.part" $file
    }
    $actual = (Get-FileHash $file -Algorithm $Algorithm).Hash
    if ($actual -ne $Hash) { Remove-Item $file; throw "Checksum incorrecto en ${Name}: $actual" }
    New-Item -ItemType Directory -Force $Destination | Out-Null
    & "$env:SystemRoot\System32\tar.exe" -xf $file -C $Destination
    if ($LASTEXITCODE) { throw "Extracción fallida: $file" }
    New-Item -ItemType File -Force (Join-Path $Destination '.installed') | Out-Null
    Remove-Item $file
    Write-Host "ok   $Name"
}

$fluid = 'https://github.com/FluidSynth/fluidsynth/releases/download/v2.6.4'
Install-Archive 'FluidSynth 2.6.4 Windows' "$fluid/fluidsynth-v2.6.4-win10-x64-cpp11.zip" SHA256 `
    'c61d0a5df1228b67efed6d7265ca51075153f6d7edb5d38bbb5fc4b806282ac4' "$Root\fluidsynth-windows"
Install-Archive 'FluidSynth 2.6.4 Android' "$fluid/fluidsynth-v2.6.4-android24.zip" SHA256 `
    'cad75bcb19fc0d4f8cf3cf64401496e4486ae78730ae2bc48ce6e1115f1ed127' "$Root\fluidsynth-android"
Install-Archive 'llvm-mingw 20261215' `
    'https://github.com/mstorsjo/llvm-mingw/releases/download/20261215/llvm-mingw-20261215-ucrt-x86_64.zip' SHA256 `
    '3a8a99a53ba23f48e8f9c41214e3170a97aeb1b0b7d9dd2eb4e2c514669a2797' "$Root\llvm-mingw"
Install-Archive 'JDK Temurin 21.0.13.1+2' `
    'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip' SHA256 `
    'bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2' "$Root\jdk"
Install-Archive 'Android cmdline-tools 17093898' `
    'https://dl.google.com/android/repository/commandlinetools-win-17093898_latest.zip' SHA1 `
    '967ec3b35648fec8bb5720e2745b04073767a1ce' "$Root\sdk-bootstrap"

Install-Archive 'Oboe 1.11.2 (fuente)' `
    'https://github.com/google/oboe/archive/refs/tags/1.11.2.tar.gz' SHA256 `
    'fcd94c23221770dd720c458c0f49794c4adbb94568ccdf5aaa05a3bcb1e46bf6' "$Root\oboe"
Install-Archive 'Gradle 9.9.4' `
    'https://services.gradle.org/distributions/gradle-9.9.4-bin.zip' SHA256 `
    'b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b' "$Root\gradle"

if ($SkipAndroid) { return }

$env:JAVA_HOME = (Get-ChildItem "$Root\jdk" -Directory | Select-Object -First 1).FullName
$sdk = "$Root\sdk"
New-Item -ItemType Directory -Force $sdk | Out-Null
$sdkmanager = "$Root\sdk-bootstrap\cmdline-tools\bin\sdkmanager.bat"
$packages = Get-Content (Join-Path $PSScriptRoot 'android-packages.txt') | Where-Object { $_ -and $_ -notmatch '^#' }
& $sdkmanager "--sdk_root=$sdk" @packages | Out-Null
# sdkmanager devuelve 0 aunque no encuentre un paquete: se comprueba en disco.
foreach ($p in $packages) {
    if (-not (Test-Path (Join-Path $sdk $p))) { throw "No se instaló el paquete $p" }
}
Write-Host "ok   paquetes Android: $($packages -join ', ')"

# avdmanager localiza el SDK por su propia ubicación.
$tools = "$sdk\cmdline-tools\latest"
if (-not (Test-Path $tools)) {
    New-Item -ItemType Directory -Force "$sdk\cmdline-tools" | Out-Null
    Copy-Item -Recurse "$Root\sdk-bootstrap\cmdline-tools" $tools
}
$env:ANDROID_HOME = $sdk
$env:ANDROID_USER_HOME = "$Root\android-home"
$env:ANDROID_AVD_HOME = "$Root\avd"
New-Item -ItemType Directory -Force $env:ANDROID_USER_HOME, $env:ANDROID_AVD_HOME | Out-Null
if (-not (Test-Path "$env:ANDROID_AVD_HOME\livekeys.avd")) {
    'no' | & "$tools\bin\avdmanager.bat" create avd -n livekeys -k 'system-images;android-36;default;x86_64' -d pixel_6 | Out-Null
    if (-not (Test-Path "$env:ANDROID_AVD_HOME\livekeys.avd")) { throw 'No se pudo crear el emulador' }
}
# Pantalla horizontal de fábrica. Con un teléfono vertical girado, el emulador 37.3.10
# intercambia las escalas de X e Y y los clics caen en otro botón.
$avdConfig = "$env:ANDROID_AVD_HOME\livekeys.avd\config.ini"
$screen = 'hw.lcd.width=2400', 'hw.lcd.height=1080', 'hw.initialOrientation=landscape', 'skin.name=2400x1080',
    'skin.path=2400x1080', 'showDeviceFrame=no'
$keys = ($screen | ForEach-Object { [regex]::Escape($_.Split('=')[0]) }) -join '|'
Set-Content $avdConfig (@(Get-Content $avdConfig | Where-Object { $_ -notmatch "^($keys)\s*=" }) + $screen)
Write-Host 'ok   emulador livekeys'

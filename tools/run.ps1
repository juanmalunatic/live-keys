# Abre el emulador si hace falta, compila, instala y abre la app.
# -Phone usa el teléfono conectado en vez del emulador.
param([switch]$Phone)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
. "$PSScriptRoot\env.ps1"
$repo = Split-Path $PSScriptRoot
$target = if ($Phone) { '-d' } else { '-e' }
if (-not $Phone -and -not ((& $adb devices) -match '^emulator-\d+\s+device')) {
    Start-Process $emulator '-avd livekeys -gpu host -no-boot-anim'
    & $adb -e wait-for-device
    while ((& $adb -e shell getprop sys.boot_completed) -ne '1') { Start-Sleep 1 }
}
# El emulador abre parado y la app es horizontal: se gira si hace falta.
if (-not $Phone -and "$(& $adb -e emu sensor get acceleration)" -match '= (-?[\d.]+):(-?[\d.]+)' -and
    [math]::Abs([double]$Matches[1]) -lt [math]::Abs([double]$Matches[2])) {
    & $adb -e emu rotate | Out-Null
}
& $gradle -p $repo assembleDebug --console=plain -q
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $adb $target install -r "$repo\app\build\outputs\apk\debug\app-debug.apk"
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& $adb $target shell am start -n com.livekeys.app/.MainActivity

# Corre L0 (Windows) y L1 (emulador) sin intervención. Código de salida 0 = todo en verde.
# Usa el emulador abierto, o arranca uno sin ventana y lo cierra al final.
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
. "$PSScriptRoot\env.ps1"
$repo = Split-Path $PSScriptRoot
$started = $null
if (-not ((& $adb devices) -match '^emulator-\d+\s+device')) {
    $started = Start-Process $emulator '-avd livekeys -no-window -no-boot-anim -no-snapshot-save' -PassThru -WindowStyle Hidden
}
try {
    # L0 corre a la vez que se compila la app.
    $l0 = Start-Job { & pwsh -NoProfile -File "$using:PSScriptRoot\test-l0.ps1"; "L0_EXIT=$LASTEXITCODE" }
    & $gradle -p $repo assembleDebug assembleDebugAndroidTest --console=plain -q
    $buildOk = $LASTEXITCODE -eq 0
    $l0Output = $l0 | Receive-Job -Wait -AutoRemoveJob
    $l0Ok = $l0Output -contains 'L0_EXIT=0'
    if (-not $l0Ok) { $l0Output }

    $l1Ok = $false
    if ($buildOk) {
        $deadline = (Get-Date).AddMinutes(4)
        while ((& $adb -e shell getprop sys.boot_completed 2>$null) -ne '1') {
            if ((Get-Date) -gt $deadline) { throw 'El emulador no terminó de arrancar' }
            Start-Sleep 1
        }
        $apk = "$repo\app\build\outputs\apk"
        & $adb -e install -r "$apk\debug\app-debug.apk" | Out-Null
        & $adb -e install -r "$apk\androidTest\debug\app-debug-androidTest.apk" | Out-Null
        $l1Output = & $adb -e shell am instrument -w com.livekeys.app.test/androidx.test.runner.AndroidJUnitRunner
        # `am instrument` devuelve 0 aunque fallen pruebas.
        $l1Ok = [bool]($l1Output -match '^OK \(\d+ tests\)')
        $l1Output | Where-Object { $_ }
    }
    "L0: $(if ($l0Ok) { 'OK' } else { 'FALLA' })  $($l0Output -match 'tests passed')"
    "Compilación: $(if ($buildOk) { 'OK' } else { 'FALLA' })"
    "L1: $(if ($l1Ok) { 'OK' } else { 'FALLA' })"
    if (-not ($l0Ok -and $buildOk -and $l1Ok)) { exit 1 }
} finally {
    if ($started) { & $adb -e emu kill | Out-Null }
}

# Toca una melodía corta por el teclado MIDI virtual (solo builds de prueba).
. "$PSScriptRoot\env.ps1"
$notes = 60, 64, 67, 72, 67, 64, 65, 69, 72, 77, 72, 69, 67, 71, 74, 79, 74, 71, 72
$send = { param($hex) "am broadcast -n com.livekeys.app/.MidiCommand --es hex '$hex' >/dev/null" }
$script = foreach ($n in $notes) {
    $key = '{0:X2}' -f $n
    & $send "90 $key 64"; 'sleep 0.3'; & $send "80 $key 00"
}
# Acorde final sostenido.
$script += & $send '90 3C 64 90 40 64 90 43 64'; $script += 'sleep 2'; $script += & $send '80 3C 00 80 40 00 80 43 00'
& $adb -e shell ($script -join '; ')

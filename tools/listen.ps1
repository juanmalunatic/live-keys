# Toca en Live Keys casos que hay que oír, dice qué debería sonar y muestra lo que midió el sinte.
# Sin -Phone usa el emulador. Solo builds de prueba; no cambia canciones ni el volumen del teléfono.
#   tools/listen.ps1 -Phone -Case acorde
param([ValidateSet('acorde', 'acorde-solo', 'pedal', 'expresion', 'volumen')][string]$Case = 'acorde',
      [switch]$Phone,
      # Tono de la canción actual (1 a 4) o sonido del banco (banco:programa; se listan con -List).
      [string]$From = '2', [string]$To = '1', [int]$Gain = 0, [switch]$List)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [Text.Encoding]::UTF8
. "$PSScriptRoot\env.ps1"
$target = if ($Phone) { '-d' } else { '-e' }
if ($List) { & $adb $target shell 'am broadcast -n com.livekeys.app/.MidiCommand --ez sonidos true' | Select-Object -Last 1; exit }
$From, $To = $From, $To | ForEach-Object { if ($_ -match ':') { "sonido $_" } else { "tono $_" } }
$on = '90 30 64 90 37 64 90 40 64'     # Do2, Sol2 y Mi3: acorde grave.
$off = '80 30 00 80 37 00 80 40 00'
$melody = (0x48, 0x4C, 0x4F, 0x54 | ForEach-Object { '90 {0:X2} 64; espera 350; 80 {0:X2} 00; espera 50' -f $_ }) -join '; '
$cases = @{
    'acorde' = "Acorde grave sostenido; a los 2 s cambia el tono y 1,5 s después entra una melodía aguda más suave.`nDebe oírse: el acorde NO salta ni cambia de sonido; se corta al final, antes de la última nota.",
        "$From 100; $on; espera 2000; $To 60; espera 1500; $melody; $off; espera 1000; 90 48 64; espera 700; 80 48 00; espera 800"
    # Referencia para comparar los picos: lo mismo sin cambiar de tono.
    'acorde-solo' = "El mismo acorde sin cambio de tono, para comparar.", "$From 100; $on; espera 2000; espera 1500; $off; espera 1000"
    'pedal' = "Acorde con pedal; se sueltan las teclas, cambia el tono y entra la melodía. Al final se levanta el pedal.`nDebe oírse: el acorde sigue bajo la melodía y todo termina al levantar el pedal.",
        "$From 100; B0 40 7F; $on; espera 1000; $off; espera 1000; $To 60; espera 1500; $melody; espera 1000; B0 40 00; espera 1500"
    'expresion' = "Melodía; el pedal de expresión baja a cero y se repite; PÁNICO; se repite otra vez.`nDebe oírse: melodía, silencio de unos 2 s, melodía igual que la primera.",
        "$From 100; $melody; espera 500; B0 0B 00; $melody; espera 500; panico; $melody; espera 500"
    'volumen' = "Como 'expresion', pero con la perilla de volumen del teclado.",
        "$From 100; $melody; espera 500; B0 07 00; $melody; espera 500; panico; $melody; espera 500"
}
$text, $script = $cases[$Case]
if ($Gain) { $script = "ganancia $Gain; $script" }
$text
$id = Get-Random
$answer = & $adb $target shell "am broadcast -n com.livekeys.app/.MidiCommand --es id $id --es guion '$script'" | Select-Object -Last 1
if ($answer -notmatch 'data="tocando"') { Write-Output "NO SONÓ: $answer"; exit 1 }
$deadline = (Get-Date).AddSeconds(40)
do {
    Start-Sleep -Milliseconds 500
    $log = @(& $adb $target logcat -d -v raw -s LiveKeysGuion:I)
    $start = [array]::IndexOf($log, "INICIO $id")
    if ($start -ge 0) { $log = $log[$start..($log.Count - 1)] }
} until (($start -ge 0 -and $log -match "^(FIN|ERROR) $id") -or (Get-Date) -gt $deadline)
$log
if ($log -notcontains "FIN $id") { exit 1 }

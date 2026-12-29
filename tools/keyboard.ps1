# Teclado MIDI que se toca con el teclado del PC (o el mouse). Se elige el destino en la ventana:
# el emulador o cualquier salida MIDI de Windows, como el teléfono en modo USB "MIDI".
param([string]$Target = 'Emulador')
. "$PSScriptRoot\env.ps1"
$command = @"
Add-Type -TypeDefinition ([IO.File]::ReadAllText('$PSScriptRoot\keyboard.cs')) -ReferencedAssemblies System.Windows.Forms, System.Drawing
[KeyboardForm]::Run('$adb', '$Target')
"@
$encoded = [Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($command))
$start = [Diagnostics.ProcessStartInfo]::new("powershell.exe", "-NoProfile -STA -EncodedCommand $encoded")
# Sin consola; con -WindowStyle Hidden tambien se ocultaria la ventana del teclado.
$start.UseShellExecute = $false
$start.CreateNoWindow = $true
[void][Diagnostics.Process]::Start($start)

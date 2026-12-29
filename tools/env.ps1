# Variables de entorno para esta sesión. Uso: . tools/env.ps1
param([string]$Root = 'C:\Sw\live-keys-dev')
$env:JAVA_HOME = (Get-ChildItem "$Root\jdk" -Directory | Select-Object -First 1).FullName
$env:ANDROID_HOME = "$Root\sdk"
$env:ANDROID_USER_HOME = "$Root\android-home"
$env:ANDROID_AVD_HOME = "$Root\avd"
$env:GRADLE_USER_HOME = "$Root\gradle-home"
$gradle = (Get-ChildItem "$Root\gradle" -Directory | Select-Object -First 1).FullName + '\bin\gradle.bat'
$adb = "$Root\sdk\platform-tools\adb.exe"
$emulator = "$Root\sdk\emulator\emulator.exe"

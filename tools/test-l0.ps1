# Compila el núcleo para Windows y ejecuta las pruebas L0 en paralelo.
param([string]$Root = 'C:\Sw\live-keys-dev')
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot
$build = Join-Path $repo 'core\build\windows'
$cmakeBin = Join-Path $Root 'sdk\cmake\4.1.2\bin'
$llvm = (Get-ChildItem "$Root\llvm-mingw" -Directory | Select-Object -First 1).FullName
$fluid = (Get-ChildItem "$Root\fluidsynth-windows" -Directory | Select-Object -First 1).FullName

& "$cmakeBin\cmake.exe" -S "$repo\core" -B $build -G Ninja "-DCMAKE_MAKE_PROGRAM=$cmakeBin\ninja.exe" `
    "-DCMAKE_CXX_COMPILER=$llvm\bin\clang++.exe" -DCMAKE_BUILD_TYPE=RelWithDebInfo "-DFLUIDSYNTH_ROOT=$fluid"
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& "$cmakeBin\cmake.exe" --build $build
if ($LASTEXITCODE) { exit $LASTEXITCODE }
& "$cmakeBin\ctest.exe" --test-dir $build --output-on-failure -j 4
exit $LASTEXITCODE

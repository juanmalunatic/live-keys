# Arquitectura comprobable y pruebas desatendidas

Fecha: 2026-12-27. Estado: diseño; nada de esto está implementado ni probado. Complementa la [arquitectura v0.1](architecture-v0.1.md) y la modifica donde se indica en [decisiones](decisions-and-status.md).

## Objetivo

Que la mayor parte del desarrollo y las pruebas corra sin intervención en Windows, y que el teléfono real se use solo para lo que únicamente él puede demostrar.

## Estructura

```text
app/      Kotlin: UI, permisos, servicio en primer plano, descubrimiento MIDI
platform/ C++ Android: entrada AMidi, stream Oboe propio, JNI
core/     C++17 sin dependencias de Android: router, escenas, motor
          (FluidSynth), medidores, estado por tramo, registro de eventos
```

`core` recibe eventos MIDI y entrega bloques de audio. No sabe si detrás hay un teléfono, un emulador o una prueba en Windows. Esa frontera es la que permite probar casi todo sin hardware.

## Cambio: stream Oboe propio

La v0.1 usaba el driver Oboe integrado de FluidSynth. Al revisar su código (`src/drivers/fluid_oboe.cpp`, rama master, 2026-12-27):

- El stream queda en una estructura interna; la API pública de audio (`audio.h`) no ofrece funciones para consultar XRuns, ruta, ráfaga ni tasa negociada.
- El callback escribe directo a la salida, sin punto para medir la señal L/R.
- Ante un error intenta reconectar una vez; si falla, solo lo registra en el log y queda en silencio.

Eso es incompatible con comprobar cada tramo. Por tanto, `platform` abre su propio stream y su callback llama a `fluid_synth_write_float`, mide el bloque y publica contadores atómicos. Siguen vigentes las reglas del callback: sin I/O, logging, JNI, asignaciones ni locks propios.

## Comportamiento ante fallas

- **Estado por tramo:** MIDI, síntesis, stream y ruta, cada uno con evidencia propia y momento de la última actividad. Valores: OK observado, sin señal, desconocido, error.
- **Supervisor fuera del callback:** detecta que los frames dejaron de avanzar, que el stream se cerró o que la ruta cambió, y reabre con reintentos.
- **Pérdida de USB visible:** si el audio pasa de la interfaz al altavoz, se muestra como falla aunque el stream siga activo.
- **Desconexión MIDI:** apaga las notas activas y reconecta al volver el dispositivo.
- **Acciones manuales:** tono de prueba, silenciar todo y reiniciar audio, sin reiniciar el teléfono.
- **Caja negra:** registro circular de eventos con hora, exportable después de un concierto.

La app no puede comprobar la salida analógica de la interfaz ni los cables. Ese tramo necesita un indicador físico; ver [diagnóstico](stage-diagnostics.md).

## Niveles de prueba

| Nivel | Dónde | Qué demuestra | Atención humana |
|---|---|---|---|
| L0 | Windows, `core` compilado nativo | Router, escenas, sustain, notas colgadas, medidores y render a WAV | Ninguna |
| L1 | Emulador Android x86_64 sin ventana | APK, JNI, carga de SF2, AMidi con dispositivo MIDI virtual, ciclo de vida, recuperación ante fallas inyectadas | Ninguna |
| L2 | Galaxy A35 con el equipo real | Latencia, XRuns, USB, alimentación, ruta a la Scarlett, ensayo sostenido | Conectar y tocar |

**Lo que el emulador no demuestra:** latencia o XRuns reales, USB, alimentación del hub ni la gestión de energía de Samsung. Un L1 en verde nunca cierra un requisito de L2.

### Mecanismos

- Un dispositivo MIDI virtual (`MidiDeviceService`) en el APK de pruebas inyecta secuencias por la misma ruta AMidi. Hay que confirmar que funciona en la imagen elegida del emulador.
- Una fuente de fallas, solo en builds de prueba, simula cierre de stream, cambio de ruta y desconexión MIDI.
- Un SF2 pequeño generado por script propio, para no depender de bancos privados.
- Un solo comando ejecuta L0 y L1, y deja un reporte legible con código de salida.
- Se compila para `x86_64` (emulador) y `arm64-v8a` (teléfono) desde el mismo código.
- En L2 el puerto USB lo ocupa el equipo de audio: ADB va por Wi-Fi.

## Entorno observado en el PC de desarrollo (2026-12-27)

- i7-11800H, 15.7 GB de RAM, 27.4 GB libres en C:, hipervisor de Windows activo.
- ADB en `C:\Sw\android-platform-tools`. Java instalado: Zulu 8 JRE.
- No se encontraron Android SDK, NDK, emulador ni CMake en las rutas habituales. Faltan junto con un JDK actual.
- El driver AEHD del emulador se retira el 2026-12-31; usar WHPX.

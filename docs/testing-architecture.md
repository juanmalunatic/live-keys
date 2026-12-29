# Arquitectura comprobable y pruebas desatendidas

Fecha: 2026-12-27. Estado: L0 y L1 implementados y en verde; L2 (teléfono real) pendiente; pasos en [Sesión del A35](roadmap.md#sesión-del-a35). Complementa la [arquitectura v0.1](architecture-v0.1.md) y la modifica donde se indica en [decisiones](decisions-and-status.md).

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
- **Supervisor fuera del callback:** detecta que los frames dejaron de avanzar, que el stream se cerró o que la ruta cambió, y lo muestra. Hoy se reinicia tocando el indicador; si además debe reabrirse solo está **por decidir**.
- **Pérdida de USB visible:** si el audio pasa de la interfaz al altavoz, se muestra como falla aunque el stream siga activo.
- **Desconexión MIDI:** apaga las notas activas y reconecta al volver el dispositivo.
- **Acciones manuales:** tono de prueba, pánico (silencio inmediato, sin recargar nada) y reiniciar motor y audio (recarga el SF2), sin reiniciar el teléfono.
- **El motor nunca se recrea solo** (decisión del 2026-12-29). Si hay voces ocupadas sin nada sonando, la app avisa y el músico decide cuándo reiniciar. Pánico no recupera voces perdidas; reiniciar motor sí debería, por probar.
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
- Herramientas portables en `C:\Sw\live-keys-dev`, sin cambios en PATH. Versiones en `tools/setup-windows.ps1` y `tools/android-packages.txt`.
- `emulator -accel-check` informa WHPX utilizable.
- El driver AEHD del emulador se retira el 2026-12-31; usar WHPX.

## Cómo ejecutar

```powershell
pwsh tools/setup-windows.ps1   # una vez; acepta las licencias del SDK de Android
pwsh tools/run.ps1             # abre el emulador, compila, instala y abre la app (-Phone: teléfono)
pwsh tools/test.ps1            # L0 y L1 sin intervención
pwsh tools/test-l0.ps1         # solo L0
```

## Registro

### 2026-12-27 · L0 · rama `m0a-core`

- Windows 10, FluidSynth 2.6.4, Clang 23.1.8, SF2 senoidal generado: 12 de 12 pruebas. Suite en menos de 1 s.
- `core` compila además para `arm64-v8a` y `x86_64` con NDK 29.0.14206865. No se ha ejecutado en Android.
- **Hallazgo: pérdida permanente de voces en FluidSynth.** La cola interna de voces terminadas tiene el tamaño de la polifonía inicial. Con avalanchas de notas se llena y esas voces no vuelven; ni *All Sounds Off* ni `fluid_synth_system_reset` las recuperan. Con polifonía 128 y audio a tiempo real se observó desde 3.000 mensajes/s sostenidos; no a 1.000, ni con acordes de 40 voces cada 100 ms con pedal y polifonía saturada.
  Mitigación: crear el sintetizador con 8 veces la polifonía y bajar luego el límite. La prueba `threads` fallaba antes y pasó 11 de 11 veces después. Es una mitigación, no una garantía ante cualquier carga.

### 2026-12-29 · L0 y L1 · rama `m0a-core`

- Emulador Android 16 (API 36) x86_64, Oboe 1.11.2, Gradle 9.9.4, AGP 9.5.3. L0 14 de 14, L1 7 de 7. `tools/test.ps1` tardó 18 s con el emulador ya abierto; el arranque sin ventana del script no se ha probado.
- La ruta MIDI virtual → AMidi → motor → Oboe funciona. Interfaz comprobada con capturas: tonos, volumen, Probar, Editar y reinicio de salida.
- Al matar `audioserver`, Android recreó el servidor y la salida siguió avanzando sin intervención de la app. Un teléfono con otra ruta de audio puede comportarse distinto.
- Al detener la salida, la app lo mostró, y tocar el indicador la recuperó.
- Sin probar: banco real grande, importar SF2 desde el selector, teléfono, USB, latencia y calidad de sonido.

## Tocar sin un teclado MIDI

`pwsh tools/keyboard.ps1` abre un teclado que se toca con el teclado del PC o el mouse y se elige a dónde envía:

- **Emulador:** usa el teclado virtual de la app. Cada nota pasa por `adb`, así que no sirve para medir latencia.
- **Teléfono:** conectado al PC por USB y en modo USB "MIDI", debería aparecer como salida MIDI de Windows. Pendiente de probar en el A35.

En modo "MIDI" el PC es el anfitrión USB y el teléfono el dispositivo, al revés que en vivo. Prueba el MIDI por USB y la app en el teléfono real, pero no el hub, su alimentación, la Scarlett ni la detección de un teclado conectado al teléfono. Para eso hace falta un teclado real o un microcontrolador que se presente como dispositivo USB MIDI.

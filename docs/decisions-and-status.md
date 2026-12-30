# Decisiones, antecedentes y estado

Fecha de consolidación: 2026-12-27. Se diferencian decisiones históricas de validaciones reales. La [arquitectura v0.1](architecture-v0.1.md) conserva el documento del 18/11 sin reescribirlo.

## Cronología

| Fecha | Evidencia / decisión | Estado |
|---|---|---|
| 2026-10-07 a 08 | Exploración de aplicaciones SF2 y rig portátil MIDI. Necesidad: presets/escenas, capas, splits, controles en vivo, baja latencia, portabilidad Windows/Android. | Antecedente; no implementación propia. |
| 2026-11-10 | Investigación de StageKeysLive y alternativas; registrado en Lunar Audio Toolkit. | Candidato propuesto, no compilado ni probado. |
| 2026-11-18 | Especificación de una aplicación propia: Views/Kotlin, NDK/C++17, AMidi, FluidSynth, Oboe/AAudio y JSON local. | Arquitectura elegida como hipótesis de trabajo, por validar con APK y hardware real. |
| 2026-11-27 | KehoeKeys v1: banco de 14 presets, audición y auditoría binaria en PC; configuración de escenas en SF2-4You. | Banco privado cerrado; configuración de 14 pads reportada por Codex. No equivale a pruebas físicas ni a Live Keys. |
| 2026-12-03/04 | Falla de salida de audio en directo aun con cableado que había funcionado en ensayo; diagnóstico por tramo se volvió requisito fundamental. | Causa raíz no aislada; protocolo de diagnóstico pendiente de implementación y validación. |
| 2026-12-27 | Documentación de Live Keys centralizada en este repositorio. | No hay APK ni código propio verificado. |
| 2026-12-29 | App propia con núcleo, audio, MIDI y pantalla de directo, probada en Windows y emulador. | Falta validar en teléfono y equipo real. Sigue el [backlog](roadmap.md). |

**Decisión del responsable (2026-12-29): si se cae la interfaz, se cae el instrumento.** El enfoque es reconectarla y volver a tocar cuanto antes, nunca salir por otro lado. La salida y el teclado se reabren solos al volver, con reintentos cada 0,5 s. Cierra la duda sobre reabrir el audio automáticamente. El motor sigue sin recrearse: conserva banco, tono y volumen.

**Decisión del responsable (2026-12-29): al cambiar de tono, lo que suena sigue igual hasta soltarlo.** Conserva su sonido y su volumen; con el pedal pisado, dura hasta levantarlo. Expresión, modulación y pitch siguen actuando sobre lo viejo y lo nuevo. Para eso cada tono usa un canal interno distinto. Límite: con el pedal pisado durante unos 14 cambios seguidos se reutiliza un canal, y lo más viejo puede cambiar de volumen.

**Decisión del responsable (2026-12-29): un tono a la vez.** Teclado dividido y capas pasan a la lista de deseos.

**Hardware (2026-12-29):** el Galaxy A35 no tiene jack de 3,5 mm según las fichas publicadas; el jack solo aplica a otros teléfonos o a un adaptador USB-C, que Android muestra como salida USB.

## Decisiones del 2026-12-27 (prevalecen sobre lo anterior)

| Decisión | Sustituye a | Motivo |
|---|---|---|
| La confiabilidad con cada tramo comprobable es el requisito crucial; escenas rápidas y exportación van después. | Diagnóstico como parte de "operación en directo". | Falla del 03/12 imposible de diagnosticar en vivo. Ver [why.md](why.md). |
| Aplicación escrita desde cero, con FluidSynth y Oboe como bibliotecas. | Android MIDI Synth como primer experimento y StageKeysLive como alternativa. | Decisión del responsable: no depender de apps de terceros. Además, el repo de StageKeysLive devolvió 404 el 27/12. |
| Stream Oboe propio en lugar del driver integrado de FluidSynth. | Arquitectura v0.1, §2 y §3. | El driver no expone la telemetría requerida. Ver [testing-architecture.md](testing-architecture.md). |
| Compilar también para `x86_64`; la mayoría de las pruebas corre desatendida en Windows y emulador. | "Android ARM64" como única plataforma inicial. | Reducir el tiempo de iteración manual. |
| Galaxy A35 (SM-A356E, Android 16) como teléfono de pruebas; Moto G32 se valida después. | "Dispositivos por confirmar". | Es el disponible para el responsable. |

Hardware reportado: adaptador OTG, hub TP-Link UH400 **sin alimentación propia** y Focusrite Scarlett 2i2 de segunda generación alimentada por USB. La alimentación es un riesgo por probar, no la causa establecida de la falla del 03/12. La lectura de 38–39 ms citada abajo provino de OctanaSynth.

## Referencias de producto y técnicas

Se conservan como antecedentes; su uso como base de código quedó descartado el 2026-12-27.

- **[Android MIDI Synth](https://github.com/robsonsmartins/android-midi-synth)**: ejemplo de partida seleccionado en noviembre para validar un núcleo nativo de síntesis. Revisar el estado actual de su código, build y licencia al empezar; no dar por hecho que todas las dependencias coinciden con el stack deseado.
- **[StageKeysLive](https://github.com/tutelopez/StageKeysLive)**: candidato de referencia para directo. Investigación del 10/11: Kotlin/Compose Multiplatform, C++/Oboe/FluidSynth, proyectos de concierto, snapshots de capas/canales, splits, volumen/pan y efectos. Se documentó licencia MIT; verificar el HEAD y su licencia antes de reutilizar código. En esa fecha no había APK publicada; nunca se verificó la compilación local. Instrucción histórica: JDK 21/25, SDK/NDK, `gradlew.bat assembleDebug`, salida `composeApp/build/outputs/apk/debug/composeApp-debug.apk`. No asumir vigencia de comandos sin verificar.
- **[GrooveForge](https://github.com/yakari/grooveforge)**: referencia de racks, patches y configuraciones guardables; no dependencia obligatoria.
- **SF2-4You**: referencia de acceso inmediato a 16 pads y comparación de latencia/estabilidad; no replicar su UI visual exacta. En noviembre se configuraron 14 escenas de un banco propio mediante ADB en v0.1.11. No se confirmó método nativo de backup/exportación de escenas; persistencia tras reinicio, MIDI físico y prueba musical pendientes en ese checkpoint.
- **MIDILIVE**: comparación funcional y de rendimiento; sonidos, presets, escenas, splits, capas y mapeo MIDI.
- **OctanaSynth**: antecedente de workspaces y mapeo MIDI; el teclado virtual para explorar sonidos no quedó confirmado.
- **FluidSynth/Oboe/Android MIDI**: documentación técnica enlazada en la arquitectura original.

No se ha elegido definitivamente una base de código: el primer experimento usa Android MIDI Synth como candidato ligero. StageKeysLive queda disponible como referencia o alternativa si la evidencia justifica cambiar. No hacer una evaluación exhaustiva adicional antes de intentar compilar.

## Hardware y baseline

Antecedente del rig portátil: Moto G32, Casio Privia PX-120 (MIDI DIN, requiere interfaz) y Casio CTK-3500 (USB MIDI). Se consideró ESI MIDIMATE eX; no asumir que la conexión haya sido validada. En la exploración se reportó una lectura de aproximadamente 38–39 ms, AAudio, 16-bit y 48 kHz en el Moto G32; no es una medición independiente extremo a extremo ni una baseline de Live Keys. Priorizar conexiones cableadas y confirmar el hardware real al probar.

## Separación del banco de sonidos

El proyecto hermano [Lunar Audio Toolkit](https://github.com/juanmalunatic/lunar-audio-toolkit) es la fuente de verdad de las herramientas y del flujo de SoundFont. Referencias: `catalog/capabilities.md`, `workflows/soundfont-authoring.md`, `workflows/sf24you-scenes.md`, `config/soundfonts/KehoeKeys_v1.json` y `docs/validation.md` (pueden requerir acceso al repo hermano).

KehoeKeys v1 se cerró como release privado de 14 presets, normalizado y auditado en PC. Se usa como posible banco de prueba local; no se sube su binario, manifest con rutas privadas, muestras ni otros recursos asociados a este repo público. Su redistribución no está autorizada por defecto. Live Keys debe funcionar con otros SF2 aportados por el músico, sin dependencia de KehoeKeys.

## Decisiones abiertas

- Confirmar dispositivos Android y versión mínima; ruta de salida y generación/modelo exacto de interfaz USB.
- Verificar licencias y esquema de dependencias nativas; definir licencia del código propio antes de distribución.
- Fijar criterios numéricos de latencia a partir de benchmarks medidos en hardware real, sin prometer cifras arbitrarias.
- Diseño visual propio, botones configurables, teclado virtual; después de la baseline.

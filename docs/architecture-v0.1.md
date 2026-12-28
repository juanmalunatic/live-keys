# SoundFont Live para Android — especificación técnica v0.1

**Fecha:** 18 de noviembre de 2026  
**Estado:** arquitectura elegida; implementación pendiente.  
**Propósito:** documento de referencia para construir con Codex una app Android dedicada a interpretar SoundFonts en vivo con muy baja latencia, sonido fiel y estabilidad. El diseño visual detallado se definirá por separado.

## 1. Objetivo y prioridades

Reproductor de SoundFonts SF2 para un teclado controlador MIDI conectado a un teléfono Android, apto para ensayos y conciertos. Un músico diseña bancos y sonidos en PC (por ejemplo, con Polyphone) y comparte un archivo `Banda.sf2` con otro músico; la app permite seleccionar inmediatamente los presets y combinaciones configurados.

**Orden estricto de prioridades:**

1. **Estabilidad**: no perder notas, no producir clics/cortes, no dejar notas colgadas ni detener el audio durante una actuación.
2. **Menor latencia *estable***: reducir el retardo tecla → audio sin sacrificar el punto 1.
3. **Fidelidad/calidad**: reproducir correctamente muestras, capas de velocidad, efectos compatibles y colas de sonido; controlar el uso de CPU.
4. **Consumo contenido**: CPU, memoria y batería; sin procesos o capas innecesarios.
5. **UI utilizable**: controles grandes, acceso rápido, teclado virtual para pruebas.

**No optimizar por**: tamaño mínimo del APK en sí mismo, número de frameworks como objetivo abstracto o latencia teórica de un buffer sin medir el audio real.

## 2. Stack elegido

| Capa | Decisión | Razón |
|---|---|---|
| UI | **Android Views nativas + Kotlin mínimo** | Botones, faders, selector de archivo y teclado virtual sin un framework de UI adicional. Mantenerla alejada del procesamiento de audio. |
| Integración nativa | **Android NDK, C++17, JNI mínimo** | Núcleo MIDI/audio con control de hilos y de memoria. |
| Entrada MIDI | **Android MIDI API + AMidi (NDK)** | Kotlin descubre/abre dispositivos; C++ lee eventos desde el puerto nativo en un hilo dedicado. |
| Motor | **FluidSynth 2.x** | Reproducción SF2 consolidada, API de canales, programas, CC, interpolación y polifonía. No escribir un sintetizador nuevo. |
| Audio | **Driver Oboe de FluidSynth → AAudio cuando esté disponible** | Ruta nativa de baja latencia y compatibilidad administrada por Oboe. |
| Formato de sonidos | **SF2** | Banco portable creado en Polyphone, cargado antes de tocar. |
| Configuración | **JSON local**, separado del SF2 | Escenas, asignación de canales, splits, mezclas y preferencias; exportable en una fase posterior. |
| Plataforma inicial | **Android ARM64** | Evitar esfuerzo prematuro en múltiples arquitecturas; confirmar versión mínima de Android según los teléfonos reales. |

**Descartado de inicio:** Flutter/React Native, motor DSP propio, NativeActivity para dibujar toda la UI en C++, hosting de VST3 en Android y desarrollo de una DAW. No porque todos sean inherentemente lentos, sino porque complicarían este producto sin una ganancia demostrada.

### Diagrama de ejecución

```text
Teclado MIDI USB
      │
Android MidiManager (descubrimiento y apertura de dispositivo)
      │
AMidi / C++ (recepción de eventos MIDI en hilo dedicado)
      │
Router de notas y escenas (C++, asignación de canales/rangos)
      │
FluidSynth (un sintetizador, un banco SF2 precargado, varios canales MIDI)
      │
Driver de audio Oboe integrado en FluidSynth
      │
AAudio / ruta Android disponible → DAC / interfaz USB → amplificación

Interfaz Android Views (Kotlin)
      └── JNI: comandos de selección, configuración y diagnóstico;
                 nunca dibujar ni realizar trabajo de UI en el hilo de audio.
```

## 3. Decisiones de tiempo real

- **Precarga**: cargar `Banda.sf2` antes de tocar. Mantener `synth.dynamic-sample-loading = 0` (desactivado). Cambiar programas, bancos y canales **no** equivale a recargar las muestras.
- **Cambios de instrumento**: MIDI Program Change / selección de banco y programa sobre canales preparados; splits y layers mediante routing MIDI. No cargar ni descargar SF2 desde disco durante un concierto.
- **Callback de audio**: no bloquear, no leer disco, no hacer asignaciones arbitrarias de memoria, no usar locks propios, no hacer logging ni llamar a JNI/Java/Kotlin. El driver Oboe de FluidSynth ya renderiza audio dentro de su callback.
- **MIDI**: AMidi se sondea en un hilo dedicado; no presupone una entrega por callback del sistema. Con el driver integrado, probar inicialmente las llamadas MIDI estándar de la API de FluidSynth desde el hilo MIDI, respetando sus garantías de concurrencia. Si aparece jitter o contención, medir antes de rediseñar para introducir una cola de eventos y un callback propio.
- **Cambios de escena**: manejar correctamente `Note On`, `Note Off`, CC64/sustain, cambios de rango y cambios de canal. Evitar que al cambiar de preset queden notas colgadas; definir y probar la política de colas (dejar sonar o cortar) antes de usar en vivo.
- **Audio focus, segundo plano y desconexión USB**: gestionar explícitamente cambios de dispositivo y reinicio de streams. No asumir que la solicitud de modo exclusivo es aceptada por Android.

## 4. Perfil inicial de audio (hipótesis, no valores definitivos)

| Parámetro | Punto de partida | Cómo decidir el valor final |
|---|---|---|
| Oboe performance mode | `LowLatency` | Verificar modo realmente obtenido en el dispositivo. |
| Sharing mode | Solicitar `Exclusive`, aceptar `Shared` | La ruta disponible depende del teléfono y del dispositivo de salida. |
| Sample rate | Preferir tasa nativa (frecuentemente 48 kHz) | Consultar lo negociado con el stream; evitar resampling innecesario. |
| Buffer | Probar ~2 bursts como arranque, y ajustar | Escoger el mínimo **sin XRuns** en carga sostenida. |
| Formato | Float si la ruta lo admite | Verificar formato real; no confundir precisión interna con bit depth de las muestras SF2. |
| FluidSynth interpolation | Comenzar con interpolación de cuarto orden | Comparar otras opciones disponibles en la versión fijada, en escucha y CPU. |
| Polifonía | Valor de prueba inicial 128–256 voces | Una nota SF2 puede consumir varias voces. Probar acordes con pedal y capas. |
| CPU cores de FluidSynth | 1 de inicio | Aumentar solo con benchmarks que justifiquen paralelismo. |
| Reverb / chorus | Desactivados en benchmarks iniciales | Activar después según necesidad artística y presupuesto de CPU. |

**Importante:** las opciones por defecto del driver Oboe de FluidSynth no necesariamente solicitan baja latencia. Configurar explícitamente `audio.oboe.performance-mode = LowLatency`; la configuración exacta depende de la versión de FluidSynth incluida en el binario.

## 5. Funcionalidad mínima para la primera versión

### Prototipo de rendimiento — primero

- Abrir un SF2 elegido por el usuario mediante selector de archivos Android y cargarlo fuera del hilo de audio.
- Detectar teclado MIDI USB y reproducir notas, velocidades, Note Off y pedal sustain.
- Seleccionar un programa SF2 y ajustar volumen maestro.
- Mostrar diagnóstico básico: dispositivo de entrada/salida, sample rate negociado, modo de audio, frames/burst, buffer y contadores de cortes/XRuns cuando estén disponibles.
- Funcionar durante una prueba continua de interpretación sin interrupciones. **Nada más hasta validar esto en teléfonos reales.**

### UI mínima de ejecución — después de validar el motor

- Botones grandes, personalizables, de cambio de sonido o escena.
- Mixer simple: nivel de cada parte MIDI (CC7/CC11) y volumen global.
- Splits/layers: rangos de nota y asignación a canales; preparación de escenas.
- **Teclado virtual táctil** para probar sonidos sin conectar el controlador: dibujar con una `View` y `Canvas`, con multitouch; eventos `Note On/Off` al mismo núcleo. **No es un piano roll/secuenciador.**
- Guardar y recuperar escenas locales.

**Precaución sobre el mixer:** si un preset de Polyphone ya fusiona piano y pad *dentro del mismo preset SF2*, un CC7 por canal no separa sus volúmenes. Para faders independientes, conservar piano/pad como presets o partes distintas y dispararlos en canales MIDI separados.

### Fuera de alcance inicialmente

Editor de sonidos, EQ multibanda por canal, DAW, secuenciador, MIDI recording, cloud sync, biblioteca de miles de SF2, efectos avanzados, animaciones, cambios de sample bank al vuelo y compatibilidad multiplataforma. Exportar/importar ZIP con SF2 + escenas es deseable **después** de validar el prototipo de audio, no un prerrequisito.

## 6. Benchmark obligatorio y criterios de aceptación

Usar **el mismo SF2 (preferentemente NY Steinway v5.2)**, el mismo teclado, la misma conexión USB y la misma salida física que en SF2-4You / MIDILIVE. Comparar con efectos desactivados y volúmenes equiparados.

1. **Latencia de extremo a extremo**: medir tecla MIDI → comienzo de audio analógico mediante captura/loopback apropiado; separar, si es posible, la demora de entrada MIDI, síntesis y salida. Los valores reportados por Oboe **no** sustituyen esta medición.
2. **Jitter**: dispersión entre pulsaciones equivalentes; registrar distribución, no solo promedio.
3. **Glitches/XRuns**: contar cortes bajo acordes densos, capas y pedal sostenido; objetivo **cero** en la prueba sostenida.
4. **Cambio de escenas**: cientos de cambios mientras se tocan y sostienen notas; sin cuelgues, notas colgadas ni silencios inesperados.
5. **Estabilidad real**: ensayo continuo, pantalla encendida, cargador/conector MIDI, notificaciones y cambios de estado Android.
6. **Calidad subjetiva**: A/B con el mismo pasaje MIDI y configuración; distinguir diferencias de timbre del banco de diferencias de motor, interpolación o efectos.

No fijar un número arbitrario de milisegundos como promesa. **Aceptar la arquitectura solo si el prototipo iguala o mejora en la práctica la latencia/estabilidad de las apps existentes en los teléfonos concretos.**

## 7. Ruta de desarrollo con Codex

1. **Clonar y compilar un ejemplo funcional** de Kotlin + C++ + FluidSynth + Oboe en Android Studio. No copiar supuestos de su configuración sin validar. Verificar que se ejecute en el teléfono real.
2. **Congelar una baseline medible**: reproducir un SF2 vía MIDI y guardar valores de latencia, XRuns y carga bajo prueba.
3. **Optimizar únicamente cuellos de botella demostrados** (buffer/driver, MIDI, concurrencia, interpolación, voces). A/B después de cada cambio.
4. **Agregar UI de escenario** y teclado virtual sin modificar la ruta de audio ya validada.
5. **Agregar escenas y portabilidad** manteniendo pruebas de regresión de latencia/estabilidad.

### Reglas para agentes de código

- No introducir librerías de UI, motores, colas o hilos extra sin justificar el problema concreto que resuelven.
- No tocar el callback de audio para implementar funcionalidades de interfaz.
- No cambiar varios parámetros de rendimiento simultáneamente: documentar antes/después y condiciones de prueba.
- Registrar versiones fijadas de NDK, Kotlin, FluidSynth y Oboe; confirmar licencias de todas las dependencias y SF2 redistribuidos.
- Entregar instrucciones reproducibles para compilar un APK e instalarlo localmente.

## 8. Referencias técnicas (fuentes para implementar)

- Ejemplo base: **Android MIDI Synth (MIT)** — https://github.com/robsonsmartins/android-midi-synth
- FluidSynth — https://github.com/FluidSynth/fluidsynth
- Driver Oboe integrado — https://github.com/FluidSynth/fluidsynth/blob/master/src/drivers/fluid_oboe.cpp
- Configuración FluidSynth Audio — https://www.fluidsynth.org/api/settings_audio.html
- Configuración FluidSynth Synth — https://www.fluidsynth.org/api/settings_synth.html
- API MIDI del NDK Android — https://developer.android.com/ndk/guides/audio/midi
- Guía oficial de latencia Android — https://source.android.com/docs/core/audio/latency/app
- Guía de Oboe — https://android.googlesource.com/platform/external/oboe/+/HEAD/docs/FullGuide.md
- Repositorio de GrooveForge, útil como referencia de funcionalidades (no base obligatoria) — https://github.com/yakari/grooveforge

## 9. Decisiones pendientes (solo cuando se necesiten)

- Modelos de los dos teléfonos y versión de Android, MIDI USB real y salida de audio/USB DAC usada en vivo.
- Qué sonidos y qué cantidad de layers simultáneas son indispensables.
- Política exacta de transición de notas y sustain entre escenas.
- Duración/carga de benchmark de ensayo y criterios numéricos basados en datos.
- Diseño final de interfaz: botones, faders, teclado virtual y controles de seguridad.

---

**Principio del proyecto:** *menos funciones, más consistencia musical*. El núcleo debe tocar bien, responder rápido y resistir un ensayo completo antes de añadir nada más.

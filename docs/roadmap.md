# Roadmap de implementación y aceptación

Estado al 2026-12-27. Hitos sin fechas prometidas. Cada fase tiene una condición verificable para pasar a la siguiente.

## M0 — primera APK / prueba de realidad (siguiente)

- [ ] Obtener y revisar el ejemplo **Android MIDI Synth**, licencia, dependencias y build reproducible. Fijar commit, JDK/Gradle, SDK, NDK, ABI y versiones FluidSynth/Oboe que realmente se usen. Si el ejemplo no compila, documentar el error y la corrección mínima; decidir alternativa solo con evidencia.
- [ ] Compilar una APK debug para ARM64; documentar comando y ruta real. Instalar en un teléfono real mediante ADB.
- [ ] Cargar un SF2 local autorizado; reproducir una nota con controlador MIDI cableado o, para separar fallas, con el teclado de prueba.
- [ ] Comprobar Note On/Off, sustain, selección de programa, volumen y audio por salida real. Si falta hardware, registrar la limitación y no dar el hito por cerrado.
- [ ] Capturar diagnóstico de ruta de audio, versión negociada, estado y XRuns cuando se expongan; no inferir medición extremo a extremo desde el buffer.

**Salida:** APK reproducible y prueba audible registrada en teléfono real. No implementar todavía todas las escenas, controles, diseño elaborado ni un nuevo motor DSP.

## M1 — baseline y robustez

- [ ] Medir mismo SF2, controlador, dispositivo, nivel, salida física y efectos equiparados contra SF2-4You/MIDILIVE.
- [ ] Medir MIDI→audio analógico extremo a extremo con captura apropiada, distribución del jitter, XRuns/cortes, CPU/RAM, voces/pedal sostenido. Anotar método, muestra y condiciones; no confundir latencia de buffer con latencia real.
- [ ] Probar estabilidad durante un ensayo sostenido y desconexiones; cero cortes en la prueba de aceptación, sin notas colgadas.
- [ ] Validar controles de diagnóstico interno (MIDI, síntesis, ruta), prueba de audio independiente de MIDI y verificación externa según [stage-diagnostics.md](stage-diagnostics.md).

**Salida:** resultados comparables, límites conocidos y suficiente evidencia de estabilidad/latencia para continuar. Si el prototipo falla, medir cuello de botella y corregir de uno en uno. Comparar antes/después.

## M2 — ejecución en vivo

- [ ] Panel original con botones grandes de acceso directo a escenas, estado visible, volumen global y por parte, teclado virtual multitouch para explorar sonidos.
- [ ] Escenas con bank/program, canales, splits/layers y niveles; mantener SF2 precargado.
- [ ] Probar cambios rápidos mientras hay notas sostenidas y pedal; política de transición explícita, sin notas colgadas ni silencio inesperado.
- [ ] Persistencia JSON local independiente del SF2, reinicio de app y recuperación, recuperación de ruta de audio.
- [ ] Repetir baseline bajo carga de la UI; no aceptar regresión sin decisión explícita.

## M3 — portabilidad y preparación para conciertos

- [ ] Exportar/importar configuración de escenas y referencia al SF2; paquete local opcional si los derechos lo permiten.
- [ ] Probar rig de ensayo y otro teléfono/ruta de audio; documentar checklist de montaje, contingencia y prueba de canales L/R.
- [ ] Ensayo completo con el rig real y diagnóstico por tramo bajo fallos simulados.
- [ ] Revisar licencias y atribución, estrategia de release y distribución solo cuando corresponda.

Fuera de alcance inicial: DAW, grabación MIDI, editor de SF2, hosting plugins, DSP propio, cloud sync, efectos avanzados, compatibilidad multiplataforma y catálogo de muestras.

## Formato mínimo del registro de pruebas

Fecha · commit · APK/build · teléfono/Android · controlador MIDI · SF2 (nombre local o hash si autorizado) · ruta de salida/audio negociada · benchmark/comparador · prueba · resultado medido · fallos/limitaciones · siguiente acción. Guardar evidencia reproducible sin subir material privado ni archivos con datos sensibles.

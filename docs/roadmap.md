# Roadmap de implementación y aceptación

Estado al 2026-12-27. Hitos sin fechas prometidas. Cada fase tiene una condición verificable para pasar a la siguiente. Niveles L0, L1 y L2 definidos en [testing-architecture.md](testing-architecture.md).

## M0 — núcleo propio comprobable (siguiente)

**M0a, Windows (L0)**
- [x] Instalar JDK, SDK, NDK, CMake y emulador con versiones fijas (`tools/setup-windows.ps1`). FluidSynth 2.6.4.
- [x] Fijar la versión de Oboe (1.11.2).
- [ ] Revisar licencias de dependencias.
- [x] `core` mínimo: cargar SF2, Note On/Off, sustain, programa, volumen, medidor L/R.
- [x] SF2 de prueba generado por código propio. Pruebas que rendericen audio y verifiquen señal, silencio y ausencia de notas colgadas.

**M0b, emulador (L1)**
- [x] APK mínima con stream Oboe propio, AMidi, estado por tramo y tono de prueba.
- [x] MIDI virtual e inyección de fallas. Un comando ejecuta L0 y L1 sin intervención.

**M0c, Galaxy A35 (L2)**
- [ ] Instalar por ADB y tocar con un SF2 autorizado y salida real.
- [ ] Probar teclado y Scarlett a la vez por OTG y hub TP-Link UH400, sin alimentación propia. Registrar desconexiones y comportamiento con y sin alimentación externa.

**Salida:** suite desatendida reproducible y prueba audible registrada en el A35. Si falta hardware, registrar la limitación y no cerrar el hito.

## M1 — confiabilidad y baseline

- [ ] Supervisor, recuperación automática, reinicio de audio manual y caja negra exportable.
- [ ] Fallas inyectadas en L1: cierre de stream, cambio de ruta, desconexión MIDI y paso a segundo plano. Repetir desconexiones físicas en L2.
- [ ] Elegir y probar el indicador físico para las salidas de la interfaz, según [stage-diagnostics.md](stage-diagnostics.md).
- [ ] Medir en el A35, con mismo SF2, controlador y salida, contra SF2-4You: latencia extremo a extremo, jitter, XRuns, CPU y RAM. Anotar método y condiciones.
- [ ] Ensayo sostenido con cero cortes y sin notas colgadas.

**Salida:** cada tramo distinguible bajo falla simulada, con objetivo de ~10 s para aislarlo, y resultados comparables. Corregir cuellos de botella de uno en uno.

## M2 — escenas y portabilidad

- [ ] Botones grandes y renombrables, estado por tramo siempre visible, volumen global y por parte. Botón Probar en lugar del teclado virtual, según [ui.md](ui.md).
- [ ] Escenas con banco/programa, canales, splits/layers y niveles; SF2 precargado.
- [ ] Formato JSON versionado, con exportar e importar desde la primera versión de escenas.
- [ ] Política de transición explícita. Miles de cambios con notas sostenidas en L0/L1; repetir en L2.
- [ ] Repetir baseline con la UI activa; no aceptar regresión sin decisión explícita.

## M3 — preparación para conciertos

- [ ] Validar en el Moto G32, el dispositivo más limitado, e importar allí las escenas del A35.
- [ ] Checklist de montaje, contingencia y prueba de canales L/R.
- [ ] Ensayo completo con el rig real y fallos simulados.
- [ ] Revisar licencias, atribución y forma de distribución.

Fuera de alcance inicial: DAW, grabación MIDI, editor de SF2, hosting plugins, DSP propio, cloud sync, efectos avanzados, compatibilidad multiplataforma y catálogo de muestras.

## Formato mínimo del registro de pruebas

Fecha · commit · APK/build · nivel (L0/L1/L2) · teléfono/Android o imagen de emulador · controlador MIDI · SF2 (nombre local o hash si autorizado) · ruta de salida/audio negociada · benchmark/comparador · prueba · resultado medido · fallos/limitaciones · siguiente acción. Guardar evidencia reproducible sin subir material privado ni archivos con datos sensibles.

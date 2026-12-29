# Backlog priorizado

Estado al 2026-12-29. Orden según las metas de [why.md](why.md): primero confiabilidad, luego cambio rápido, luego exportar/importar. Sin fechas prometidas. Niveles L0, L1 y L2 definidos en [testing-architecture.md](testing-architecture.md).

Leyenda: 🖥️ se puede hacer sin teléfono · 📱 necesita el A35 · 🎹 necesita el equipo real.

## Ya funciona (Windows y emulador, sin validar en teléfono)

Núcleo con FluidSynth, salida Oboe propia y MIDI; canciones con 4 tonos; volumen global y por tono; Probar, PÁNICO y estado por tramo; búfer ajustable, carga del sinte y servicio en segundo plano; historial exportable con conexiones y resumen por minuto; salida elegible que nunca cambia sola; canciones con respaldo, exportar e importar; teclado MIDI desde el PC; pruebas L0 y L1 con un comando.

## Ahora

1. **Primera prueba en el A35** 📱. Instalar, cargar un SF2 autorizado, tocar desde el PC por USB "MIDI". Registrar ráfaga, búfer, modo exclusivo, cortes y carga.
   *Listo cuando:* hay prueba audible y números anotados. Hasta entonces no se optimiza más la latencia.
2. **Equipo real** 🎹. Teclado y Scarlett por OTG y hub UH400, con y sin alimentación externa. Desconectar cada cable a propósito. Con MIDILive instalada, comprobar si toma el teclado en exclusiva.
   *Listo cuando:* la app señala el tramo correcto en ~10 s en cada caso.

## Después

3. **Corriente y ruido** 🎹. Probar un hub USB-C con entrada de carga (PD) para alimentar teléfono, teclado y Scarlett a la vez; confirmar que el A35 carga mientras usa USB. Medir el ruido de fondo con y sin cargador, según [stage-diagnostics.md](stage-diagnostics.md).
4. **Decidir la recuperación de la salida** 🎹. Hoy: silencio, aviso rojo y un toque para seguir. ¿Conviene que vuelva sola si la misma Scarlett reaparece? El motor nunca se recrea solo.
5. **Ensayo largo** 🖥️ 📱. Horas tocando sin cortes, notas colgadas ni aumento de memoria. Primero desatendido en L1.
6. **Interrupciones** 📱. Llamadas, notificaciones y otras apps con sonido durante el uso.
7. **Cambio de canción sin abrir una lista** 🖥️. Anterior/siguiente u otra forma cómoda en vivo. Incluye definir qué pasa con más de 4 tonos.
8. **Recorrido por SF2-4You y MIDILIVE** 📱. El responsable navega en su teléfono; un script guarda solo el texto de cada pantalla nueva, sin repetidas, fuera del repo. Se lee un resumen al final. Capturas solo si la app no deja leer el texto. Resultado: tabla de funciones para copiar, mejorar o descartar. Falta preparar el script.
9. **Splits, capas y transposición** 🖥️. Definir alcance con el punto 8.
10. **Comparación con SF2-4You** 🎹. Latencia de extremo a extremo, jitter, cortes, CPU y RAM con el mismo SF2, controlador y salida. Anotar método y condiciones.

## Antes de un concierto

11. **Comprobar la salida física L/R de la Scarlett** 🎹, según [stage-diagnostics.md](stage-diagnostics.md).
12. **Chequeo antes de tocar:** teclado, sonido, salida, cortes y batería; más lista de montaje y plan de contingencia.
13. **Moto G32** 📱, el más limitado: importar allí las canciones del A35 y repetir las medidas.
14. **Licencias** 🖥️: revisar dependencias y atribución antes de pasar la APK al compañero de banda.
15. **Ensayo completo** 🎹 con fallas simuladas.
16. **Refinamiento visual** 🖥️, al final.

Fuera de alcance: DAW, grabación MIDI, editor de SF2, plugins, DSP propio, nube, efectos avanzados, multiplataforma y catálogo de muestras.

## Formato mínimo del registro de pruebas

Fecha · commit · APK/build · nivel (L0/L1/L2) · teléfono/Android o imagen de emulador · controlador MIDI · SF2 (nombre local o hash si autorizado) · ruta de salida/audio negociada · benchmark/comparador · prueba · resultado medido · fallos/limitaciones · siguiente acción. Guardar evidencia reproducible sin subir material privado ni archivos con datos sensibles.

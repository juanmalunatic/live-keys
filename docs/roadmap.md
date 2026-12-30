# Backlog priorizado

Estado al 2026-12-29. Orden según las metas de [why.md](why.md): primero confiabilidad, luego cambio rápido, luego exportar/importar. Sin fechas prometidas. Niveles L0, L1 y L2 definidos en [testing-architecture.md](testing-architecture.md).

Leyenda: 🖥️ se puede hacer sin teléfono · 📱 necesita el A35 · 🎹 necesita el equipo real.

## Retomar aquí

Actualizado el 2026-12-29. Rama `m0a-core`, subida a GitHub. No hacer otro push sin que el responsable lo pida.

**Hecho:** A35 solo, por USB: banco real, USB "MIDI", audio en los núcleos rápidos, búfer de 2 ráfagas y 20 minutos sin cortes. Números en [test-log.md](test-log.md). Recorrido de [SF2-4You](reference-sf2-4you.md) y [MIDILIVE](reference-midilive.md), con su [comparación](app-survey.md). [Synth Module](reference-synth-module.md) se inventarió desde un video, sin instalarla. PÁNICO restablece expresión, modulación, volumen y panorama, y la app avisa si el silencio viene de ahí. Al cambiar de tono, lo que suena sigue igual hasta soltarlo. L0 19/19, L1 25/25 y medido en el A35. El responsable ya oyó y aprobó el acorde sostenido.

**Alcance confirmado por el responsable:** un tono a la vez. Teclado dividido y capas quedan en la lista de deseos, sin prioridad.

**Sigue, en este orden:**

1. **Escucha del responsable** 📱, sin instrumento: el agente toca en el A35 por USB.
   - **Falta:** `pedal` (sigue esta), `expresion` y `volumen`. El `acorde` ya está aprobado.
   - **Comando:** `tools/listen.ps1 -Phone -Case pedal -From 0:3 -To 0:11 -Gain 3` (órgano y sinte del banco real).
   - **Forma:** de a una. Avisar qué va a sonar y qué no debe pasar, dar unos 20 s para leer, tocar y esperar lo que oyó. **Antes de cada una, confirmar que puede escuchar:** el guion no se puede cortar una vez que empieza (con `pedal`, unos 8 s).
   - En `pedal`, las notas del sinte también se sostienen y se acumulan; todo se calla junto al levantar el pedal.
   - Antes, cerrar las apps que escuchen el teclado virtual, como SF2-4You.
   - Después de los últimos cambios al guion no se repitió L1; correr `tools/test.ps1` (suena por el PC).
2. **Equipo real** 🎹: punto 2 de "Ahora". El responsable no tiene piano a mano; preguntar por la Scarlett y el adaptador OTG.
3. **Canción anterior y siguiente** 🖥️: punto 6.

**Pendiente de respuesta:** confirmar el resto de la última columna de [app-survey.md](app-survey.md); qué controles tiene el teclado que se usa en vivo (rueda, perillas, entrada para pedal).

**Forma de trabajo:** español, corto y simple; un paso a la vez; pocos tokens. Lo manual y rápido en el teléfono se le pide al responsable; lo repetitivo lo hace un script.

## Ya funciona (Windows y emulador, sin validar en teléfono)

Núcleo con FluidSynth, salida Oboe propia y MIDI; canciones con 4 tonos; volumen global y por tono; Probar, PÁNICO y estado por tramo; búfer ajustable, carga del sinte y servicio en segundo plano; historial exportable con conexiones y resumen por minuto; salida elegible, que se recupera sola si se desconecta y nunca va a otra; canciones con respaldo, exportar e importar; teclado MIDI desde el PC; pruebas L0 y L1 con un comando.

## Ahora

1. **Primera prueba en el A35** 📱. Instalar, cargar un SF2 autorizado, tocar desde el PC por USB "MIDI". Registrar ráfaga, búfer, modo exclusivo, cortes y carga.
   *Listo cuando:* hay prueba audible y números anotados. Hasta entonces no se optimiza más la latencia.
   Pasos en [Sesión del A35](#sesión-del-a35).
2. **Equipo real** 🎹. Teclado y Scarlett por OTG y hub UH400, con y sin alimentación externa. Desconectar cada cable a propósito. Con MIDILive instalada, comprobar si toma el teclado en exclusiva.
   *Listo cuando:* la app señala el tramo correcto en ~10 s en cada caso, y al reconectar se puede tocar de nuevo sin tocar la pantalla. Anotar cuántos segundos tarda.

## Después

3. **Corriente y ruido** 🎹. Probar un hub USB-C con entrada de carga (PD) para alimentar teléfono, teclado y Scarlett a la vez; confirmar que el A35 carga mientras usa USB. Medir el ruido de fondo con y sin cargador, según [stage-diagnostics.md](stage-diagnostics.md).
4. **Ensayo largo** 🖥️ 📱. Horas tocando sin cortes, notas colgadas ni aumento de memoria. Primero desatendido en L1.
5. **Interrupciones** 📱. Llamadas, notificaciones y otras apps con sonido durante el uso. Incluye desbloquear el teléfono: hubo 15 cortes en ese momento.
6. **Cambio de canción sin abrir una lista** 🖥️. Anterior/siguiente u otra forma cómoda en vivo. Incluye definir qué pasa con más de 4 tonos y anterior/siguiente por CC. Las notas sostenidas ya están resueltas.
7. **Recorrido por SF2-4You y MIDILIVE:** hecho el 2026-12-29. Ver la [comparación](app-survey.md). Quedan pantallas sin abrir, listadas en cada documento.
8. **Lista de deseos, sin prioridad:** teclado dividido, capas y transposición. Hoy ninguna canción los necesita (respuesta del responsable, 2026-12-29).
9. **Comparación con SF2-4You** 🎹. Latencia de extremo a extremo, jitter, cortes, CPU y RAM con el mismo SF2, controlador y salida. Anotar método y condiciones.

**Expresividad y efectos** 🖥️ 📱: lista y orden en [expression.md](expression.md). Espera al núcleo, salvo su primer punto, que es confiabilidad y ya está hecho.

## Antes de un concierto

10. **Comprobar la salida física L/R de la Scarlett** 🎹, según [stage-diagnostics.md](stage-diagnostics.md).
11. **Chequeo antes de tocar:** teclado, sonido, salida, cortes y batería; más lista de montaje y plan de contingencia. Lista de partida en [reference-midilive.md](reference-midilive.md#checklist-de-escenario).
12. **Moto G32** 📱, el más limitado: importar allí las canciones del A35 y repetir las medidas.
13. **Licencias** 🖥️: revisar dependencias y atribución antes de pasar la APK al compañero de banda.
14. **Ensayo completo** 🎹 con fallas simuladas.
15. **Refinamiento visual** 🖥️, al final.

Fuera de alcance: DAW, grabación MIDI, editor de SF2, plugins, DSP propio, nube, efectos avanzados, multiplataforma y catálogo de muestras.

## Sesión del A35

Parte 1 hecha el 2026-12-29: números en [test-log.md](test-log.md); suena bien y USB "MIDI" funciona; se sigue con búfer de 2 ráfagas. Los picos de carga venían de los núcleos lentos; con los rápidos el máximo bajó de 115 % a 58 %.

Punto de partida (2026-12-29), antes de esa prueba: L0 15/15 y L1 22/22 en verde. Nada probado en teléfono, con USB real ni con un SF2 real. La recuperación de la salida solo se probó simulando el aviso de Android en el emulador (0,2 s); con la Scarlett se suma lo que tarden ella y Android.

Parte 1, teléfono solo por cable al PC:

1. `adb devices` debe decir `device`. Si dice `unauthorized`, aceptar el aviso en el teléfono. Si la depuración USB sale bloqueada, desactivar antes el Bloqueador automático de Samsung.
2. Con permiso del responsable, `tools/run.ps1 -Phone`. `tools/test.ps1` y `tools/play-midi.ps1` son para el emulador.
3. Cargar el SF2 desde Config → Elegir banco SF2. La app hace su propia copia; no se toca el original.
4. Poner el USB del teléfono en modo "MIDI" y tocar con `tools/keyboard.ps1`, eligiendo el teléfono en la ventana. ADB sigue activo en ese modo (comprobado en el A35).
5. Anotar de Detalle técnico e Historial: ráfaga, búfer, modo exclusivo, cortes, carga máxima y latencia estimada, con el banco y el tono usados. La latencia estimada la informa Android; no es una medida de extremo a extremo.

Parte 2, equipo real (punto 2 de "Ahora"): el USB queda ocupado, así que ADB va por Wi-Fi. Config → Salida de audio → "Solo interfaz USB". Tocar, desconectar y reconectar cada cable por separado, y leer en el Historial los tiempos de "RECUPERADA".

## Formato mínimo del registro de pruebas

Fecha · commit · APK/build · nivel (L0/L1/L2) · teléfono/Android o imagen de emulador · controlador MIDI · SF2 (nombre local o hash si autorizado) · ruta de salida/audio negociada · benchmark/comparador · prueba · resultado medido · fallos/limitaciones · siguiente acción. Guardar evidencia reproducible sin subir material privado ni archivos con datos sensibles.

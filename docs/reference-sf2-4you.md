# Referencia: SF2-4You

Recorrido del 2026-12-29 en el Galaxy A35 (Android 16), app `com.darwinsalinas.sf24you` **0.1.15**, en horizontal y en español. Es una referencia de funcionalidad, no un diseño a copiar. La otra app está en [reference-midilive.md](reference-midilive.md); la comparación y lo que conviene hacer, en [app-survey.md](app-survey.md).

**Cómo leerlo.** *Visto*: estaba en la pantalla. *Manual*: lo dice la ayuda de la app y no se comprobó. No se tocó ninguna nota ni se movió ningún control, así que nada de esto valida sonido, latencia ni estabilidad.

## En pocas palabras

Mezclador de **8 capas** SF2 y **16 escenas** en pads. Una escena guarda todo el estado. Cambiar de escena cuesta 2 toques, o 1 botón del controlador.

## Mapa de pantallas

```text
Principal (mezclador o lista)
├─ Panic
├─ Vista lista / Vista mixer
├─ Acordes ── Tonalidad · Escala · Octava · 7ª
│   ├─ Palanca (8 variaciones)
│   └─ MIDI (asignar CC)
├─ Teclado (en pantalla)
├─ Biblioteca ── Buscar · Importar · Eliminar
├─ Escenas ── tocar: cargar · mantener: menú del pad
├─ Ajustes ── Salida · MIDI · Ayuda
├─ Icono MIDI ── abre Ajustes → MIDI (manual)
└─ Número o nombre de capa ── Sonido · Envolvente · MIDI · Efectos
```

## Pantalla principal

**Barra superior:** Panic, cambio de vista, Acordes, Teclado, Biblioteca, Escenas, Ajustes e icono MIDI (encendido si hay un dispositivo). **Barra inferior:** CPU y RAM de la app, en vivo.

| | Vista mezclador | Vista lista |
|---|---|---|
| Capas a la vista | Las 8 | 2 y parte de la tercera; se desplaza |
| Volumen de capa | Deslizador vertical, en dB | Horizontal, en % |
| Panorama | Sí | Sí |
| Armar | Sí | Sí |
| Octava − / + | No | Sí |
| Canal MIDI | No | Sí, solo informa |
| Quitar SF2 | No | Papelera: doble toque o mantener |
| Volumen maestro | Sí | Sí |

- **Armar** decide si la capa suena. Desarmada sigue cargada, pero no suena ni gasta CPU.
- **Panic** corta todo lo que suena, incluido lo sostenido con el pedal (manual).
- El **volumen maestro es el volumen multimedia del teléfono**, el mismo de los botones físicos (manual).
- Doble toque sobre el panorama o la octava los devuelve al centro o a 0 (manual).

## Editor de capa

Se abre con 1 toque en el número o el nombre. Cuatro pestañas a la izquierda.

### Sonido

- **Motor:** SoundFont o **Synth2**, un sintetizador propio que no figura en el manual. No se abrió (ver [Sin visitar](#sin-visitar)).
- SoundFont: lista de la biblioteca con el tamaño de cada archivo; importar uno nuevo (manual).
- Quitar de la capa.
- Preset: lista `banco:programa — nombre`.
- Desarmar capa.

### Envolvente

- Ataque, decaimiento, sostenido y release, con la curva dibujada.
- Muestra los valores que trae el SF2. **Solo se aplica el control que se mueve**; los demás siguen como en el banco.
- Interruptor "Aplicar modificaciones" para comparar con el original sin perder los ajustes, y botón Restablecer.

### MIDI

| Control | Opciones |
|---|---|
| Canal | Todos o 1–16 |
| Octava | −3 a +3 |
| Rango | Nota mínima y máxima (C-1 a G9). Así se hacen los splits |
| Armonía | Apagado, 3ª menor, 3ª mayor, 4ª, 5ª, 6ª mayor, octava, tríada menor, tríada mayor, power chord |
| Pedal de sustain (CC64) | Sí / no |
| Rueda de pitch | Sí / no |

El manual menciona también un interruptor para la modulación (CC1); **en esta versión no aparece**. Tampoco se vio nada sobre la expresión (CC11). La transposición es solo por octavas, no por semitonos.

### Efectos

No están en el manual. Son por capa y se ajustan con deslizadores.

| Efecto | Controles |
|---|---|
| Reverb | Cantidad, tamaño del espacio, amortiguación |
| Chorus | Cantidad, profundidad (ms), velocidad (Hz) |
| Filtro pasa-bajos | Corte (hasta 20 kHz), resonancia |

No se vio forma de asignarlos a una perilla o un pedal, ni acceso desde la pantalla de tocar: son 2 toques, capa → Efectos. Los porcentajes salen con un `%%` de más, un error de la app.

## Escenas

16 pads fijos en una sola pantalla, 4 × 4. El último cargado o guardado queda resaltado.

- **Tocar** carga la escena, sin preguntar. En un directo, un toque accidental cambia todo.
- **Mantener un pad vacío:** guardar la configuración actual, Aprender MIDI.
- **Mantener un pad con escena:** guardar encima, duplicar al primer pad vacío, Aprender MIDI, renombrar y borrar.
- **Qué guarda:** las 8 capas, el volumen maestro y el tempo de Synth2 (visto). El manual detalla SF2, preset, envolvente, volumen, panorama, armado, canal, rango, octava, armonía y controles MIDI. No aclara si incluye los efectos.
- **Aprender MIDI:** un CC activa la escena con valor mayor que 0, en cualquier canal; CC1 y CC64 están reservados (manual).
- **Guardar encima no pide confirmación** (manual).
- Si falta el SF2 de una escena, la capa se carga vacía y avisa (manual).
- Al abrir la app vuelve la última escena usada (manual). Se vio que la app abrió con la escena activa puesta.
- **No hay exportar ni importar escenas** en ninguna pantalla visitada.
- El manual no dice qué pasa con las notas sostenidas al cambiar de escena.

## Acordes

Pantalla para tocar acordes con botones grandes. No está en el manual.

- Tonalidad (12), octava, 7ª y escala: mayor, menor, menor armónica, menor melódica, dórica, frigia, lidia, mixolidia y locria.
- Siete botones, uno por grado, con el nombre del acorde.
- **Palanca** táctil: se mantiene el acorde y se mueve para cambiarle el color. Cada dirección se elige entre ninguna, 6ª, 7ª diatónica, 7ª dominante, maj7, add9, sus2, sus4, 9ª y octava.
- **MIDI:** un CC por acorde y uno por eje. Con 64 o más sostiene; por debajo suelta.

## Teclado en pantalla

Dos octavas, C3 a C5, y selector de canal: Todos o 1–16. El manual dice que siempre envía por el canal 1; la pantalla muestra otra cosa. No se vieron controles para cambiar de octava.

## Biblioteca

Buscador, lista con el tamaño y la capa que usa cada archivo, Importar y Eliminar. Eliminar pide confirmación y descarga las capas que lo usan (manual).

## Ajustes

### Salida

- **Dispositivo de salida:** solo lista lo conectado. **Por defecto fuerza el altavoz aunque haya una interfaz USB**, y si el elegido se desconecta **vuelve sola al altavoz**.
- **Frecuencia:** 44.1, 48, 88.2 o 96 kHz. Estaba en 48.
- **Latencia de audio**, con el valor real en este teléfono:

| Pedido | Aplicado | Latencia que muestra |
|---|---|---|
| 256 | 288 muestras | 6 ms |
| 512 | 576 | 12 ms |
| 768 | 768 | 16 ms |
| 1024, recomendado y en uso | 1056 | 22 ms |
| 1536 | 1536 | 32 ms |

Es la duración del búfer, no una medida de extremo a extremo. Cambiar la salida, la frecuencia o el búfer reinicia el audio y recarga los bancos.

### MIDI

- USB / Android MIDI: se detecta solo, sin configurar. Mostraba "Teclado virtual — Conectado y recibiendo notas"; lo crea la versión de prueba de Live Keys, y SF2-4You se conecta a él: se vio en `dumpsys midi`.
- Bluetooth LE: escanear y conectar. Estaba apagado.
- **Polifonía por capa:** 8, 16, 32, 64 o 128 voces; estaba en 32. Un sonido estéreo gasta 2 voces por nota. Se aplica al instante.

### Ayuda

Manual dentro de la app, con buscador e índice. No cubre Acordes, Efectos ni Synth2, y tiene datos viejos: latencia, polifonía, CC1 y canal del teclado.

## Lo que se aprende para Live Keys

**A favor**

- Todas las escenas a la vista, con botones grandes y cambio por un CC del controlador.
- Mostrar en cada opción de búfer lo que el teléfono aplicará de verdad.
- Mover un control solo cambia ese valor; el resto sigue como el SF2. Es el mismo principio de [expression.md](expression.md).
- Quitar un banco exige doble toque o mantener.
- Búfer recomendado, marcado como tal.

**En contra**

- Volver sola al altavoz es lo contrario de lo decidido para Live Keys: perder la interfaz sin que se note.
- Guardar encima de una escena sin confirmar, y sin copia ni exportación.
- El volumen maestro es el del teléfono.
- "Atrás" desde Acordes **sale de la app** (visto). En vivo es un riesgo.
- No se vio ningún aviso de cortes, picos de carga ni estado por tramo; solo CPU y RAM.

## Sin visitar

| Qué | Por qué |
|---|---|
| Motor Synth2, y su tempo | Elegirlo cambia el motor de la capa en el acto |
| Selector de archivos de Importar | Sale de la app |
| Confirmaciones de borrar y eliminar | Riesgo de perder datos |
| Ventana de Aprender MIDI y de Renombrar | Cambian asignaciones o nombres |
| Bluetooth LE activo | Bluetooth apagado; no se cambió |
| Contenido de las otras escenas | Cargarlas cambia la configuración en uso |
| Editor de las capas 3 a 8, y las pestañas Envolvente, MIDI y Efectos de la capa 2 | Se dan por iguales a las vistas; sin comprobar |
| Vertical y otras salidas de audio | No se probaron |

**Estado al terminar:** mismas 14 escenas con los mismos nombres, la misma activa, y la capa 1, los volúmenes y el maestro iguales en pantalla. No se comparó el contenido interno de cada escena.

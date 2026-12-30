# Referencia: Synth Module

Inventario del 2026-12-29 hecho **a partir de un video**, sin instalar la app: ["Synth module demostração completa"](https://www.youtube.com/watch?v=LSwVDYyF-QU), del propio creador, enero de 2026, 56 minutos, en portugués. Es una referencia de funcionalidad, no un diseño a copiar. Las otras apps: [SF2-4You](reference-sf2-4you.md) y [MIDILIVE](reference-midilive.md); la comparación, en [app-survey.md](app-survey.md).

**Cómo leerlo.** Se leyó todo el subtítulo automático y se miraron unos 140 cuadros elegidos, no el video entero. No se escuchó el audio.

- Sin marca: se ve en pantalla.
- **(dice)**: lo afirma el creador; no se comprobó.
- `[mm:ss]`: minuto aproximado, para volver a mirarlo.

La versión de la app no se vio. Puede haber cambiado desde enero.

## En pocas palabras

Mezclador de 12 pistas (dice) con SoundFonts, efectos por pista y un **Live Set** de 16 presets por página. Es la más cercana a un módulo de escenario de las tres. Lo más útil para Live Keys es cómo trata la rueda, el pedal y el pitch bend, pista por pista.

## Mapa de pantallas

```text
Mezclador (inicio)
├─ Drum Pad · Live Set · Continuous Pad
├─ Visor: preset activo · RAM en uso
├─ Tienda de sonidos ── Essential Pack
├─ Varita: asignar controles (MIDI learn)
├─ Ajustes ── General · System
├─ MASTER (se puede ocultar)
└─ Pista
    ├─ Nombre: elegir sonido
    ├─ Canal · Solo · nota mínima y máxima · volumen · ARM
    ├─ Engranaje ── Velocity · Modulation · Filters
    └─ FX ── Dynamics · Time & Space · Synthesis
```

## Índice del video

| Minuto | Tema |
|---|---|
| 0:30 | Mezclador, canales, asignar controles, splits |
| 4:30 | FX: compresor, EQ, saturación, trémolo, delay, reverb |
| 9:00 | Articulación: mono, legato, glide |
| 13:00 | Curva de velocity |
| 15:30 | Transposición, pitch bend, rueda, aftertouch, expresión |
| 19:15 | Filtros MIDI y ejemplo del acordeón |
| 22:45 | Ajustes: audio, polifonía, pedal, mono |
| 26:45 | Sistema: salida, limitador, calidad, copia de seguridad |
| 31:00 | Descarga de sonidos y selector |
| 35:30 | Live Set: cambiar, copiar, borrar, guardar |
| 42:00 | Drum Pad |
| 44:30 | Continuous Pad |
| 48:45 | Teclado en pantalla, temas, protección contra roces |
| 51:15 | Cambio de sonidos tocando |
| 52:00 | Requisitos, licencia y venta |

## Mezclador

- **Pista:** canal (`CH ANY` acepta cualquiera), solo, nota mínima y máxima, volumen con medidor, ARM, ajustes y FX. El botón FX queda iluminado en algunas pistas; parece indicar efectos activos.
- **Asignar controles** [2:00]: se activa la varita, se toca el control en pantalla y se mueve el del teclado. "Remove mapping" lo quita. Hay que apagar la varita al terminar.
- **Split tocando la tecla** [3:20]: con la varita activa se toca la nota mínima o máxima y luego la tecla (dice).
- **Visor:** muestra el nombre y valor de lo que se mueve; por ejemplo, volumen 84.
- **Protección contra roces** [50:00] (dice): ARM pide un toque algo más largo, y el volumen solo responde si el dedo se mueve en línea recta.
- Mantener pulsado el nombre de la pista permite limpiarla sin tocar el preset guardado (dice) [41:30].
- **No se vio un botón de pánico.**

## FX por pista

| Grupo | Efecto | Controles |
|---|---|---|
| Dynamics | Compresor | Threshold, ratio, attack, release, knee, mix, gain |
| Dynamics | EQ gráfico | 31 bandas (dice); izquierda y derecha juntas o separadas |
| Dynamics | "Warmth", saturación | Drive, tono, nivel, mezcla, bias |
| Time & Space | Trémolo | Forma de onda, frecuencia, fade, fase, intensidad |
| Time & Space | Delay | Tiempo, repeticiones, tap, sync, filtros, modulación, ping-pong |
| Time & Space | Reverb | Decay, tono, tamaño, mezcla; lista de salas editables y 6 accesos rápidos |
| Synthesis | Articulación | Mono, legato, poly, glide por tiempo o por velocidad |

- El texto de la copia de seguridad también nombra chorus; no se vio en pantalla.
- El creador advierte que, si se apaga el delay con el ping-pong encendido, sigue sonando [7:30].

## Ajustes de la pista

### Velocity

General o propia de la pista. Curvas soft, linear, medium y hard. El editor grande agrega entrada y salida mínima y máxima, y gamma.

### Modulation

| Bloque | Opciones |
|---|---|
| Transposición | Semitonos; doble toque vuelve a 0 (dice) |
| Pitch bend | Rango **separado** hacia abajo y hacia arriba; 2 y 2 al verlo |
| Rueda (CC1) | Nada, volumen o trémolo; **mínimo, máximo** e invertir |
| Aftertouch | Nada, volumen o trémolo; cantidad y sensibilidad |
| Expresión | Nada, volumen o trémolo; **mínimo y máximo** |
| Pitch bend → volumen | Mínimo, máximo e invertir |

Rueda, aftertouch, expresión y pitch bend → volumen tienen interruptor propio y se veían **apagados** al abrir la pantalla.

Uso que propone el creador: piano en una pista y cuerdas en otra, con la rueda manejando solo el volumen de las cuerdas [17:30].

### Filters

- Pedal de sustain (CC64) sí o no, por pista. Ejemplo: que no actúe en las cuerdas.
- Ignorar otros CC, ignorar velocity, ignorar pitch bend.
- "Pitch Bend Center 0": para usar el pitch bend como volumen en un acordeón; actúa solo hacia un lado (dice).

"Ignorar otros CC" protege los valores guardados en el sonido cuando una perilla manda volumen, pan o corte sin querer (dice) [21:30].

## Live Set

- Organización: **banco → página → 16 presets**. Se vieron los bancos User 1 a 4 y las páginas hasta la 6; ambas listas seguían. Las páginas se pueden renombrar.
- Un toque carga el preset, con volúmenes, efectos y ajustes (dice). También se asigna al controlador y funciona desde otra pantalla (dice).
- **Carga los 16 de la página y descarga los anteriores** (dice). Cambiar de página tiene una espera [38:15].
- **Primero cambia el audio y después la pantalla**, a propósito (dice) [36:15].
- **SAVE aparece solo si hay cambios sin guardar.** También sale al mover un volumen desde el teclado; el creador recomienda ignorarlo [40:15].
- Copiar: tocar uno y luego un lugar vacío. Borrar: mantener pulsado; **no se vio confirmación**.
- Al reabrir la app vuelve al último preset (dice).

El creador muestra cambios "sin corte" [51:30], pero toca la nota **después** de cambiar. No demuestra qué pasa con una nota sostenida.

## Biblioteca

- Essential Pack: 16 categorías y **210 sonidos** en pantalla; el creador dice 216. Descarga total, por categoría o de a uno.
- Selector: 16 categorías, lista y búsqueda.
- **Pin** [33:30]: deja abierta la lista para probar sonidos mientras se toca, y los volúmenes asignados siguen respondiendo (dice). Sin Pin, elegir uno vuelve al mezclador.
- Si un sonido no suena, sugiere borrarlo y descargarlo de nuevo: puede quedar mal bajado sin aviso [31:45].
- No se vio cómo importar un SF2 propio.

## Ajustes generales

| Ajuste | Opciones | Estaba en |
|---|---|---|
| Frecuencia | 44 100 o 48 000 Hz | 48 000 |
| Búfer | Hasta 1024 muestras | 384; de fábrica 512 (dice) |
| Polifonía | Hasta 400 voces | 400; de fábrica 150 (dice) |
| Calidad | Low (lineal), Mid (4.º orden), High (sinc + 2x), Ultra (sinc + 4x) | Mid |
| Salida mono | Suma los dos canales, para un solo cable | No |
| Line Out | Baja 20 dB la salida de auriculares | No |
| Limitador master | Umbral, ganancia, techo | No |
| Invertir pedal | Para pedales tipo Yamaha o Kawai | No |
| Afinación general | Doble toque la restablece | — |

- **La latencia mostrada es solo el búfer:** 384 → 8,00 ms y 512 → 10,67 ms, exactamente búfer ÷ 48 000. El creador habla de "latencia cero" con 128; no se demuestra.
- Mover el búfer "traba" un momento el audio (dice) [23:45].
- Cambiar la calidad pide cerrar y abrir la app (dice).
- **Copia de seguridad:** exporta todo junto, con mapeos y ajustes. Quien la recibe necesita los mismos sonidos (dice). Tras importar hay que reiniciar.
- Los nombres de calidad se parecen a las opciones de interpolación de FluidSynth. Que use ese motor es una **hipótesis**.

## Otras funciones

- **Drum Pad:** 15 pads visibles (el creador dice 16), 4 presets, sonidos WAV propios; volumen y velocity por pad.
- **Continuous Pad:** fondo continuo con 4 capas (nivel, corte, filtro, release, nota), 12 tonos, 5 presets, volumen y reverb. Cambia de tono de forma suave (dice).
- **Teclado en pantalla:** el creador lo presenta como diversión.
- **Temas:** varios, con editor de colores y tamaños de botones y faders.

## Requisitos y compra

- Mínimo 8 GB de RAM; con 4 GB no la aconseja y 6 GB le parece poco (dice). También dice usarla en un Redmi Note 12.
- El visor marcaba entre 7,8 y 9,2 de 12 GB. Parece la memoria de todo el teléfono, no la de la app.
- En enero de 2026 se vendía por contacto directo, con usuario y clave, para un solo dispositivo. Cambiar de teléfono requería pedirlo al creador. La publicación en Play Store estaba pendiente.

## Lo que se aprende para Live Keys

**A favor**

- Mínimo y máximo para la expresión: con un mínimo mayor que cero, el pedal no deja la app muda.
- Elegir por capa quién responde al pedal, a la rueda y al pitch bend.
- Tener cargado de antemano lo que se puede tocar enseguida.
- Cambiar primero el audio y después la pantalla.
- Avisar que hay cambios sin guardar, sin bloquear.
- Salida mono para un solo cable.
- Fijar el split tocando la tecla, y probar sonidos sin cerrar la lista.
- Protección contra roces en los controles delicados.

**En contra**

- Consume mucho: los requisitos no salen de una medición, pero el propio creador descarta los teléfonos modestos.
- Licencia atada a un teléfono: si se rompe antes de tocar, se depende de otra persona.
- El aviso de guardar no distingue edición de interpretación.
- Borrar un preset con una pulsación larga, sin confirmación a la vista.
- Sin pánico a la vista.
- Latencia presentada como total cuando es solo el búfer.

## Sin comprobar

- Sonido, latencia, estabilidad y consumo reales.
- Qué pasa con notas sostenidas al cambiar de preset, si se desconecta el teclado o si se pierde la salida.
- Qué hace la expresión con su bloque apagado, y si avisa cuando el volumen queda en cero.
- Si el controlador puede ir al preset anterior o siguiente; solo se habla de asignar presets.
- Funcionamiento sin internet y validación de la licencia.

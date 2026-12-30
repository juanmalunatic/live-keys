# Expresividad y efectos

Fecha: 2026-12-29. Lista de deseos revisada; no es lo esencial y espera a que el núcleo esté firme. Resume una propuesta externa y su revisión. Salvo donde se indica, nada de esto está probado.

## Principio

Aprovechar lo que FluidSynth ya ofrece, sin modificar el SF2 y sin motor de efectos ni editor de sonidos propios. Sin tocar ningún control, el banco suena como el original. Que el motor admita algo no obliga a mostrarlo.

## Qué hay hoy (por lectura del código)

- Pitch bend, modulación (CC1), expresión (CC11) y aftertouch de canal ya llegan a FluidSynth. Falta probar cómo responden con un banco real.
- Reverb y chorus están desactivados.
- Todo va por un solo canal MIDI: las capas con volumen propio exigen usar varios y van con splits.
- PÁNICO, y la desconexión del teclado, restablecen expresión, modulación, aftertouch, panorama y el volumen del tono (CC7). Antes, un pedal o una perilla en cero dejaba la app muda.
- Cambiar de tono **no** mueve la expresión ni la modulación: siguen donde está el pedal o la rueda. El volumen sí pasa al del tono nuevo.

## Orden

1. **Controles pegados:** hecho el 2026-12-29 en Windows y emulador. SONIDO y Probar dicen "Expresión en cero" o "Volumen en cero" y qué tocar; el historial lo anota solo si se está tocando. Falta definir qué pasa con una nota sostenida al cambiar de tono: ver [roadmap.md](roadmap.md).
2. **Probar pitch bend, CC1 y CC11** con el banco real.
3. **Reverb**, por necesidad musical ya identificada. Medir la carga con y sin ella.
4. **Brillo (filtro)**, como experimento: `fluid_synth_set_gen` con `GEN_FILTERFC`, en notas sostenidas y nuevas; comprobar que cero devuelve el sonido original. Puede subir la carga por voz.
5. **Trémolo, glide, chorus y asignar perillas (MIDI Learn)**, solo si una canción los pide.

Fuera de alcance: Leslie dinámico, drawbars independientes, rack de efectos y editor de SF2.

## Controles

Una rueda, una perilla y un control táctil ocupan una mano por igual; un pedal, ninguna. El táctil es una opción válida cuando una mano queda libre, por ejemplo en un solo. Conviene que sea grande, que se use sin mirar y que se defina si vuelve al centro al soltarlo (pitch) o se queda (modulación, brillo).

Pendiente: anotar qué controles tiene el teclado que se usa en vivo.

## Qué mirar en SF2-4You y MIDILIVE

- Qué controles y efectos ofrecen, y cuántos toques cuesta llegar a ellos.
- Si están en la pantalla de tocar o en un menú; tamaño y forma (deslizador, rueda, botón).
- Si vuelven solos al soltarlos y qué pasa al cambiar de sonido.
- Si se guardan por escena, por sonido o para toda la app.
- Si se pueden asignar a una rueda, perilla o pedal, y cómo.
- Reverb: activada de fábrica o no, y qué se puede ajustar.
- Búfer y latencia que muestran.

Resultado del barrido: en [app-survey.md](app-survey.md#respuestas-a-expressionmd).

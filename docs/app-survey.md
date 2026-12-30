# SF2-4You, MIDILIVE y Synth Module: comparación

Hecho por el agente el 2026-12-29. SF2-4You y MIDILIVE se recorrieron en el A35, con un script por ADB que lee los textos de cada pantalla. **Synth Module no se instaló:** sale de un video de su creador, así que su columna vale menos como evidencia. Detalle de cada app:

- [SF2-4You 0.1.15](reference-sf2-4you.md)
- [MIDILIVE 1.34.7](reference-midilive.md)
- [Synth Module](reference-synth-module.md)

Son referencias de funcionalidad, no diseños a copiar. Se leyeron pantallas; **no se midió sonido, latencia ni estabilidad**. No se abrió todo: cada documento termina con lo que quedó sin visitar o comprobar. Volcados y capturas quedaron fuera del repo.

## Tabla

La última columna es una propuesta del agente, por confirmar.

| Función | SF2-4You | MIDILIVE | Synth Module (video) | Live Keys |
|---|---|---|---|---|
| Cambiar de escena | 2 toques; 16 pads | Barra en la pantalla de tocar | 1 toque; páginas de 16 | Ya está: 1 toque, 4 tonos por canción |
| Cambiar por controlador | Un CC por escena | CC anterior y siguiente | Un control por preset | **Copiar** anterior/siguiente |
| Notas al cambiar de escena | No lo dice | Se apagan en un tiempo configurable (120 ms) | No se demuestra | Decidido: siguen igual hasta soltarlas |
| Si se pierde la salida | Vuelve sola al altavoz | No se vio | No se vio | **Descartar**: se espera y se reabre |
| Pánico | Siempre a la vista | No se vio | No se vio | Ya está |
| CC1 y CC11 | CC1 solo en el manual; CC11 no se vio | Ignorar cada uno, por instrumento | Por pista: volumen o trémolo, con mínimo y máximo | Se restablecen con PÁNICO; ignorarlos, después |
| Aftertouch | No se vio | Apagado de fábrica | Por pista; apagado al verlo | **Revisar**: hoy llega al sinte |
| Capas | 8 | Varias; límite gratis sin ver | 12 pistas | Lista de deseos: hoy un tono a la vez |
| Splits | Nota mínima y máxima | Igual | Igual; se fija tocando la tecla | Lista de deseos, sin prioridad |
| Transposición | Octavas, por capa | Semitonos, global y por instrumento | Semitonos, por pista | **Copiar** la de semitonos |
| Reverb | 3 controles, por capa | Ambiente y mezcla; 0 % en el ejemplo | 4 controles y lista de salas, por pista | **Copiar** la simple: ambiente y cantidad |
| Brillo (filtro) | Corte y resonancia | Corte, asignable a una perilla | Solo en Continuous Pad | Experimento ya previsto |
| Chorus | Sí | No se vio | Nombrado, no visto | Solo si una canción lo pide |
| Curva de toque | No se vio | Por teclado, con asistentes | General o por pista | Después; una curva simple alcanza |
| Asignar controles | Escenas y acordes | Casi todo | Casi todo | Solo lo que se use en vivo |
| Exportar | No se vio | Por proyecto | Todo junto; pide reiniciar al importar | Ya está |
| Chequeo antes de tocar | No | Volumen, brillo, No molestar, avión, temperatura | No se vio | **Mejorar**: avisar, sin cambiar el volumen solo |
| Estado del audio | CPU y RAM | Búfer pedido y real, ráfaga, cortes | RAM; latencia calculada del búfer | Ya está, con estado por tramo |
| Metrónomo, notas, pads, grabador, acordes | Acordes | Los demás | Pads y fondo continuo | Descartar por ahora |

## Búfer y latencia que muestra cada una

| App | Búfer | Lo que muestra | Observación |
|---|---|---|---|
| SF2-4You | 1024 → 1056 muestras | 22 ms | Valor recomendado y en uso |
| MIDILIVE | 128 → 768 muestras | "Unos 4.0 ms" | Cuenta un bloque de 192; el búfer real son 16 ms |
| Synth Module | 384 muestras | 8,00 ms | Es solo el búfer pedido; el real no se muestra |
| Live Keys | 192 muestras | 4 ms de búfer; 5 ms estimados por Android | Del [registro de pruebas](test-log.md) |

Son cifras de búfer de cada app con ajustes distintos, no una comparación de latencia de extremo a extremo. Para eso sigue el punto 9 del [backlog](roadmap.md).

## Respuestas a [expression.md](expression.md)

De SF2-4You y MIDILIVE; lo de Synth Module va aparte, al final.

- **Acceso:** ninguna mostró controles de expresión o modulación en la pantalla de tocar. Los efectos están a 2 toques en SF2-4You y a 1 en MIDILIVE.
- **Forma:** deslizadores en ambas. No se vio ninguna rueda ni control que vuelva solo al centro.
- **Dónde se guardan:** por capa o instrumento, más los del master en MIDILIVE. Ninguna aclara si los efectos cambian con la escena.
- **Asignar a perillas:** en MIDILIVE volumen, EQ, cutoff, pan y más, pero no reverb. En SF2-4You no se vio para efectos.
- **Expresión en cero:** ninguna muestra que avise cuando el silencio viene de ahí.
- **Synth Module:** la rueda y el pedal se configuran por pista, con mínimo y máximo. Un mínimo mayor que cero evita el silencio. Tampoco se vio un aviso.

## Qué cambia en el backlog

1. **Nada desplaza a la confiabilidad.** Restablecer CC1, CC11 y CC7 ya está hecho.
2. Al hacer "Cambio de canción sin abrir una lista", incluir anterior y siguiente por CC.
3. Transición entre tonos: decidida. Las notas siguen con su sonido y volumen hasta soltarlas, sin el apagado automático de MIDILIVE.
4. Al hacer el chequeo previo, tomar la lista de MIDILIVE, avisando en vez de cambiar.

De Synth Module, para después de lo fundamental y por confirmar:

5. Un **mínimo de expresión**, solo si restablecer y avisar no alcanza.
6. Al hacer capas, elegir por capa si responde al pedal, a la rueda y al pitch bend.
7. **Salida mono** para un solo cable: chica y útil si el lugar da una sola entrada.

El cambio de tono no espera a la pantalla: el código aplica primero el sonido.

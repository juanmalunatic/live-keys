# SF2-4You y MIDILIVE: comparación

Recorrido hecho por el agente el 2026-12-29 en el A35, con un script por ADB que lee los textos de cada pantalla. Detalle de cada app:

- [SF2-4You 0.1.15](reference-sf2-4you.md)
- [MIDILIVE 1.34.7](reference-midilive.md)

Son referencias de funcionalidad, no diseños a copiar. Se leyeron pantallas; **no se midió sonido, latencia ni estabilidad**. No se abrió todo: cada documento termina con su lista "Sin visitar". Volcados y capturas quedaron fuera del repo.

## Tabla

La última columna es una propuesta del agente, por confirmar.

| Función | SF2-4You | MIDILIVE | Live Keys |
|---|---|---|---|
| Cambiar de escena | 2 toques; 16 pads | Barra en la pantalla de tocar | Ya está: 1 toque, 4 tonos por canción |
| Cambiar por controlador | Un CC por escena | CC anterior y siguiente | **Copiar** anterior/siguiente |
| Notas al cambiar de escena | No lo dice | Se apagan en un tiempo configurable (120 ms) | **Copiar la idea**; decisión abierta |
| Si se pierde la salida | Vuelve sola al altavoz | No se vio | **Descartar**: se espera y se reabre |
| Pánico | Siempre a la vista | No se vio | Ya está |
| CC1 y CC11 | CC1 solo en el manual; CC11 no se vio | Ignorar cada uno, por instrumento | Primero restablecerlos; ignorarlos, después |
| Aftertouch | No se vio | Apagado de fábrica | **Revisar**: hoy llega al sinte |
| Capas | 8 | Varias; límite gratis sin ver | Según lo que pidan las canciones |
| Splits | Nota mínima y máxima | Igual | **Copiar** si hacen falta |
| Transposición | Octavas, por capa | Semitonos, global y por instrumento | **Copiar** la de semitonos |
| Reverb | 3 controles, por capa | Ambiente y mezcla; 0 % en el ejemplo | **Copiar** la simple: ambiente y cantidad |
| Brillo (filtro) | Corte y resonancia | Corte, asignable a una perilla | Experimento ya previsto |
| Chorus | Sí | No se vio | Solo si una canción lo pide |
| Curva de toque | No se vio | Por teclado, con asistentes | Después; una curva simple alcanza |
| Asignar controles | Escenas y acordes | Casi todo | Solo lo que se use en vivo |
| Exportar | No se vio | Por proyecto | Ya está |
| Chequeo antes de tocar | No | Volumen, brillo, No molestar, avión, temperatura | **Mejorar**: avisar, sin cambiar el volumen solo |
| Estado del audio | CPU y RAM | Búfer pedido y real, ráfaga, cortes | Ya está, con estado por tramo |
| Metrónomo, notas, pads, grabador, acordes | Acordes | Los demás | Descartar por ahora |

## Búfer y latencia que muestra cada una

| App | Búfer | Lo que muestra | Observación |
|---|---|---|---|
| SF2-4You | 1024 → 1056 muestras | 22 ms | Valor recomendado y en uso |
| MIDILIVE | 128 → 768 muestras | "Unos 4.0 ms" | Cuenta un bloque de 192; el búfer real son 16 ms |
| Live Keys | 192 muestras | 4 ms de búfer; 5 ms estimados por Android | Del [registro de pruebas](test-log.md) |

Son cifras de búfer de cada app con ajustes distintos, no una comparación de latencia de extremo a extremo. Para eso sigue el punto 9 del [backlog](roadmap.md).

## Respuestas a [expression.md](expression.md)

- **Acceso:** ninguna mostró controles de expresión o modulación en la pantalla de tocar. Los efectos están a 2 toques en SF2-4You y a 1 en MIDILIVE.
- **Forma:** deslizadores en ambas. No se vio ninguna rueda ni control que vuelva solo al centro.
- **Dónde se guardan:** por capa o instrumento, más los del master en MIDILIVE. Ninguna aclara si los efectos cambian con la escena.
- **Asignar a perillas:** en MIDILIVE volumen, EQ, cutoff, pan y más, pero no reverb. En SF2-4You no se vio para efectos.
- **Expresión en cero:** ninguna muestra que avise cuando el silencio viene de ahí.

## Qué cambia en el backlog

1. **Nada desplaza a la confiabilidad.** El siguiente paso sigue siendo restablecer CC1 y CC11.
2. Al hacer "Cambio de canción sin abrir una lista", incluir anterior y siguiente por CC.
3. Definir la transición entre tonos: con un tiempo corto, las notas no se cortan en seco.
4. Al hacer el chequeo previo, tomar la lista de MIDILIVE, avisando en vez de cambiar.

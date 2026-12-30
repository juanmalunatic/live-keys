# Registro de pruebas

Formato en [roadmap.md](roadmap.md#formato-mínimo-del-registro-de-pruebas). Lo más reciente arriba.

## 2026-12-29 · A35, 20 minutos seguidos

APK de 335a9a5, KehoeKeys v1 (banco 0, programa 0), 2 ráfagas (192 muestras), altavoz, app en pantalla, cargando por USB. Acordes de 6 notas con pedal por USB MIDI, transpuestos entre -12 y +11 semitonos y con velocidad de 50 a 109.

| Medida | Resultado |
|---|---|
| Notas | 9312 enviadas, 0 errores de envío |
| Resúmenes por minuto | 21 bien, 0 con problemas; 0 cortes |
| Carga máxima por minuto | entre 36 y 99 %; dos avisos de carga alta (92 % a las 19:25 y 99 % a las 19:30) |
| Notas colgadas | ninguna: 0 voces al final |
| Memoria | RSS de 254 a 175 MB; swap de 220 a 280 MB, estable desde el minuto 8 |
| Temperatura de la batería | de 34,5 a 37,3 °C, todavía subiendo al terminar |
| Estado térmico de Android | 0 hasta el minuto 16; 1 (leve) en el 20 |

- **Picos restantes:** en el de 99 % el cálculo ocupó 88 %, ya en un núcleo rápido; en el de 92 %, 64 %. Causa sin aislar; el calor o la frecuencia del procesador son hipótesis.
- **Limitaciones:** una corrida, cargando y sin pantalla en segundo plano. No prueba horas de uso ni la Scarlett.
- **Siguiente:** equipo real; más adelante, un ensayo de más de una hora para ver si el calor se estabiliza.

## 2026-12-29 · A35, núcleos rápidos con 2 ráfagas

APK de 335a9a5; mismo entorno y acordes que la prueba de abajo, 60 s. Único cambio: búfer de 4 a 2 ráfagas (192 muestras, 4 ms).

- **Resultado:** 0 cortes (396 notas en el resumen por minuto), carga media de los picos 19 %, máxima 51 %, ninguna lectura de 80 % o más (123 lecturas). Latencia estimada por Android 5 ms; con 4 ráfagas, 9 ms.
- **Decisión provisional:** quedarse con 2 ráfagas, el valor de fábrica de la app.
- **Limitaciones:** una corrida, por el altavoz. Los últimos segundos no entraron en el resumen por minuto; no había avisos de cortes al leer el historial. Con la Scarlett la ráfaga y la latencia pueden ser otras.
- **Siguiente:** ensayo más largo; después, equipo real.

## 2026-12-29 · A35, audio en los núcleos rápidos

Mismo entorno, acordes, búfer (4 ráfagas) y duración que la prueba de abajo; único cambio: pedir los núcleos que no son los más lentos. L0 15/15 y L1 22/22 antes de instalar. Android lo concedió: `Cpus_allowed_list: 4-7`.

| Peor callback de cada medio segundo, tocando | Antes | Con núcleos rápidos |
|---|---|---|
| Lecturas | 81 | 80 |
| Carga media | 55 % | 19 % |
| Carga máxima | 115 % | 58 % |
| Lecturas de 80 % o más | 11 | 0 |

- **Cómo decide:** compara la frecuencia máxima de cada núcleo al abrir la salida, sin nada fijo por modelo. Si son iguales, no se pueden leer o Android no lo permite, no cambia nada.
- **Limitaciones:** una corrida de 40 s por caso, por el altavoz y con la app en pantalla. Sin medir: batería, calor, uso largo, pantalla en segundo plano ni otro teléfono.
- **Siguiente:** repetir con 2 ráfagas para ver si se recupera la latencia menor sin cortes.

## 2026-12-29 · A35, qué pasa en los picos de carga

Mismo entorno y acordes, 4 ráfagas, USB MIDI, 40 s. APK debug con la medición de este mismo commit. L0 15/15 y L1 22/22 antes de instalar. Cada lectura es el peor callback de medio segundo: carga (tiempo total), cálculo (tiempo de CPU del hilo) y núcleo. Se activa con `adb shell setprop log.tag.LiveKeysLoad DEBUG` y se lee con `adb logcat -s LiveKeysLoad`.

- **Núcleo:** 80 de las 81 lecturas con más de 6 voces cayeron en los núcleos lentos (0-3).
- **Cálculo lento:** hasta 99 % en un núcleo lento, sin interrupción (núcleo 3, 60 voces). La única lectura en un núcleo rápido marcó 16 %, con una sola muestra.
- **Interrupciones o esperas:** en el núcleo 0 hubo picos de 102 a 107 % con solo 50 a 59 % de cálculo.
- **Resultado:** se suman las dos cosas, y ambas aparecen en los núcleos lentos. Las voces son las de la lectura, no las del instante del pico. El resumen por minuto de esta corrida no se había escrito al leer; no hubo aviso de cortes.
- **Siguiente:** probar un solo cambio, mantener el hilo de audio en los núcleos 4-7, y comparar con la misma medición.

## 2026-12-29 · A35, causa de los picos de carga (abierta)

Mismo entorno y acordes, 4 ráfagas, USB MIDI, 30 s, con un monitor por ADB cada ~0,5 s sobre el hilo de audio. Commit 0f798a8, sin cambios de código.

- **Esperas de memoria:** 0 fallos de página nuevos en el hilo de audio, con picos de carga de 114 % y 89 %. En esta corrida la memoria no los explica.
- **Memoria comprimida:** el swap de la app subió de 137 a 357 MB durante la prueba y `VmLck` es 0: el banco no está fijado en RAM. Los acordes ya se habían tocado; una nota nueva, o tras mucho rato, podría tener que esperar. Sin probar.
- **Procesador:** el hilo salta entre los núcleos 0-3 y 4-7 y su frecuencia varía entre 533 y 2400 MHz. Las muestras más cercanas a los dos picos cayeron en el núcleo 3; son dos casos, no una prueba.
- **Compilación:** código nativo con -O2; no es una compilación sin optimizar.
- **Siguiente:** medir en cada pico el tiempo de CPU frente al tiempo total, el núcleo y las voces, para separar cálculo lento de interrupciones.

## 2026-12-29 · A35, USB MIDI desde el PC

Mismo entorno, banco, tono, salida y búfer (192) que la prueba de abajo; acordes parecidos, con otro ritmo. Notas enviadas por Windows al puerto "MIDI function", sin ADB mientras sonaban. ADB sigue activo en modo USB "MIDI".

| Corrida | Notas | Cortes | Carga máxima | Latencia estimada |
|---|---|---|---|---|
| Interrumpida, mientras el responsable revisaba las otras apps | 96 | 2 | 105 % | 4 ms |
| Completa, después de esa pausa (1,3 GB disponibles) | 480 enviadas, 444 en el resumen | 0 | 117 % | 5 ms |

- **Búfer de 4 ráfagas (384 muestras, 8 ms), mismo minuto:** 480 notas enviadas, 390 en el resumen; 0 cortes, carga máxima 141 %, latencia estimada 8 ms.
- **Resultado:** los picos siguen sin ADB, así que ADB no los explica. Un callback puede pasar del 100 % sin corte si el búfer lo absorbe; el margen es escaso.
- **Limitaciones:** una corrida por caso; la causa de los picos y de los 2 cortes no está aislada. Los últimos 5 s no entraron en el resumen por minuto; no hubo avisos de cortes en el historial leído al terminar.
- **Decisión provisional:** seguir con 4 ráfagas por margen. No está demostrado que evite cortes: con 2 ráfagas la corrida completa tampoco tuvo. El búfer no baja la carga.
- **Siguiente:** equipo real; la causa de los picos queda pendiente.

## 2026-12-29 · A35, teléfono solo

- **Entorno:** commit d30f34f, APK debug, L2. SM-A356E, Android 16 (A356EXXS9CZD5), por USB al PC y cargando (18 % de batería).
- **Banco:** KehoeKeys_v1.sf2 (302.876.254 bytes), cargado desde Config. Tono: banco 0, programa 0. Volumen de la app 70.
- **Controlador:** teclado virtual de la app, notas enviadas por ADB. No se probó USB "MIDI" ni un teclado físico.
- **Prueba:** unos 75 s: 7 notas sueltas y luego acordes de 6 notas con pedal.

| Medida | Resultado |
|---|---|
| Salida | Altavoz, 48000 Hz, baja latencia sí, exclusivo sí |
| Ráfaga / búfer | 96 / 192 muestras (4 ms) |
| Cortes | 0 en los dos resúmenes por minuto (139 y 420 notas) |
| Carga máxima | 87 % y 99 % |
| Latencia estimada por Android | 5 y 4 ms; no es de extremo a extremo |
| Memoria | unos 440 MB (RSS) tras cargar el banco |
| Estado térmico | 0 (normal) |

- **Limitaciones:** la carga es el peor callback, no el promedio. Hubo 4 avisos de carga alta. Enviar notas por ADB arranca procesos en el teléfono y puede influir; la causa de los picos no está aislada. El responsable dijo que sonaba bien, con el volumen del teléfono al máximo.
- **Siguiente:** repetir con USB "MIDI" desde el PC, sin ADB de por medio, y comparar la carga máxima.

## 2026-12-29 · Cambio de tono y controles pegados · A35 sin equipo externo

- **Condiciones:** SM-A356E, Android 16, APK debug de la rama `m0a-core` sobre `f2e98fe` más el guion de escucha; banco real, altavoz, ráfaga 96, búfer 192, pantalla bloqueada. MIDI por el teclado virtual, por la misma ruta AMidi que uno físico.
- **Método:** `tools/listen.ps1 -Phone`. Los picos son del sinte, antes de la salida: no prueban lo que se oye.

| Caso | Resultado |
|---|---|
| Acorde sostenido, tono nuevo a 35 % | Pico 0,0870 en los 1,5 s posteriores al cambio; 0,0870 en el mismo tramo sin cambiar de tono |
| Lo mismo con pedal y teclas sueltas | Pico 0,0870; al levantar el pedal, 0 voces |
| Expresión en 0 | Pico 0 al tocar; tras PÁNICO vuelve a 0,062–0,068, como antes |
| Perilla de volumen en 0 | Igual que expresión |
| Cortes | 0 |

**Escucha del responsable:** acorde de órgano con cambio a sinte, por el altavoz, dos veces: **aprobado**. Oyó el órgano sin cambios, el sinte encima, el corte del órgano y la última nota sola.

**Observado aparte:** 15 cortes a las 22:00:35, al desbloquear el teléfono y sin guion sonando. Causa sin investigar.

**Pendiente:** escuchar `pedal` (sonó una vez por error, sin evaluar), `expresion` y `volumen`; pedal, perilla y teclado físicos.

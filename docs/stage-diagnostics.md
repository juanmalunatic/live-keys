# Diagnóstico por tramo en escenario

Requisito incorporado el 2026-12-04 a partir de una falla de audio en vivo (03/12). La interfaz USB y las líneas balanceadas habían funcionado en ensayo, pero en el escenario no se obtuvo señal útil; no se aisló el tramo averiado. No atribuir causa raíz a un componente concreto. La meta de uso es poder identificar en aproximadamente 10 segundos dónde se pierde la señal, sin adivinar ni cambiar toda la cadena.

## Cadena y niveles de evidencia

```text
Teclado MIDI → teléfono Android → motor SF2 → stream de salida
    → interfaz USB de audio (Focusrite/Scarlett) → salidas analógicas L/R
    → líneas → consola/PA
```

| Tramo | Diagnóstico previsto | Qué demuestra / qué no demuestra |
|---|---|---|
| MIDI IN | Dispositivo/puerto seleccionado, contador y actividad de mensajes recibidos, Note On/Off y CC64. | Actividad MIDI real en la app, no solo dispositivo detectado. No prueba sonido. |
| Síntesis | Banco y programa cargados, voces activas, medidor de señal estéreo renderizada (peak/RMS o equivalente) y estado del motor. | Que el motor genera muestras, no que lleguen a la salida física. |
| Audio OUT (Android) | Estado del stream, dispositivo/ruta elegida y negociada, sample rate real, frames/burst, buffers, XRun disponibles, errores/reconexión. | Confirma lo que el sistema/driver puede reportar; una ruta USB activa no garantiza recepción o salida analógica. |
| Interfaz USB | Identidad/ruta de audio disponible, actividad de envío que pueda observarse y prueba de escucha/medición externa si hace falta. | La app no debe afirmar recepción efectiva en la interfaz si no puede observarla. Meter interno no prueba salida eléctrica. |
| Salidas L/R de interfaz | Medición/indicador físico independiente por canal conectado en la cadena, o monitoreo analógico validado. | Confirma señal donde se mide; no confirma el extremo de la línea ni el PA. |
| Líneas, consola, PA | Confirmación por canal/entrada en consola, medidor del bus y escucha o prueba de salida. | Verifica el resto de la cadena fuera del teléfono. |

## Diseño de diagnóstico en la app (propuesto)

- Vista compacta de estado con indicadores distinguibles: OK observado, sin señal, desconocido/no verificable, desconectado/error. Nunca mostrar verde para un paso solo porque uno anterior esté bien.
- Meter L/R en el punto de síntesis que realmente observamos; no confundir nivel interno con salida analógica. Registro de pico, actividad y fallas no intrusivo.
- Modo de prueba local que produzca una nota/tono original de diagnóstico a volumen controlado, sin depender del controlador MIDI. Incrementar de forma gradual, con posibilidad de detenerlo inmediatamente y evitar activación accidental en directo.
- Prueba de MIDI sin audio (actividad de entrada), seguida de audio sin depender de MIDI; después, prueba integral.
- Informar ruta de audio real (no solo solicitada); permitir detectar desconexión, recuperar stream, evitar notas colgadas y mostrar cuándo hay que intervenir.
- No registrar logs ni actualizar UI directamente en el callback. Transportar métricas con mecanismos compatibles con tiempo real, solo cuando se implemente y pruebe; medir coste antes/después.
- Mantener el diagnóstico interno desde el prototipo; la UI de escenario final vendrá después de validar la ruta de audio.

## Interfaz de audio y comprobación externa

Se planteó usar Focusrite Scarlett 2i2; generación y configuración exactas por confirmar. Se discutió que las salidas de auriculares y principales suelen poder reproducir simultáneamente con controles de volumen separados; esto es un antecedente conversacional, no una medición de nuestro hardware. Las salidas TRS con TS darían una conexión no balanceada si el equipo lo admite: verificar el manual exacto y probar sin asumir que el resultado será igual a la conexión balanceada.

Preferencia del proyecto: solución externa lo más simple posible, con indicadores independientes por canal entre las salidas analógicas y las líneas, conservando nivel, impedancia y balance adecuados. Evaluar un medidor/monitor pasante compatible con nivel de línea sin comprometer la señal ni introducir ruido. No comprometer el audio de directo para obtener telemetría; comprobar ambos canales, nivel, ruido y funcionamiento sin el dispositivo. Un loopback analógico mediante división de señal y lectura de entradas se discutió como hipótesis, no se validó; no asumir captura USB simultánea en Android, ni crear un bucle de audio/feedback.

## Pruebas de aceptación (pendientes)

1. Cable MIDI desconectado; el primer tramo lo muestra sin producir falso OK.
2. Note On recibido con programa sin salida; MIDI activo y síntesis sin señal distinguibles.
3. Señal sintetizada con salida USB desconectada/cambiada; estado de ruta y error distinguibles.
4. Señal interna y USB pero línea analógica desconectada; el sistema no afirma que el PA recibe señal. El diagnóstico externo aísla el canal.
5. L/R por separado con señal segura; comprobar auriculares y salidas principales según manual y medición real.
6. Reinicio y desconexión/reconexión durante ensayo; verificar recuperación y ausencia de notas colgadas.
7. Simular averías físicas y medir tiempo hasta aislar el tramo (objetivo operacional de ~10 s; sin validación aún).

Registrar equipo, cableado, nivel observado, prueba, resultado y limitación. Solo llamar a un tramo verificado si existe evidencia del propio tramo.

## Historial (2026-12-29)

Config → Historial muestra y exporta los eventos con hora: teclado conectado o perdido, salida activa, detenida, cambiada o congelada, cortes agrupados cada 5 s, carga alta, errores del sinte, bancos, PÁNICO, Probar y el motivo del cierre anterior según Android. También registra cada USB que entra o sale del cable, si Android lo entrega para usarlo, y un resumen por minuto tocado ("minuto bien" o "CON PROBLEMAS") con notas, cortes, carga y latencia estimada. Revisa el estado cada 0,5 s, también en segundo plano. La hora de salida y cortes puede tener ese retraso.

Probado en el emulador: salida detenida y reanudada, teclado virtual retirado y caída de la app. El resto de las fallas se probó con lecturas simuladas. Sin probar con USB real.

"Entrega confirmada" significa que Android informa que el audio avanza hacia el dispositivo. No prueba que la interfaz lo convierta en señal ni que haya algo enchufado al otro lado.

### Otra app puede quitar el USB

Según el código de Android, por MidiManager varias apps leen el mismo teclado a la vez. Pero una app con permiso sobre el USB puede tomarlo en exclusiva (`UsbDeviceConnection.claimInterface` con `force`) y desconectar el controlador del sistema. Vale para teclado e interfaz. No se sabe si MIDILive lo hace: probar en el teléfono. Live Keys se ofrece para abrirse al conectar un teclado, pero eso no le da exclusividad.

## Ruido de fondo (2026-12-29)

- **Sinte:** cero exacto sin notas, comprobado muestra por muestra en L0. No agrega ruido en reposo. Mientras suena, el SF2 puede traer ruido grabado en sus muestras.
- **USB:** los datos son digitales; el hub no agrega soplido a la señal. Una falla ahí se oye como cortes o chasquidos.
- **Alimentación y etapa analógica:** el ruido puede entrar por la corriente USB, bucles de tierra, la interfaz, cables o ganancias. La app no puede oírlo.

Medición pendiente: comparar el ruido en silencio quitando un elemento a la vez (hub, cargador, cables), siempre con el mismo nivel de salida.

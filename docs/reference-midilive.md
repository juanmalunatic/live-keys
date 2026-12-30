# Referencia: MIDILIVE

Recorrido del 2026-12-29 en el Galaxy A35 (Android 16), app `com.app.midilive` **1.34.7**, versión **gratis**, en horizontal y en español. Es una referencia de funcionalidad, no un diseño a copiar. La otra app está en [reference-sf2-4you.md](reference-sf2-4you.md); la comparación y lo que conviene hacer, en [app-survey.md](app-survey.md).

**Cómo leerlo.** Todo sale de los textos y controles vistos, con el proyecto de ejemplo: un instrumento, sin escenas y sin controlador conectado. Lo que la app afirma de sí misma no se comprobó. No se tocó ninguna nota.

## En pocas palabras

Mezclador por **proyectos**, con un instrumento por pista, escenas, efectos y mapeo MIDI amplio. Está más pensada para el escenario que SF2-4You: checklist antes de tocar, transición entre escenas, curva de toque por teclado y diagnóstico de audio.

## Mapa de pantallas

```text
Checklist de escenario (al abrir, si algo necesita atención)
Inicio: proyectos
├─ Pasar a PRO · Importar proyecto · Nuevo proyecto
├─ Conexiones MIDI ── USB · BLE · Guía de conexión USB
├─ Ajustes ── Audio · Escenario · Biblioteca · Proyecto · Interfaz · Soporte
│   └─ Audio ── Sustain Inteligente · Curva de velocity · Mapeo predeterminado
├─ ⋮ del proyecto ── Renombrar · Duplicar · Exportar · Eliminar
└─ Proyecto (mezclador)
    ├─ Escenas ── Gestionar escenas
    ├─ MASTER ── volumen · FX
    ├─ Pista ── MUTE · ARM · PAN · PADS · volumen · FX · nombre: Editar instrumento
    ├─ Añadir instrumento
    ├─ Metrónomo · Teclado de prueba · Drum Pads · Notas
    ├─ Ocultar master, escenas o barra superior
    └─ ⋮ ── Ajustes del instrumento · Velocity · Transposición · Transición de escena
             Mapear controlador · Metrónomo · Barra del grabador · Modo video
```

## Checklist de escenario

Aparece al abrir y también en Ajustes → Escenario. Marca cada punto en verde si está listo.

| Punto | Qué hace |
|---|---|
| Volumen multimedia | **Lo sube al 100 % en cada inicio**; venía activado |
| Brillo | 90 % mientras la app está en pantalla; venía activado |
| Pantalla siempre encendida | Interruptor; venía activado |
| No molestar | Avisa y ofrece abrir los ajustes del teléfono |
| Modo avión | Avisa; no lo cambia |
| Temperatura del teléfono | Informa; decía "normal" |

La ventana de inicio solo muestra volumen y brillo. "No mostrar al abrir" la quita.

## Proyecto: pantalla de tocar

- **Barra superior:** RAM, CPU, estado de la conexión MIDI y accesos. Se puede ocultar.
- **Barra de escenas**, siempre a la vista; también se puede ocultar.
- **MASTER:** volumen, medidor y FX. "AUTO CLIP" baja solo el volumen cuando satura.
- **Pista:** nombre, preset, MUTE, ARM, PAN, PADS, volumen con medidor y FX. Los seis puntos parecen servir para reordenar.
- **No se vio un botón de pánico** en esta pantalla ni en su menú.

### Editar instrumento

Se abre con 1 toque en el nombre. Tiene su propio botón "Guardar cambios".

| Bloque | Opciones |
|---|---|
| Archivo | SF2, o audio MP3/WAV |
| Preset | Lista del SF2 |
| Instrumento | Nombre, controlador que lo toca y canal MIDI |
| Rango | Split mínimo y máximo (0–127); transposición de −24 a +24 semitonos |
| Velocity | Rango propio en lugar del general |
| Mix | Panorama |
| Comportamiento MIDI | Ignorar sustain · invertir sustain · **ignorar expresión (CC11)** · ignorar pitch bend · **ignorar modulación (CC1)** · responder al aftertouch (apagado de fábrica) |
| Quitar | Elimina el instrumento; no se puede deshacer |

La app explica para qué sirve ignorar CC1: "vibrato en el pad, no en el piano". Y deja el aftertouch apagado porque se activa sin querer.

### Pan

Distingue **balance** (atenúa un lado; en el extremo se pierde un canal) de **pan estéreo**, y avisa si el SF2 es estéreo. Hay que pulsar Aplicar.

### FX

| Dónde | Efecto | Controles y valor visto |
|---|---|---|
| Pista | EQ de 3 bandas | Low, Mid, High: 0 dB |
| Pista | Filtro pasa-bajos | Cutoff: 20 kHz |
| Pista | Envolvente | Attack, Decay, Sustain, Release; Delay y Hold en modo avanzado |
| Pista | Reverb | Small, Medium o Large Room, Hall, Plate, Cathedral; mezcla: 0 %, apagado |
| Master | EQ, compresor, limitador | Un deslizador cada uno: 0 %, 0 % y 18 % |

FX está a 1 toque desde el mezclador, por pista. No se vio chorus.

## Escenas

- Una escena guarda la configuración actual del proyecto. Se crea con "Nueva escena" y se vuelve con "Aplicar".
- Se pueden recorrer con el controlador: **escena anterior y siguiente**, un CC cada una.
- **Transición de escena:** cuánto tardan en apagarse las notas de la escena anterior; 120 ms al verla. Con 0 corta en el acto; con más, los pads y las notas sostenidas siguen sonando.
- El proyecto de ejemplo no tenía escenas, así que no se vio cómo se listan ni cuántos toques cuesta cambiar. La barra sugiere uno.

## Toque y pedal

### Curva de velocity

- Gráfico que se edita arrastrando puntos; dice mostrar cada nota que se toca.
- **Una curva por teclado**, para todos los proyectos, y una general para el resto.
- Curvas listas: extra ligera, ligera, normal, pesada, extra pesada y estable.
- Una curva para todas las teclas, o separadas para blancas y negras.
- **Ajuste guiado:** se toca, se dice si salió fuerte o débil y la curva se corrige. Otro asistente iguala las teclas negras.
- Aparte hay un rango mínimo y máximo por proyecto y por instrumento.

### Sustain Inteligente

Para tocar sin pedal; apagado de fábrica. Sostiene al soltar y suelta el acorde anterior al tocar uno nuevo. Opciones: separar bajo y acordes (división en C3), melodía limpia y soltar a los 4, 8 o 15 segundos, o nunca.

También hay "Invertir el pedal" para toda la app.

## Mapeo del controlador

Dos niveles: uno **predeterminado** para todo proyecto sin mapeo, y uno propio por proyecto, con uno solo activo. Se asigna moviendo el control o escribiendo el CC y el canal; canal vacío acepta cualquiera.

| Grupo | Qué se asigna |
|---|---|
| Master | Volumen, EQ, compresor, limitador |
| Escenas | Anterior, siguiente |
| Grabador | Grabar / detener |
| Instrumento | Volumen, armar, mute, preset, pan, EQ de 3 bandas, cutoff |

- **Faders que siguen el orden del mezclador:** al reordenar o añadir instrumentos no hay que asignar de nuevo.
- **Perillas que siguen el foco:** una perilla sirve para todos los instrumentos y mueve el último cuyo volumen se tocó.
- Se puede asignar una secuencia entera, o rellenar CC consecutivos.
- No se vio asignación para reverb, envolvente ni pánico.

## Conexiones MIDI

- USB y Bluetooth LE en tarjetas separadas, con su estado, y botones Actualizar y Desconectar.
- Para USB hay que **pulsar el dispositivo y esperar la confirmación**.
- La **guía de conexión** empieza por lo gratis: probar OTG directo y luego dejar "MIDI" como modo USB por defecto en las opciones de desarrollador. Tras "Del más simple al que requiere comprar algo", solo se vieron los pasos 1 y 2; puede haber más abajo.

## Ajustes

### Audio

| Ajuste | Opciones | Estaba en |
|---|---|---|
| Recomendados | Personalizado; gama baja, media o alta | Personalizado |
| Salida | Sistema, o un dispositivo concreto | Sistema |
| Servicio | AudioTrack, Oboe/AAudio, USB directo (experimental) | Oboe/AAudio |
| Frecuencia | Auto, 22 050 a 64 000 Hz; la lista seguía | Auto → 48 000 |
| Búfer | 64, 128, 256, 512, 1024, 2048, 4096; puede haber más | 128 |
| Polifonía | 32, 48, 64, 96, 128, 192, 256 | 256 |

Otros interruptores: compatibilidad USB MIDI (sí), salida más fuerte para PA con limitador a −1 dBFS (no), lectura anticipada de muestras (sí), **cargar solo los presets usados** (sí) y pantalla encendida (sí).

**Estado del audio que muestra:** servicio pedido y activo, ruta, frecuencia, búfer pedido y real, modo, datos de Oboe y cortes. Se puede exportar. En esta sesión:

- Búfer pedido 128, bloque 192, **real 768**. AAudio **compartido**, ráfaga 192, 1 corte, sin tocar.
- La pantalla dice "unos 4.0 ms de latencia de salida". Eso es **un solo bloque** de 192; el búfer real de 768 son 16 ms a 48 kHz. **No comparar ese 4.0 con otras apps.**

"Ejecutar prueba del dispositivo" existe y no se ejecutó.

### Las demás pestañas

- **Biblioteca:** agregar, buscar, ordenar y filtrar por uso (todos, en uso, sin uso); escuchar y quitar. Muestra qué proyectos usan cada archivo; quitarlo borra también esos instrumentos. **Puede leer los SF2 de una carpeta sin copiarlos.**
- **Proyecto:** abrir el último al iniciar; apagado.
- **Interfaz:** escala visual, faders estilo consola, orientación (horizontal, vertical, automática) e idioma (sistema, portugués, inglés, español).
- **Soporte:** reportar un error por correo y consejo del día.
- **Ajustes del instrumento** (menú del proyecto): pistas compactas, solo barras de volumen, **selección exclusiva** (armar uno desarma los demás) y reducción automática del master.

## Otras funciones

- **Metrónomo:** tempo, marcar tempo, 1 a 8 tiempos, volumen, clic apagable y **pulso visual en los bordes de la pantalla**.
- **Notas:** panel lateral para leer cifrados y señales mientras se toca. Ancho ajustable.
- **Teclado de prueba:** teclado completo con octavas y ancho de teclas. Avisa que desde la pantalla hay más retardo.
- **Drum Pads:** bancos de pads por instrumento.
- **Grabador** y **modo video**, desde el menú.

## Gratis y PRO

La app anuncia para PRO: proyectos ilimitados, más instrumentos, grabación sin límite y varios controladores. Precios mostrados: $ 3.000 al mes con 7 días de prueba, o $ 16.500 una vez. No se vieron los límites exactos de la versión gratis.

## Lo que se aprende para Live Keys

**A favor**

- El checklist antes de tocar: ya está en nuestro backlog y aquí hay una lista concreta.
- La transición de escena configurable responde a una decisión abierta de Live Keys.
- Ignorar CC11 y CC1 por instrumento, y aftertouch apagado de fábrica.
- Escena anterior y siguiente por CC: sirve para un pedal o un botón.
- Mostrar el búfer pedido junto al real, y los cortes.
- Exportar un proyecto desde su menú.
- Cargar solo los presets usados. Es una idea para la memoria, pero advierte que la primera nota puede tardar al cambiar de preset: en vivo es un costo.

**En contra**

- Sube el volumen del teléfono al 100 % sin preguntar. Con auriculares o un PA abierto es un riesgo.
- Publicidad de PRO en el inicio y botón de PRO en la pantalla de tocar.
- Sin pánico a la vista.
- Mucho control junto: once accesos arriba y controles chicos para usar en vivo.
- La latencia anunciada no refleja el búfer real.

## Sin visitar

| Qué | Por qué |
|---|---|
| Pasar a PRO y precios | Compra |
| Nueva escena, nuevo proyecto y nuevo banco de pads | Podían crear o guardar algo en el acto |
| Lista de escenas y su edición; modo performance de los pads | Requieren crear datos |
| Botón PADS de la pista, MUTE, ARM | Pueden cambiar el estado en el acto |
| Barra del grabador, modo video, ocultar paneles, encender metrónomo | Cambian el estado en el acto |
| Prueba del dispositivo | Puede cambiar los ajustes de audio |
| Exportar, importar, exportar diagnóstico, reportar error, elegir carpeta | Salen de la app o comparten |
| Ajuste guiado y teclas negras | Necesitan un teclado; podían cambiar la curva |
| Ordenar y escuchar de la biblioteca; escanear BLE | No se abrieron |
| Final de algunas listas: frecuencia, búfer, metrónomo y guía USB | Quedó por debajo de lo leído |
| Vertical | No se probó |

**Estado al terminar:** el proyecto de ejemplo conserva su fecha de actualización (03/12) y se ve igual. La app había subido el volumen multimedia de 10 a 15; se devolvió a 10.

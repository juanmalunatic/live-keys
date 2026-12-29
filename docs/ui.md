# Interfaz de directo

Fecha: 2026-12-29. Punto de partida del responsable; se puede refinar.

![Mockup v0](img/mockup-v0.png)

## Decidido

- Horizontal. Lo central es controlar el volumen y cambiar entre varios tonos o escenas **dentro de una misma canción**.
- Selector de canción arriba, tonos en botones grandes, volumen a la izquierda, y Editar, Probar y Config a la derecha.
- **El teclado en pantalla del mockup se reemplaza por el botón Probar**, que envía una nota con la escena actual. Responde rápido a "¿está saliendo audio con esta escena?".
- El volumen de la pantalla principal es siempre el global. El volumen relativo de cada tono se ajusta en Editar.
- Botones muy grandes: teléfonos chicos y uso en vivo. El refinamiento visual va al final.
- La fila inferior muestra siempre lo que se puede comprobar: CONEXIONES (teclado e interfaz, aunque no se toque), NOTAS (🎹 → 📱), SONIDO (📱 → 🎛️) y ENVIANDO A (📱 → 🔌).
- CONEXIONES distingue "no conectado" de "NO DISPONIBLE": está en el cable, pero otra app lo tomó o Android no lo reconoció. Android no informa cuál de las dos.
- ENVIANDO A no lleva color mientras solo informa: la app sabe a qué dispositivo manda el audio, no si se oye. Naranja: hay una salida mejor conectada. Rojo: se cortó, se perdió o Android no dio la pedida.
- La app pide una salida concreta (Config → Salida de audio). **Si se pierde, nunca va a otra:** muestra "SE PERDIÓ…", la espera y la reabre sola al volver, sin notas ni pedal colgados. Sirve la misma u otra del mismo tipo. Solo elegir otra en Config deja de esperarla. En automática, si suena por el altavoz y se conecta la interfaz, pasa a ella. Bluetooth no se elige por su retraso.
- Tonos y PÁNICO actúan al apoyar el dedo, no al levantarlo. Los botones no hacen el sonido de toque de Android, que saldría por la misma salida que la música.
- Config → Búfer de audio cambia la latencia sin cortar el sonido. Se guarda por equipo, no con las canciones. Los cortes aparecen en ENVIANDO A y la carga máxima del sinte en Detalle técnico.
- Con la app en segundo plano, un servicio de audio evita que Android la congele o la cierre.
- Config → Exportar e Importar canciones usan un archivo JSON sin el SF2. Importar reemplaza las canciones tras confirmar y no cambia el volumen global.

## Primera versión (2026-12-29)

![App mínima en el emulador](img/app-m0b.png)

Incluye las propuestas siguientes para poder evaluarlas en pantalla.

## Propuesto, sin confirmar

- Probar muestra si el sinte generó señal. No confirma la salida física de la interfaz ni el PA.
- Si la escena tiene splits, Probar toca una nota dentro del rango de cada parte.
- El tono activo se distingue claramente de los demás.
- El volumen se mueve arrastrando, no salta al tocar la barra.

## Por definir

- Cuántos tonos puede tener una canción y qué pasa si son más de cuatro.

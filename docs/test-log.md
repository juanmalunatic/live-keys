# Registro de pruebas

Formato en [roadmap.md](roadmap.md#formato-mínimo-del-registro-de-pruebas). Lo más reciente arriba.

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

- **Limitaciones:** la carga es el peor callback, no el promedio. Hubo 4 avisos de carga alta. Enviar notas por ADB arranca procesos en el teléfono y puede influir; la causa de los picos no está aislada. Falta que el responsable confirme cómo sonó.
- **Siguiente:** repetir con USB "MIDI" desde el PC, sin ADB de por medio, y comparar la carga máxima.

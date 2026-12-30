# Live Keys

Aplicación Android para interpretar SoundFonts (SF2) en vivo con un controlador MIDI, diseñada para ensayos y conciertos. El objetivo no es competir con una DAW ni crear un sintetizador desde cero: queremos un instrumento de escenario confiable, rápido, sencillo de operar y fácil de diagnosticar.

**Estado al 29 de diciembre de 2026:** app mínima funcionando en el emulador y en un Galaxy A35 con un banco real, por el altavoz. Sin pruebas con teclado ni interfaz físicos. Ver el [registro de pruebas](docs/test-log.md).

## Prioridades (en orden)

1. Confiabilidad: no perder notas, producir cortes ni dejar notas colgadas; recuperarse de fallas y mostrar qué tramo falló. Cada tramo debe ser comprobable.
2. Latencia baja y consistente en el hardware real.
3. Fidelidad de los SF2 y consumo razonable.
4. Operación en directo: escenas, cambios seguros, capas, splits, volúmenes y diagnóstico visible.
5. Portabilidad de bancos y configuraciones.

Ruta prevista: Android Views + Kotlin mínimo → Android MIDI/AMidi → C++17/NDK + FluidSynth → Oboe/AAudio. Cargar SF2 antes de tocar; separar configuración de escenas de los bancos.

## Documentación

- [Por qué existe](docs/why.md): problema, usuarios y prioridades.
- [Arquitectura comprobable y pruebas](docs/testing-architecture.md): núcleo independiente de Android, pruebas desatendidas y stream de audio propio.
- [Arquitectura v0.1 (18/11/2026)](docs/architecture-v0.1.md): especificación original conservada como referencia histórica.
- [Decisiones y estado actual](docs/decisions-and-status.md): investigaciones de apps existentes, antecedentes y relación con el banco KehoeKeys.
- [Diagnóstico de escenario](docs/stage-diagnostics.md): requisito incorporado tras una falla real de salida de audio; delimita lo que la app puede y no puede comprobar.
- [Interfaz de directo](docs/ui.md): mockup inicial y decisiones de pantalla.
- [Expresividad y efectos](docs/expression.md): lista de deseos, orden y qué mirar en otras apps.
- [Comparación con SF2-4You, MIDILIVE y Synth Module](docs/app-survey.md): qué copiar, mejorar o descartar. Detalle: [SF2-4You](docs/reference-sf2-4you.md), [MIDILIVE](docs/reference-midilive.md) y [Synth Module](docs/reference-synth-module.md).
- [Backlog priorizado](docs/roadmap.md): qué sigue, por qué y cuándo se da por listo.
- [AGENTS.md](AGENTS.md): reglas para agentes de código y metodología de auditoría.

## Próxima tarea

Ver "Retomar aquí" en el [backlog](docs/roadmap.md). Abrir la app: `tools/run.ps1`. Pruebas: `tools/test.ps1`. La app se escribe desde cero; no se parte de otra aplicación.

Los SoundFonts personales, muestras, grabaciones, credenciales y binarios de terceros sin derechos de redistribución no forman parte de este repositorio. El banco KehoeKeys v1 se mantiene en su flujo de autoría separado. No se ha elegido licencia para el código propio; revisar licencias de dependencias y avisos antes de incorporar código externo o distribuir una APK.

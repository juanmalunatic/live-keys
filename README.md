# Live Keys

Aplicación Android para interpretar SoundFonts (SF2) en vivo con un controlador MIDI, diseñada para ensayos y conciertos. El objetivo no es competir con una DAW ni crear un sintetizador desde cero: queremos un instrumento de escenario confiable, rápido, sencillo de operar y fácil de diagnosticar.

**Estado al 27 de diciembre de 2026:** especificación y arquitectura recuperadas; implementación de Live Keys pendiente. Este repositorio arranca con documentación, no con una APK ni con pruebas de funcionamiento propias.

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
- [Roadmap y criterios de aceptación](docs/roadmap.md): trabajo incremental, primera APK y protocolo de pruebas.
- [AGENTS.md](AGENTS.md): reglas para agentes de código y metodología de auditoría.

## Próxima tarea

M0a del [roadmap](docs/roadmap.md): preparar el entorno en Windows y construir el núcleo propio mínimo con FluidSynth, probado sin teléfono. La app se escribe desde cero; no se parte de otra aplicación.

Los SoundFonts personales, muestras, grabaciones, credenciales y binarios de terceros sin derechos de redistribución no forman parte de este repositorio. El banco KehoeKeys v1 se mantiene en su flujo de autoría separado. No se ha elegido licencia para el código propio; revisar licencias de dependencias y avisos antes de incorporar código externo o distribuir una APK.

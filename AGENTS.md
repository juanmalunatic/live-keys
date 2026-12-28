# Instrucciones para agentes de Live Keys

## Entrada al proyecto

Leer README.md, docs/why.md, docs/testing-architecture.md, docs/architecture-v0.1.md, docs/decisions-and-status.md, docs/stage-diagnostics.md y docs/roadmap.md. La arquitectura v0.1 es el original del 18/11/2026; los requisitos posteriores y el estado quedan en los otros documentos. Ante contradicción explícita, conservar el original y registrar la decisión nueva con fecha y evidencia.

## Método

- Distinción de roles: el agente auditor analiza evidencia, define el experimento mínimo, revisa cambios de forma adversarial y criterios; el agente coder ejecuta cambios concretos y registra resultados. Un mismo agente puede cumplir ambos roles secuencialmente, sin dar por validado lo que solo implementó.
- Antes de cambiar código: identificar hito, evidencia, archivo afectado y prueba. Cambios pequeños, reproducibles, sin rediseño especulativo.
- No afirmar latencia, estabilidad, soporte MIDI, negociación de audio, calidad ni rendimiento sin distinguir hipótesis, documentación y prueba real. Registrar entorno (teléfono, Android, controlador, ruta de audio, dependencias, SF2 autorizado) y resultado.
- Compilar/probar antes de añadir features. No avanzar de la primera APK a escenas/UI avanzada sin registrar la baseline o una limitación explícita que impida medirla.
- No bloquear, hacer I/O, asignar memoria dinámicamente, hacer logging ni llamar a JNI en el callback de audio. No introducir colas, locks, frameworks o capas extra sin evidencia de necesidad.
- Evitar cambios simultáneos de parámetros de rendimiento. Registrar condiciones y resultados antes/después.
- Tratar desconexiones, sustain, Note Off y cambios de programa como pruebas esenciales. Una señal interna no prueba la salida analógica ni el sonido por PA.
- La interfaz deberá ser propia y orientada a directo; las aplicaciones existentes son referencias de funcionalidad, no diseños a copiar.
- Revisar licencias de dependencias, atribución y redistribución antes de copiar código/binarios. No añadir bancos privados, muestras o grabaciones de terceros.
- Documentar cómo reproducir compilación, instalación y pruebas. Al terminar una sesión, actualizar el estado y siguiente acción en los documentos pertinentes; dejar cambios versionados.
- No reportar una prueba ejecutada si no se ejecutó. Si falta hardware, separar lo que sí puede hacerse de la validación física pendiente.

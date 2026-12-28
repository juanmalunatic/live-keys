# Por qué existe Live Keys

Fecha: 2026-12-27. Fuente: decisiones del músico responsable y contexto de planeación recuperado.

## El problema

El 03/12/2026, en una presentación, se perdió la señal usando SF2-4You y fue imposible averiguar en vivo dónde. La causa raíz no se conoce y no se atribuye a la app. El problema que resolvemos es que **ninguna parte del sistema permitía saber qué tramo había fallado**.

## Qué debe hacer mejor, en orden

1. **Confiabilidad (crucial).** No fallar; si algo falla, recuperarse solo cuando sea posible y mostrar de inmediato qué tramo se perdió. Cada tramo debe poder comprobarse por separado.
2. **Cambio de escena con un toque.** Botones grandes y renombrables. MIDILIVE exigía demasiados pasos.
3. **Exportar e importar la configuración.** En SF2-4You no se encontró cómo hacerlo; 14 escenas se configuraron automatizando la interfaz por ADB.

Latencia baja y fidelidad son condiciones para usarla en vivo. No hay evidencia de que las apps existentes fallen en eso, así que no son la justificación del proyecto.

## Para quién

Dos músicos de una misma banda, en ensayos y conciertos. No hay objetivo de publicarla para un mercado general.

## Por qué código propio

Decisión del 2026-12-27: la aplicación se escribe desde cero. No se parte de StageKeysLive, Android MIDI Synth ni otra app de terceros, porque en un concierto necesitamos entender y poder probar cada tramo. Sí se usan bibliotecas consolidadas: FluidSynth (síntesis) y Oboe (audio). Reescribirlas reduciría la confiabilidad.

## Cuándo reconsiderar (propuesta, sin confirmar)

Si, tras corregir los cuellos de botella medidos, el prototipo sigue teniendo más cortes o más latencia que SF2-4You con el mismo equipo.

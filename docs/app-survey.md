# Recorrido automático de SF2-4You y MIDILIVE

Plan del 2026-12-29; sin ejecutar. El responsable pidió que lo haga el agente y que cubra **todas** las pantallas.

Paquetes en el A35: `com.darwinsalinas.sf24you` y `com.app.midilive`.

## Objetivo

Saber qué funciones tienen, cómo se llega a ellas y qué conviene copiar, mejorar o descartar. Son referencias de funcionalidad, no diseños a copiar. Las preguntas sobre controles y efectos están en [expression.md](expression.md).

## Cómo

1. Con el teléfono libre, desbloqueado y conectado, abrir cada app y comprobar si `uiautomator dump` lee sus textos y botones.
2. Si los lee: un script en el PC recorre la app solo. En cada pantalla guarda textos, botones y el camino para llegar, reconoce las repetidas, desplaza las listas y vuelve atrás. Lleva la cuenta de lo que falta y puede continuar si se interrumpe.
3. Si no los lee (interfaz dibujada, juego, WebView): captura de cada pantalla nueva, sin repetidas, y recorrido guiado mirando solo esas.
4. Al final, el script entrega un resumen corto. El agente lee el resumen, no los volcados completos.
5. Comprobar la cobertura: listar lo que no se abrió y por qué. No decir "todas" si quedó algo fuera.

Primero una app completa y después la otra. Empezar por SF2-4You.

## Reglas

- **No perder nada del responsable.** SF2-4You tiene 14 escenas configuradas y no se encontró cómo exportarlas. Antes de recorrerla, anotar su configuración para poder comparar al final.
- No pulsar borrar, restablecer, guardar, sobrescribir, renombrar, comprar, suscribirse, iniciar sesión, compartir ni enviar. Esas pantallas se anotan y se cancelan. Ante un botón sin texto o dudoso, no pulsarlo y listarlo.
- Tocar un control puede cambiar un valor en el acto: registrar deslizadores e interruptores sin moverlos. Si hace falta moverlos, preguntar antes.
- No salir de la app: si se abre otra (navegador, tienda, archivos, permisos), volver atrás y anotarlo. No aceptar permisos.
- No desinstalar, borrar datos ni actualizar las apps.
- Volcados y capturas, fuera del repo, que es público: pueden incluir nombres del banco, canciones o cuentas. Al repo va solo la tabla, sin capturas ni datos privados.
- Cerrar Live Keys antes, para que no compita por el audio ni el MIDI.

## Resultado

Una tabla en este documento: función · SF2-4You · MIDILIVE · toques para llegar · Live Keys (ya está, copiar, mejorar, descartar). Más el búfer y la latencia que muestre cada una.

*Listo cuando:* están las dos apps, la lista de lo no visitado y la configuración de SF2-4You igual que al empezar.

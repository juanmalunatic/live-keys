package com.livekeys.app

/**
 * Qué mostrar sobre la salida. En reposo solo informa a dónde se envía el audio; alerta si
 * se corta o si se pierde una interfaz USB que se estaba usando.
 */
class OutputMonitor {
    enum class Alert { NONE, STOPPED, USB_LOST }
    class View(val title: String, val detail: String, val alert: Alert)

    private var usbInUse: String? = null

    fun update(advancing: Boolean, output: Session.Output): View {
        if (!advancing) return View("SIN SALIDA", "Toca para reiniciar", Alert.STOPPED)
        if (output.kind == Session.Output.Kind.USB) usbInUse = output.name
        val lost = usbInUse?.takeIf { output.kind != Session.Output.Kind.USB }
        return if (lost != null) View("SE PERDIÓ $lost", "Ahora: ${output.name}. Toca para reintentar", Alert.USB_LOST)
        else View("ENVIANDO A", output.name, Alert.NONE)
    }

    /** El músico vio que se perdió la interfaz: se deja de alertar hasta que vuelva a usarse. */
    fun acknowledge() { usbInUse = null }
}

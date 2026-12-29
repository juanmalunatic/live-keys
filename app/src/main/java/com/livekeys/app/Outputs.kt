package com.livekeys.app

/** Un lugar por donde Android puede sacar el audio. */
data class Output(val name: String, val kind: Kind, val id: Int = 0) {
    enum class Kind { USB, WIRED, SPEAKER, OTHER, UNKNOWN }
}

enum class OutputChoice(val label: String, val short: String, private vararg val kinds: Output.Kind) {
    AUTO("Automática: USB, si no jack, si no altavoz", "una salida", Output.Kind.USB, Output.Kind.WIRED, Output.Kind.SPEAKER),
    USB("Solo interfaz USB", "interfaz USB", Output.Kind.USB),
    WIRED("Solo jack de auriculares", "jack", Output.Kind.WIRED),
    SPEAKER("Solo altavoz del teléfono", "altavoz", Output.Kind.SPEAKER);

    /**
     * Null si no hay nada conectado que sirva. Nunca elige Bluetooth, por su retraso.
     * Si se perdió una salida solo sirve ella, u otra del mismo tipo: nunca se va a otro lado.
     */
    fun pick(available: List<Output>, lost: Output? = null) =
        if (lost != null) available.filter { it.kind == lost.kind }.let { same -> same.find { it.name == lost.name } ?: same.firstOrNull() }
        else kinds.firstNotNullOfOrNull { kind -> available.find { it.kind == kind } }
}

/** Qué mostrar sobre la salida. En reposo solo informa; se colorea si hay algo que hacer. */
class OutputView(val title: String, val detail: String, val alert: Alert) {
    enum class Alert { NONE, BETTER_AVAILABLE, WRONG, STOPPED }

    companion object {
        /**
         * @param current por dónde dice Android que sale; @param requested lo que se le pidió;
         * @param best lo que se usaría al reiniciar; @param lost lo que se desconectó y se está esperando.
         */
        fun of(advancing: Boolean, current: Output, requested: Output?, best: Output?, lost: Output?, choice: OutputChoice) = when {
            !advancing && lost != null && best == null ->
                OutputView("SE PERDIÓ ${lost.name}", "Reconéctala: vuelve sola", Alert.STOPPED)
            !advancing && lost != null -> OutputView("VOLVIÓ ${best!!.name}", "Reabriendo…", Alert.STOPPED)
            !advancing && best == null -> OutputView("SIN SALIDA", "Esperando: ${choice.short}", Alert.STOPPED)
            !advancing -> OutputView("SIN SALIDA", "Toca para reiniciar", Alert.STOPPED)
            requested != null && requested.id != current.id ->
                OutputView("SALE POR ${current.name}", "Se pidió ${requested.name}. Toca para reintentar", Alert.WRONG)
            best != null && best.id != current.id ->
                OutputView("ENVIANDO A ${current.name}", "Toca para usar: ${best.name}", Alert.BETTER_AVAILABLE)
            else -> OutputView("ENVIANDO A", current.name, Alert.NONE)
        }
    }
}

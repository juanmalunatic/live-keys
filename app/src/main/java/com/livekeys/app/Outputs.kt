package com.livekeys.app

/** Un lugar por donde Android puede sacar el audio. */
data class Output(val name: String, val kind: Kind, val id: Int = 0) {
    enum class Kind { USB, WIRED, SPEAKER, OTHER, UNKNOWN }
}

enum class OutputChoice(val label: String, private vararg val kinds: Output.Kind) {
    AUTO("Automática: USB, si no jack, si no altavoz", Output.Kind.USB, Output.Kind.WIRED, Output.Kind.SPEAKER),
    USB("Solo interfaz USB", Output.Kind.USB),
    WIRED("Solo jack de auriculares", Output.Kind.WIRED),
    SPEAKER("Solo altavoz del teléfono", Output.Kind.SPEAKER);

    /** Null si no hay nada conectado que sirva. Nunca elige Bluetooth, por su retraso. */
    fun pick(available: List<Output>) = kinds.firstNotNullOfOrNull { kind -> available.find { it.kind == kind } }
}

/** Qué mostrar sobre la salida. En reposo solo informa; se colorea si hay algo que hacer. */
class OutputView(val title: String, val detail: String, val alert: Alert) {
    enum class Alert { NONE, BETTER_AVAILABLE, WRONG, STOPPED }

    companion object {
        /**
         * @param current por dónde dice Android que sale; @param requested lo que se le pidió;
         * @param best lo que se usaría al reiniciar; @param lost lo que se desconectó mientras se usaba.
         */
        fun of(advancing: Boolean, current: Output, requested: Output?, best: Output?, lost: String?) = when {
            !advancing -> OutputView(
                if (lost != null) "SE PERDIÓ $lost" else "SIN SALIDA",
                if (best != null) "Toca para usar: ${best.name}" else "Conecta la salida elegida", Alert.STOPPED)
            requested != null && requested.id != current.id ->
                OutputView("SALE POR ${current.name}", "Se pidió ${requested.name}. Toca para reintentar", Alert.WRONG)
            best != null && best.id != current.id ->
                OutputView("ENVIANDO A ${current.name}", "Toca para usar: ${best.name}", Alert.BETTER_AVAILABLE)
            else -> OutputView("ENVIANDO A", current.name, Alert.NONE)
        }
    }
}

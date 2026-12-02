package io.github.nakulov.standards.action

/**
 * Итог решения команды: отказ или действия. Сбой (код 2) решением не бывает — его бросают адаптеры.
 */
sealed interface Decision {

    /** Процесс не пускает — код 1; [text] — одна строка «что не так — что делать». */
    data class Refused(
        val text: String,
    ) : Decision

    /** [actions] выполняются по порядку; [notes] — сообщения без действия, например «статус остаётся». */
    data class Proceed(
        val actions: List<Action>,
        val notes: List<String> = emptyList(),
    ) : Decision
}

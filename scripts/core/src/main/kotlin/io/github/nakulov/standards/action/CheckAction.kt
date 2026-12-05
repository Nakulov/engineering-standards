package io.github.nakulov.standards.action

/** Действия области проверок: команды проекта перед публикацией. Выполняет `CheckActionHandler` в `:adapters`. */
sealed interface CheckAction : Action {

    /** Запустить [command] через `sh -c`; не прошла — отказ обработчика (код 1), следующие действия не выполняются. */
    data class RunCheck(
        val command: String,
    ) : CheckAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "запустить проверку «$command»"
        }

        override fun report(): String {
            return "проверка «$command» — прошла"
        }
    }
}

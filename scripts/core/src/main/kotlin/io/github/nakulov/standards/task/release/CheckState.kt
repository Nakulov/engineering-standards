package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision

private const val SUBJECT = "проверка check на последнем коммите origin/dev"

/** Итог последнего запуска обязательной проверки `check` на коммите: выпуск — только с [SUCCESS]. */
enum class CheckState(
    private val problem: String?,
) {
    SUCCESS(problem = null),
    PENDING(problem = "ещё идёт — дождитесь и повторите"),
    FAILED(problem = "не прошла — почините dev"),
    MISSING(problem = "не запускалась — запустите workflow «Проверка» на dev"),
    ;

    /** Отказ выпуска при этом итоге; [SUCCESS] — `null`. */
    fun findRefusal(): Decision.Refused? {
        val text = problem ?: return null
        return Decision.Refused(text = "$SUBJECT $text")
    }
}

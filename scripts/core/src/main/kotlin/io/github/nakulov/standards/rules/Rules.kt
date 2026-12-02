package io.github.nakulov.standards.rules

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.Workspace

typealias RefusalSupplier = () -> Decision.Refused?

private const val UNCOMMITTED = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"

/**
 * Общие правила команд `task`: правило — условие над куском фактов и текст отказа; нарушено — отказ, иначе `null`.
 * Часть текста, которая у команд разная, — параметром `hint`.
 */
object Rules {

    /** Первый отказ из [checks] по порядку; правила после него не проверяются — зависимые отказы не шумят. */
    fun findFirstRefusal(vararg checks: RefusalSupplier): Decision.Refused? {
        return checks.firstNotNullOfOrNull { check -> check() }
    }

    fun findUncommittedRefusal(workspace: Workspace): Decision.Refused? {
        if (workspace.isClean) return null
        return Decision.Refused(text = UNCOMMITTED)
    }
}

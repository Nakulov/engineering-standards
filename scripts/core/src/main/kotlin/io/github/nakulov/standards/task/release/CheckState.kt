package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision

private const val SUBJECT = "проверка check на последнем коммите origin/dev"

/** Итог последнего запуска обязательной проверки `check` на коммите: выпуск — только с [SUCCESS]. */
sealed interface CheckState {

    /** Отказ выпуска при этом итоге; [SUCCESS] — `null`. */
    fun findRefusal(): Decision.Refused?

    data object SUCCESS : CheckState {

        override fun findRefusal(): Decision.Refused? = null
    }

    data object PENDING : CheckState {

        override fun findRefusal(): Decision.Refused? =
            Decision.Refused(text = "$SUBJECT ещё идёт — дождитесь и повторите")
    }

    data object FAILED : CheckState {

        override fun findRefusal(): Decision.Refused? = Decision.Refused(text = "$SUBJECT не прошла — почините dev")
    }

    data object MISSING : CheckState {

        override fun findRefusal(): Decision.Refused? =
            Decision.Refused(text = "$SUBJECT не запускалась — запустите workflow «Проверка» на dev")
    }
}

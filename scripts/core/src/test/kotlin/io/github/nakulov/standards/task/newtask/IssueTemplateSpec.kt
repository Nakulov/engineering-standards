package io.github.nakulov.standards.task.newtask

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class IssueTemplateSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "шаблон: ${case.arg1}" },
        case(
            arg1 = "метка типа",
            arg2 = TASK_TEMPLATE_TEXT,
            arg3 = TASK_LABEL,
        ),
        case(
            arg1 = "метка типа не первая",
            arg2 = TWO_LABELS_TEMPLATE_TEXT,
            arg3 = TASK_LABEL,
        ),
        case(
            arg1 = "только чужая метка",
            arg2 = FOREIGN_LABEL_TEMPLATE_TEXT,
            arg3 = null,
        ),
        case(
            arg1 = "метка после заголовка",
            arg2 = LATE_LABEL_TEMPLATE_TEXT,
            arg3 = null,
        ),
        case(
            arg1 = "нет заголовка",
            arg2 = NO_HEADER_TEMPLATE_TEXT,
            arg3 = null,
        ),
    ) { _, text, expected ->
        shouldReturnTest(expected) {
            IssueTemplate.findTypeLabel(text)
        }
    }
})

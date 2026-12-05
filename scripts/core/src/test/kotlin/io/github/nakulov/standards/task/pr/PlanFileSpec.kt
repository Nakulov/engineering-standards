package io.github.nakulov.standards.task.pr

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class PlanFileSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "план ветки: ${case.arg1}" },
        case(arg1 = "plans/pr-core.md", arg2 = true),
        case(arg1 = "plans/done/pr-core.md", arg2 = false),
        case(arg1 = "plans/journal/groom-208.md", arg2 = false),
        case(arg1 = "plans/notes.txt", arg2 = false),
        case(arg1 = "docs/plans.md", arg2 = false),
    ) { path, expected ->
        shouldReturnTest(expected) {
            PlanFile.isPlanPath(path)
        }
    }

    withGivens(
        nameFn = { case -> "заголовок плана: ${case.arg1}" },
        case(
            arg1 = PlanFile(path = "plans/pr-core.md", text = "# task pr работает по схеме ядра \n\n**Цель:** …\n"),
            arg2 = "task pr работает по схеме ядра",
        ),
        case(arg1 = PlanFile(path = "plans/notes.md", text = "Заметки без заголовка\n"), arg2 = "notes"),
        case(arg1 = PlanFile(path = "plans/notes.md"), arg2 = "notes"),
    ) { plan, expected ->
        shouldReturnTest(expected) {
            plan.findTitle()
        }
    }
})

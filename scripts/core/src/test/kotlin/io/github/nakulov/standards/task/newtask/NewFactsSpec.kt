package io.github.nakulov.standards.task.newtask

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class NewFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "new: ${case.arg1}" },
        case(
            arg1 = "задача без связей",
            arg2 = makeCollectedNewFacts(),
            arg3 = makeNewRequest(),
            arg4 = makeNewDecision(),
        ),
        case(
            arg1 = "подзадача с блокером",
            arg2 = makeCollectedNewFacts(),
            arg3 = makeLinkedNewRequest(),
            arg4 = makeLinkedNewDecision(),
        ),
        case(
            arg1 = "нет шаблона типа",
            arg2 = makeNoTemplateNewFacts(),
            arg3 = makeNewRequest(),
            arg4 = makeNewRefusal(NEW_UNKNOWN_TYPE_REFUSAL),
        ),
        case(
            arg1 = "шаблонов нет совсем",
            arg2 = makeNoTypesNewFacts(),
            arg3 = makeNewRequest(),
            arg4 = makeNewRefusal(NEW_NO_TYPES_REFUSAL),
        ),
        case(
            arg1 = "шаблон без метки типа",
            arg2 = makeNoLabelNewFacts(),
            arg3 = makeNewRequest(),
            arg4 = makeNewRefusal(NEW_NO_LABEL_REFUSAL),
        ),
        case(
            arg1 = "нет файла тела",
            arg2 = makeNoBodyNewFacts(),
            arg3 = makeNewRequest(),
            arg4 = makeNewRefusal(NEW_NO_BODY_REFUSAL),
        ),
    ) { _, facts, request, expected ->
        shouldReturnTest(expected) {
            facts.decideNew(request)
        }
    }
})

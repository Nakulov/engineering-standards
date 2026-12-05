package io.github.nakulov.standards.task.plan

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.fact.Sync
import io.kotest.core.spec.style.BehaviorSpec

class PlanFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "план: ${case.arg1}" },
        case(
            arg1 = "плана нет",
            arg2 = makeNoPlanFacts(),
            arg3 = makePlanRefusal(PLAN_NO_PLAN_TEXT),
        ),
        case(
            arg1 = "без заголовка",
            arg2 = makeUntitledPlanFacts(),
            arg3 = makePlanRefusal(PLAN_NO_TITLE_TEXT),
        ),
        case(
            arg1 = "нет файла частей",
            arg2 = makeNoPartsFacts(),
            arg3 = makePlanRefusal(PLAN_NO_PARTS_TEXT),
        ),
        case(
            arg1 = "задача закрыта",
            arg2 = makeClosedPlanFacts(),
            arg3 = makePlanRefusal(PLAN_CLOSED_TEXT),
        ),
        case(
            arg1 = "эпик",
            arg2 = makeEpicPlanFacts(),
            arg3 = makePlanRefusal(PLAN_EPIC_TEXT),
        ),
        case(
            arg1 = "ветка открыта в копии",
            arg2 = makeOpenedPlanFacts(),
            arg3 = makePlanRefusal(PLAN_OPENED_TEXT),
        ),
        case(
            arg1 = "локальная не отправлена",
            arg2 = makeNotPushedPlanFacts(),
            arg3 = makePlanRefusal(PLAN_NOT_PUSHED_TEXT),
        ),
        case(
            arg1 = "локальная впереди",
            arg2 = makeSyncPlanFacts(Sync.AHEAD),
            arg3 = makePlanRefusal(PLAN_AHEAD_TEXT),
        ),
        case(
            arg1 = "локальная разошлась",
            arg2 = makeSyncPlanFacts(Sync.DIVERGED),
            arg3 = makePlanRefusal(PLAN_DIVERGED_TEXT),
        ),
        case(
            arg1 = "раздела нет в теле",
            arg2 = makeUnknownSectionPlanFacts(),
            arg3 = makePlanRefusal(ISSUE_PARTS_UNKNOWN_MESSAGE),
        ),
        case(
            arg1 = "нет плана и задача закрыта",
            arg2 = makeNoPlanClosedFacts(),
            arg3 = makePlanRefusal(PLAN_NO_PLAN_TEXT),
        ),
        case(
            arg1 = "задача закрыта и ветка открыта в копии",
            arg2 = makeClosedOpenedPlanFacts(),
            arg3 = makePlanRefusal(PLAN_CLOSED_TEXT),
        ),
        case(
            arg1 = "ветка только в origin",
            arg2 = makeRemoteOnlyPlanFacts(),
            arg3 = makeRemoteOnlyPlanDecision(),
        ),
        case(
            arg1 = "ветки нет, задача в Backlog",
            arg2 = makeNewPlanFacts(),
            arg3 = makeNewPlanDecision(),
        ),
        case(
            arg1 = "локальная отстала, задача в Groomed",
            arg2 = makeBehindGroomedPlanFacts(),
            arg3 = makeUpdatedPlanDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decidePlan(makePlanRequest())
        }
    }
})

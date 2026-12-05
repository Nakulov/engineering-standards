package io.github.nakulov.standards.rules

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.Sync
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.confirmVerified
import io.mockk.mockk

class RulesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    shouldReturnTest(expected = Decision.Refused(text = FIRST_REFUSAL)) {
        Rules.findFirstRefusal(
            { null },
            { Decision.Refused(text = FIRST_REFUSAL) },
            { Decision.Refused(text = "второй") },
        )
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "все правила пройдены — null")) {
        Rules.findFirstRefusal({ null }, { null })
    }

    given(name = "первое правило отказало") {
        val later = mockk<RefusalSupplier>()
        `when` {
            Rules.findFirstRefusal({ Decision.Refused(text = FIRST_REFUSAL) }, later)
            then {
                confirmVerified(later)
            }
        }
    }

    withGivens(
        nameFn = { case -> "изменения: ${case.arg2.changes}" },
        case(
            arg1 = Decision.Refused(text = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"),
            arg2 = makeDirtyWorkspace(),
        ),
        case(arg1 = null, arg2 = makeCleanWorkspace()),
    ) { expected, workspace ->
        shouldReturnTest(expected) {
            Rules.findUncommittedRefusal(workspace)
        }
    }

    withGivens(
        nameFn = { case -> "задача открыта: ${case.arg2.isOpen}" },
        case(arg1 = Decision.Refused(text = "#163 закрыта"), arg2 = makeClosedTask()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findClosedRefusal(task)
        }
    }

    withGivens(
        nameFn = { case -> "эпик: ${case.arg2.isEpic}" },
        case(arg1 = Decision.Refused(text = "#163 — эпик: план — на подзадачу"), arg2 = makeEpic()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findEpicRefusal(task, hint = "план — на подзадачу")
        }
    }

    withGivens(
        nameFn = { case -> "положение ветки относительно origin: ${case.arg2.sync}" },
        case(
            arg1 = Decision.Refused(
                text = "локальная task/163-core-library расходится с origin/task/163-core-library — сведите вручную",
            ),
            arg2 = makeBranch(Sync.DIVERGED),
        ),
        case(arg1 = null, arg2 = makeBranch(Sync.SAME)),
        case(arg1 = null, arg2 = makeBranch(Sync.AHEAD)),
        case(arg1 = null, arg2 = makeBranch(Sync.BEHIND)),
        case(arg1 = null, arg2 = makeRemoteOnlyBranch()),
    ) { expected, branch ->
        shouldReturnTest(expected) {
            Rules.findDivergedRefusal(branch)
        }
    }

    withGivens(
        nameFn = { case -> "нет PR — PR ветки: ${case.arg2}" },
        case(arg1 = Decision.Refused(text = "у ветки task/163-core-library нет PR — сначала task pr"), arg2 = null),
        case(arg1 = null, arg2 = makeOpenPullRequest()),
    ) { expected, pullRequest ->
        shouldReturnTest(expected) {
            Rules.findMissingPullRequestRefusal(
                BRANCH,
                pullRequest,
                hint = "сначала task pr",
            )
        }
    }

    withGivens(
        nameFn = { case -> "уже слит — PR ветки: ${case.arg2}" },
        case(arg1 = Decision.Refused(text = "PR #200 уже слит — task done"), arg2 = makeMergedPullRequest()),
        case(arg1 = null, arg2 = makeOpenPullRequest()),
        case(arg1 = null, arg2 = null),
    ) { expected, pullRequest ->
        shouldReturnTest(expected) {
            Rules.findMergedPullRequestRefusal(pullRequest)
        }
    }

    withGivens(
        nameFn = { case -> "PR для task done: ${case.arg2}" },
        case(arg1 = Decision.Refused(text = "PR #200 не слит — сначала слияние"), arg2 = makeOpenPullRequest()),
        case(arg1 = null, arg2 = makeMergedPullRequest()),
        case(arg1 = null, arg2 = null),
    ) { expected, pullRequest ->
        shouldReturnTest(expected) {
            Rules.findNotMergedPullRequestRefusal(pullRequest)
        }
    }

    withGivens(
        nameFn = { case -> "текущая ветка: «${case.arg2.currentBranch}»" },
        case(
            arg1 = Decision.Refused(text = "dev — не ветка задачи: task pr запускается из task/<N>-…"),
            arg2 = makeDevWorkspace(),
        ),
        case(
            arg1 = Decision.Refused(text = "HEAD отсоединён — не ветка задачи: task pr запускается из task/<N>-…"),
            arg2 = makeDetachedWorkspace(),
        ),
        case(arg1 = null, arg2 = makeCleanWorkspace()),
    ) { expected, workspace ->
        shouldReturnTest(expected) {
            Rules.findNotTaskBranchRefusal(workspace, hint = PR_HINT)
        }
    }
})

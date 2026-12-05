package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class BranchActionSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = makeTaskBranchCreate(), arg2 = TASK_BRANCH_CREATE_DESCRIPTION),
        case(arg1 = makeCopyBranchCreate(), arg2 = TASK_BRANCH_CREATE_COPY_DESCRIPTION),
        case(arg1 = makeTaskBranchSwitch(), arg2 = TASK_BRANCH_SWITCH_DESCRIPTION),
        case(arg1 = makeTaskFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_DESCRIPTION),
        case(arg1 = makeCopyFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_COPY_DESCRIPTION),
        case(arg1 = makeTaskCopyAdd(), arg2 = TASK_BRANCH_ADD_COPY_DESCRIPTION),
        case(arg1 = makeTaskCopySwitch(), arg2 = TASK_BRANCH_SWITCH_COPY_DESCRIPTION),
        case(arg1 = makeTaskBaseSet(), arg2 = TASK_BRANCH_SET_BASE_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = makeTaskBranchCreate(), arg2 = TASK_BRANCH_CREATE_REPORT),
        case(arg1 = makeCopyBranchCreate(), arg2 = TASK_BRANCH_CREATE_COPY_REPORT),
        case(arg1 = makeTaskBranchSwitch(), arg2 = TASK_BRANCH_SWITCH_REPORT),
        case(arg1 = makeTaskFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_REPORT),
        case(arg1 = makeCopyFastForward(), arg2 = TASK_BRANCH_FAST_FORWARD_COPY_REPORT),
        case(arg1 = makeTaskCopyAdd(), arg2 = TASK_BRANCH_ADD_COPY_REPORT),
        case(arg1 = makeTaskCopySwitch(), arg2 = TASK_BRANCH_SWITCH_COPY_REPORT),
        case(arg1 = makeTaskBaseSet(), arg2 = TASK_BRANCH_SET_BASE_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = makeTaskBranchCreate(), arg2 = false),
        case(arg1 = makeTaskBranchSwitch(), arg2 = false),
        case(arg1 = makeTaskFastForward(), arg2 = false),
        case(arg1 = makeTaskCopyAdd(), arg2 = false),
        case(arg1 = makeTaskCopySwitch(), arg2 = false),
        case(arg1 = makeTaskBaseSet(), arg2 = false),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }
})

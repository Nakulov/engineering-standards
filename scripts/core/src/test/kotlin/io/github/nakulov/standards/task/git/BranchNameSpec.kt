package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class BranchNameSpec : BehaviorSpec({
    withGivens(
        nameFn = { given -> "ветка ${given.arg1}" },
        case(arg1 = TASK_BRANCH, arg2 = false),
        case(arg1 = LONG_BRANCH, arg2 = true),
    ) { expected, long ->
        shouldReturnTest(expected) {
            BranchName.of(issue = 13, slug = "task-scripts", long = long).toString()
        }
    }

    withGivens(
        nameFn = { given -> "slug «${given.arg2}»" },
        case(arg1 = BAD_SLUG_MESSAGE, arg2 = "Скрипты"),
        case(arg1 = makeLongSlugMessage(), arg2 = LONG_SLUG),
    ) { message, slug ->
        shouldThrowWithMessageTest<TaskError.Failure>(message) {
            BranchName.of(issue = 13, slug = slug, long = false)
        }
    }

    withGivens(
        nameFn = { given -> "ветка ${given.arg2}" },
        case(arg1 = makeTaskBranch(), arg2 = "task/13-task-scripts"),
        case(arg1 = makeLongBranch(), arg2 = "long/13-task-scripts"),
        case(arg1 = null, arg2 = "dev"),
        case(arg1 = null, arg2 = "feature/13-x"),
    ) { expected, branch ->
        shouldReturnTest(expected) { BranchName.parse(branch = branch) }
    }
})

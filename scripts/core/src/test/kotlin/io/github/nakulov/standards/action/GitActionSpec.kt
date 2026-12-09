package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class GitActionSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = GIT_ACTION_COMMIT_DESCRIPTION),
        case(arg1 = makeDevPush(), arg2 = GIT_ACTION_PUSH_DESCRIPTION),
        case(arg1 = makeGroomedPlanSave(), arg2 = GIT_ACTION_PLAN_DESCRIPTION),
        case(arg1 = makePrCoreArchive(), arg2 = GIT_ACTION_ARCHIVE_DESCRIPTION),
        case(arg1 = makeTaskCommit(), arg2 = GIT_ACTION_PATHS_DESCRIPTION),
        case(arg1 = makeReleaseTagPush(), arg2 = GIT_ACTION_TAG_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = GIT_ACTION_COMMIT_REPORT),
        case(arg1 = makeDevPush(), arg2 = GIT_ACTION_PUSH_REPORT),
        case(arg1 = makeGroomedPlanSave(), arg2 = GIT_ACTION_PLAN_REPORT),
        case(arg1 = makePrCoreArchive(), arg2 = GIT_ACTION_ARCHIVE_REPORT),
        case(arg1 = makeTaskCommit(), arg2 = GIT_ACTION_PATHS_REPORT),
        case(arg1 = makeReleaseTagPush(), arg2 = GIT_ACTION_TAG_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = false),
        case(arg1 = makeDevPush(), arg2 = false),
        case(arg1 = makeGroomedPlanSave(), arg2 = false),
        case(arg1 = makePrCoreArchive(), arg2 = false),
        case(arg1 = makeTaskCommit(), arg2 = false),
        case(arg1 = makeReleaseTagPush(), arg2 = false),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }
})

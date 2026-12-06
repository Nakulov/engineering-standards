package io.github.nakulov.standards.task.commit

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class CommitFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "commit: ${case.arg1}" },
        case(
            arg1 = "файлы изменены, план отмечен",
            arg2 = makePlannedCommitFacts(),
            arg3 = makePlannedCommitDecision(),
        ),
        case(
            arg1 = "в ветке нет плана",
            arg2 = makeUnplannedCommitFacts(),
            arg3 = makeUnplannedCommitDecision(),
        ),
        case(
            arg1 = "нет файла сообщения",
            arg2 = makeNoMessageCommitFacts(),
            arg3 = makeCommitRefusal(COMMIT_NO_MESSAGE_REFUSAL),
        ),
        case(
            arg1 = "первая строка пуста",
            arg2 = makeNoTitleCommitFacts(),
            arg3 = makeCommitRefusal(COMMIT_NO_TITLE_REFUSAL),
        ),
        case(
            arg1 = "в ветке план, а задачи плана нет",
            arg2 = makeMissingPlanTaskCommitFacts(),
            arg3 = makeCommitRefusal(COMMIT_NO_PLAN_TASK_REFUSAL),
        ),
        case(
            arg1 = "раздел «Файлы:» пуст",
            arg2 = makeEmptyFilesCommitFacts(),
            arg3 = makeCommitRefusal(COMMIT_NO_FILES_REFUSAL),
        ),
        case(
            arg1 = "файл не изменён",
            arg2 = makeUnchangedCommitFacts(),
            arg3 = makeCommitRefusal(COMMIT_UNCHANGED_REFUSAL),
        ),
    ) { _, facts, expected ->
        shouldReturnTest(expected) {
            facts.decideCommit(makeCommitRequest())
        }
    }
})

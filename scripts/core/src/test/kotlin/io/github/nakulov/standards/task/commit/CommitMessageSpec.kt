package io.github.nakulov.standards.task.commit

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class CommitMessageSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "сообщение: ${case.arg1}" },
        case(
            arg1 = "по шаблону",
            arg2 = COMMIT_TEXT,
            arg3 = makeFullCommitMessage(),
        ),
        case(
            arg1 = "без задачи плана",
            arg2 = COMMIT_NO_PLAN_TASK_TEXT,
            arg3 = makeNoPlanTaskCommitMessage(),
        ),
        case(
            arg1 = "задача плана пустая",
            arg2 = COMMIT_BLANK_PLAN_TASK_TEXT,
            arg3 = makeNoPlanTaskCommitMessage(),
        ),
        case(
            arg1 = "первая строка пуста",
            arg2 = COMMIT_NO_TITLE_TEXT,
            arg3 = makeNoTitleCommitMessage(),
        ),
        case(
            arg1 = "нет раздела «Файлы:»",
            arg2 = COMMIT_NO_FILES_TEXT,
            arg3 = makeNoFilesCommitMessage(),
        ),
        case(
            arg1 = "в разделе нет строк с путями",
            arg2 = COMMIT_EMPTY_FILES_TEXT,
            arg3 = makeNoFilesCommitMessage(),
        ),
    ) { _, text, expected ->
        shouldReturnTest(expected) {
            CommitMessage.parse(text)
        }
    }
})

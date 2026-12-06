package io.github.nakulov.standards.task.commit

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction

const val COMMIT_OTHER_FILE = "other.txt"
const val COMMIT_DONE_PLAN = "plans/done/old.md"
const val COMMIT_NO_MESSAGE_REFUSAL = "нет файла сообщения /work/message.txt — сначала запишите сообщение по " +
    "шаблону задачи плана"
const val COMMIT_NO_TITLE_REFUSAL = "первая строка сообщения пуста — напишите, что сделано"
const val COMMIT_NO_PLAN_TASK_REFUSAL = "в ветке план `plans/commit-commands.md` — нет строки «Задача плана: …», " +
    "добавьте заголовок задачи плана"
const val COMMIT_NO_FILES_REFUSAL = "раздел «Файлы:» пуст — перечислите файлы строками «- `путь` — что изменено»"
const val COMMIT_UNCHANGED_REFUSAL = "`scripts/b.kt` не изменён или не существует — уберите из «Файлов»"

// Изменён и план: он идёт в коммит сам; чужой файл — нет.
fun makePlannedCommitFacts(): CommitFacts {
    return CommitFacts(
        changes = listOf(
            COMMIT_FIRST_FILE,
            COMMIT_SECOND_FILE,
            COMMIT_PLAN_PATH,
            COMMIT_OTHER_FILE,
        ),
        addedPaths = listOf(element = COMMIT_PLAN_PATH),
        message = COMMIT_TEXT,
    )
}

// В plans/done — архив, не план ветки: «Задача плана» не нужна.
fun makeUnplannedCommitFacts(): CommitFacts {
    return CommitFacts(
        changes = listOf(element = COMMIT_FIRST_FILE),
        addedPaths = listOf(element = COMMIT_DONE_PLAN),
        message = COMMIT_NO_PLAN_TASK_TEXT,
    )
}

fun makeNoTitleCommitFacts(): CommitFacts {
    return CommitFacts(message = COMMIT_NO_TITLE_TEXT)
}

fun makeMissingPlanTaskCommitFacts(): CommitFacts {
    return CommitFacts(addedPaths = listOf(element = COMMIT_PLAN_PATH), message = COMMIT_NO_PLAN_TASK_TEXT)
}

fun makeEmptyFilesCommitFacts(): CommitFacts {
    return CommitFacts(message = COMMIT_EMPTY_FILES_TEXT)
}

fun makeUnchangedCommitFacts(): CommitFacts {
    return CommitFacts(changes = listOf(element = COMMIT_FIRST_FILE), message = COMMIT_TEXT)
}

fun makePlannedCommitDecision(): Decision {
    val commit = GitAction.CommitPaths(
        title = COMMIT_TITLE,
        paths = listOf(
            COMMIT_FIRST_FILE,
            COMMIT_SECOND_FILE,
            COMMIT_PLAN_PATH,
        ),
        messageFile = COMMIT_MESSAGE_PATH,
    )
    return Decision.Proceed(actions = listOf(element = commit))
}

fun makeUnplannedCommitDecision(): Decision {
    val commit = GitAction.CommitPaths(
        title = COMMIT_TITLE,
        paths = listOf(element = COMMIT_FIRST_FILE),
        messageFile = COMMIT_MESSAGE_PATH,
    )
    return Decision.Proceed(actions = listOf(element = commit))
}

fun makeCommitRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

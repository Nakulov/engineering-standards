package io.github.nakulov.standards.task.commit

const val COMMIT_TITLE = "Добавить task commit"
const val COMMIT_PLAN_TASK = "Задача 3: команда task commit"
const val COMMIT_FIRST_FILE = "scripts/a.kt"
const val COMMIT_SECOND_FILE = "scripts/b.kt"
const val COMMIT_TEXT = "Добавить task commit\n\nЗадача плана: Задача 3: команда task commit\nФайлы:\n" +
    "- `scripts/a.kt` — команда\n- `scripts/b.kt` — тест\n"
const val COMMIT_NO_PLAN_TASK_TEXT = "Добавить task commit\n\nФайлы:\n- `scripts/a.kt` — команда\n"
const val COMMIT_BLANK_PLAN_TASK_TEXT = "Добавить task commit\n\nЗадача плана:  \nФайлы:\n- `scripts/a.kt` — команда\n"
const val COMMIT_NO_TITLE_TEXT = "\nФайлы:\n- `scripts/a.kt` — команда\n"
const val COMMIT_NO_FILES_TEXT = "Добавить task commit\n\n- `scripts/a.kt` — строка вне раздела\n"
const val COMMIT_EMPTY_FILES_TEXT = "Добавить task commit\n\nФайлы:\nscripts/a.kt\n"

fun makeFullCommitMessage(): CommitMessage {
    return CommitMessage(
        title = COMMIT_TITLE,
        files = listOf(COMMIT_FIRST_FILE, COMMIT_SECOND_FILE),
        planTask = COMMIT_PLAN_TASK,
    )
}

fun makeNoPlanTaskCommitMessage(): CommitMessage {
    return CommitMessage(title = COMMIT_TITLE, files = listOf(element = COMMIT_FIRST_FILE))
}

fun makeNoTitleCommitMessage(): CommitMessage {
    return CommitMessage(title = "", files = listOf(element = COMMIT_FIRST_FILE))
}

fun makeNoFilesCommitMessage(): CommitMessage {
    return CommitMessage(title = COMMIT_TITLE, files = emptyList())
}

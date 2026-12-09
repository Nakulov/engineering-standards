package io.github.nakulov.standards.action

const val GIT_ACTION_BRANCH = "dev"
const val GIT_ACTION_MESSAGE = "Начальная настройка по стандарту"
const val GIT_ACTION_COMMIT_DESCRIPTION = "репозиторий пустой — первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_COMMIT_REPORT = "первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_PUSH_DESCRIPTION = "dev не отправлена в origin"
const val GIT_ACTION_PUSH_REPORT = "dev отправлена в origin"

fun makeDevFirstCommit(): GitAction.CommitFirst {
    return GitAction.CommitFirst(
        branch = GIT_ACTION_BRANCH,
        message = GIT_ACTION_MESSAGE,
        paths = listOf(".github", ".editorconfig"),
    )
}

fun makeDevPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = GIT_ACTION_BRANCH)
}

const val GIT_ACTION_PLAN_DESCRIPTION = "сохранить plans/groomed-plan-core.md в long/205-groomed-plan-core"
const val GIT_ACTION_PLAN_REPORT = "plans/groomed-plan-core.md → long/205-groomed-plan-core"

fun makeGroomedPlanSave(): GitAction.SavePlan {
    return GitAction.SavePlan(
        branch = "long/205-groomed-plan-core",
        slug = "groomed-plan-core",
        planPath = "plans/groomed-plan-core.md",
        base = "origin/dev",
        message = "Добавить план: Команды groomed и plan по схеме ядра",
        isMovingLocal = false,
    )
}

const val GIT_ACTION_ARCHIVE_DESCRIPTION = "убрать из ветки plans/pr-core.md, копия — /repo/plans/done"
const val GIT_ACTION_ARCHIVE_REPORT = "план убран из ветки, копия — /repo/plans/done"

fun makePrCoreArchive(): GitAction.ArchivePlans {
    return GitAction.ArchivePlans(
        paths = listOf(element = "plans/pr-core.md"),
        doneFolder = "/repo/plans/done",
        message = "Убрать план: task pr работает по схеме ядра",
    )
}

const val GIT_ACTION_PATHS_TITLE = "Добавить task commit"
const val GIT_ACTION_PATHS_DESCRIPTION = "закоммитить «$GIT_ACTION_PATHS_TITLE»: scripts/a.kt, scripts/b.kt"
const val GIT_ACTION_PATHS_REPORT = "коммит: $GIT_ACTION_PATHS_TITLE"

fun makeTaskCommit(): GitAction.CommitPaths {
    return GitAction.CommitPaths(
        title = GIT_ACTION_PATHS_TITLE,
        paths = listOf("scripts/a.kt", "scripts/b.kt"),
        messageFile = "/work/message.txt",
    )
}

const val GIT_ACTION_TAG_DESCRIPTION = "поставить тег v1.2.0 на 4f2a9c1e и отправить в origin"
const val GIT_ACTION_TAG_REPORT = "тег v1.2.0 отправлен — публикацию и Release делает workflow «Выпуск»"

fun makeReleaseTagPush(): GitAction.PushReleaseTag {
    return GitAction.PushReleaseTag(
        tag = "v1.2.0",
        commit = "4f2a9c1e",
        notesFile = "/work/notes.md",
    )
}

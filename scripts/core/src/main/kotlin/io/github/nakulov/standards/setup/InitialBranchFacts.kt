package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction

private const val AREA = "ветки"
private const val FIRST_COMMIT = "Начальная настройка по стандарту"
private const val LOCAL_COMMITS = "на сервере коммитов нет, а локально есть — отправьте их сами " +
    "(ветка ${InitialBranchFacts.DEV}), затем запустите setup"

// Файлы стандарта к первому коммиту: их записывают шаги setup до начальной ветки.
private val FIRST_COMMIT_PATHS = listOf(
    ".github",
    ".gitignore",
    ".editorconfig",
    FileAction.SETTINGS,
)

/** Факты начальной ветки: [Empty] — на GitHub веток нет, [Present] — есть ветка по умолчанию. */
sealed interface InitialBranchFacts {

    companion object {

        const val DEV = "dev"
    }

    /** Веток на GitHub нет; [hasLocalCommits] — локально коммиты уже есть. */
    data class Empty(
        val hasLocalCommits: Boolean,
    ) : InitialBranchFacts

    /** [defaultBranch] — ветка по умолчанию, [hasHistory] — в ней больше одного коммита, [hasDev] — `dev` есть. */
    data class Present(
        val defaultBranch: String,
        val hasHistory: Boolean,
        val hasDev: Boolean,
    ) : InitialBranchFacts
}

/**
 * Основная ветка — [InitialBranchFacts.DEV]. Пустой репозиторий — первый коммит в `dev` с файлами стандарта: PR делать
 * не во что, а основную ветку на несуществующую ветку GitHub не ставит. Основная ветка с одним коммитом и без `dev`
 * заменяется на `dev` — все три действия удаляющие. Ветку с историей и уже существующую `dev` решает человек.
 */
fun InitialBranchFacts.decideInitialBranch(): StepResult {
    return when (this) {
        is InitialBranchFacts.Empty -> decideEmpty()
        is InitialBranchFacts.Present -> decidePresent()
    }
}

// Порядок — контракт: исполнитель выполняет список по порядку; основная ветка ставится на уже отправленную dev.
private fun InitialBranchFacts.Empty.decideEmpty(): StepResult {
    if (hasLocalCommits) return createDeviation(text = LOCAL_COMMITS)
    return createResult(
        actions = listOf(
            GitAction.CommitFirst(
                branch = InitialBranchFacts.DEV,
                message = FIRST_COMMIT,
                paths = FIRST_COMMIT_PATHS,
            ),
            GitAction.PushBranch(branch = InitialBranchFacts.DEV),
            GitHubAction.SetDefaultBranch(name = InitialBranchFacts.DEV, isDestructive = false),
        ),
    )
}

// Порядок — контракт: ветку по умолчанию GitHub не удаляет — сначала основной становится dev, потом удаляется старая.
private fun InitialBranchFacts.Present.decidePresent(): StepResult {
    return when {
        defaultBranch == InitialBranchFacts.DEV -> createResult(actions = emptyList())

        hasHistory -> createDeviation(
            text = "основная ветка $defaultBranch, по стандарту ${InitialBranchFacts.DEV} — в ней история, " +
                "переход делает человек",
        )

        hasDev -> createDeviation(
            text = "основная ветка $defaultBranch, ветка ${InitialBranchFacts.DEV} уже есть — какую оставить, " +
                "решает человек",
        )

        else -> createResult(
            actions = listOf(
                GitHubAction.CreateBranch(
                    name = InitialBranchFacts.DEV,
                    from = defaultBranch,
                    isDestructive = true,
                ),
                GitHubAction.SetDefaultBranch(name = InitialBranchFacts.DEV, isDestructive = true),
                GitHubAction.DeleteBranch(name = defaultBranch),
            ),
        )
    }
}

private fun InitialBranchFacts.createResult(actions: List<Action>): StepResult {
    return StepResult(
        area = AREA,
        actions = actions,
        messages = emptyList(),
    )
}

private fun InitialBranchFacts.createDeviation(text: String): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}

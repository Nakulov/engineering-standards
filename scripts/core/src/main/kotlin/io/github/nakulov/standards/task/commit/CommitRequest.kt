package io.github.nakulov.standards.task.commit

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.fact.FactSource

/** Аргументы `task commit`: [messagePath] — файл сообщения, абсолютный путь. */
data class CommitRequest(
    val messagePath: String,
)

/** Факты решения [decideCommit]. Файла сообщения нет — других чтений нет: решение откажет. */
fun CommitRequest.collectCommitFacts(source: FactSource): CommitFacts {
    val message = source.findFileText(messagePath) ?: return CommitFacts()
    val addedPaths = source.getAddedPaths(BranchAction.DEV_BASE)
    val workspace = source.getWorkspace()
    return CommitFacts(
        changes = workspace.changes,
        addedPaths = addedPaths,
        message = message,
    )
}

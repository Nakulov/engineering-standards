package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.rules.Rules

private const val DEV = "origin/dev"
private const val ORIGIN = "origin/"

/**
 * Ветка задачи для `task start`: новая — от `origin/dev` или long-ветки `--from`, существующая — переключение и
 * перемотка отставшей; с `--worktree` — то же в копии `.worktrees/<slug>`. Отказ: ветка открыта в другой папке или
 * разошлась с `origin`; нет long-ветки `--from` в `origin`; папка копии занята.
 */
internal object StartBranchDecision {

    fun decideHere(facts: StartFacts, request: StartRequest): Decision {
        val refusal = Rules.findFirstRefusal(
            { findOpenedRefusal(facts, place = facts.workspace.root) },
            { Rules.findDivergedRefusal(facts.branch) },
        )
        val isExisting = facts.branch.hasLocal || facts.branch.hasRemote
        return when {
            refusal != null -> refusal

            isExisting -> {
                val switch = BranchAction.SwitchBranch(branch = facts.branch.name)
                Decision.Proceed(actions = listOf(switch) + createFastForward(facts, copy = null))
            }

            else -> createBranch(
                facts,
                request,
                copy = null,
            )
        }
    }

    fun decideCopy(
        facts: StartFacts,
        request: StartRequest,
        copy: WorktreeCopy,
    ): Decision {
        val refusal = Rules.findFirstRefusal(
            { findOpenedRefusal(facts, place = copy.path) },
            { Rules.findDivergedRefusal(facts.branch) },
        )
        val isExisting = facts.branch.hasLocal || facts.branch.hasRemote
        val existsNote = "копия уже есть: ${copy.path}"
        return when {
            refusal != null -> refusal

            facts.branch.openedAt != null -> Decision.Proceed(
                actions = createFastForward(facts, copy = copy.path),
                notes = listOf(existsNote),
            )

            isExisting -> openCopy(facts, copy)

            copy.isPresent -> createOccupiedRefusal(copy)

            else -> createBranch(
                facts,
                request,
                copy = copy.path,
            )
        }
    }

    // Своя чистая копия — копия long-ветки после task done ветки блока — переключается; чужая папка или правки — отказ.
    private fun openCopy(facts: StartFacts, copy: WorktreeCopy): Decision {
        val name = facts.branch.name
        val fastForward = createFastForward(facts, copy = copy.path)
        return when {
            !copy.isPresent -> Decision.Proceed(
                actions = listOf<Action>(BranchAction.AddCopy(copy = copy.path, branch = name)) + fastForward +
                    listOfNotNull(createCopyFiles(facts, copy = copy.path)),
                notes = findMissingNotes(facts),
            )

            copy.isRegistered && !copy.hasChanges -> Decision.Proceed(
                actions = listOf<Action>(BranchAction.SwitchCopy(copy = copy.path, branch = name)) + fastForward,
            )

            else -> createOccupiedRefusal(copy)
        }
    }

    private fun createBranch(
        facts: StartFacts,
        request: StartRequest,
        copy: String?,
    ): Decision {
        val longBase = request.from
        if (longBase != null && facts.fromBranch?.hasRemote != true) {
            return Decision.Refused(text = "нет ветки $ORIGIN$longBase — сначала task start <N> <slug> --long")
        }
        val name = facts.branch.name
        val base = if (longBase == null) DEV else "$ORIGIN$longBase"
        val actions = listOfNotNull<Action>(
            BranchAction.CreateBranch(
                branch = name,
                base = base,
                copy = copy,
            ),
            longBase?.let { long -> BranchAction.SetBase(branch = name, base = long) },
            copy?.let { path -> createCopyFiles(facts, copy = path) },
            if (request.branch.long) GitAction.PushBranch(branch = name) else null,
        )
        return Decision.Proceed(actions = actions, notes = findMissingNotes(facts))
    }

    private fun createCopyFiles(facts: StartFacts, copy: String): FileAction.CopyFiles? {
        val paths = facts.included
            ?.paths
            .orEmpty()
        if (paths.isEmpty()) return null
        return FileAction.CopyFiles(
            paths = paths,
            from = facts.workspace.mainRoot,
            to = copy,
        )
    }

    // Строку-путь без шаблона git молча пропускает, если файла нет, — без заметки этого не узнать.
    private fun findMissingNotes(facts: StartFacts): List<String> {
        return facts.included
            ?.missing
            .orEmpty()
            .map { line -> "${IncludedFiles.LIST_FILE}: $line — нет в основной папке, пропущено" }
    }

    private fun createFastForward(facts: StartFacts, copy: String?): List<BranchAction> {
        if (facts.branch.sync != Sync.BEHIND) return emptyList()
        return listOf(BranchAction.FastForward(branch = facts.branch.name, copy = copy))
    }

    private fun findOpenedRefusal(facts: StartFacts, place: String): Decision.Refused? {
        val openedAt = facts.branch.openedAt
        if (openedAt == null || openedAt == place) return null
        return Decision.Refused(text = "ветка ${facts.branch.name} открыта в $openedAt — работайте там")
    }

    private fun createOccupiedRefusal(copy: WorktreeCopy): Decision.Refused {
        return Decision.Refused(text = "папка ${copy.path} занята — работайте там или удалите её")
    }
}

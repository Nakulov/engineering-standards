package io.github.nakulov.standards.fact

/** Факты git для решения команды — только чтение; реализация — в `:adapters`. */
interface GitFactSource {

    fun getWorkspace(): Workspace

    /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
    fun getBranch(name: String): BranchFacts

    /**
     * Long-ветка задачи [issue] — локальная или только в `origin`; нет — `null`. Ищется по уже известным ссылкам,
     * `git fetch` — перед чтением фактов найденной ветки, как у [getBranch].
     */
    fun findLongBranch(issue: Int): BranchFacts?

    /** Копия задачи со [slug] — `.worktrees/<slug>` основной папки. */
    fun getCopy(slug: String): WorktreeCopy

    /** Файлы основной папки для новой копии по `.worktreeinclude`; списка нет — пусто. */
    fun getIncludedFiles(): IncludedFiles

    /** Файлы, добавленные в текущей ветке относительно общего предка с [base]: по ним `task pr` находит план ветки. */
    fun getAddedPaths(base: String): List<String>
}

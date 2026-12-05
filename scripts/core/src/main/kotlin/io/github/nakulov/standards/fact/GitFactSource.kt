package io.github.nakulov.standards.fact

/** Факты git для решения команды — только чтение; реализация — в `:adapters`. */
interface GitFactSource {

    fun getWorkspace(): Workspace

    /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
    fun getBranch(name: String): BranchFacts

    /** Копия задачи со [slug] — `.worktrees/<slug>` основной папки. */
    fun getCopy(slug: String): WorktreeCopy

    /** Файлы основной папки для новой копии по `.worktreeinclude`; списка нет — пусто. */
    fun getIncludedFiles(): IncludedFiles
}

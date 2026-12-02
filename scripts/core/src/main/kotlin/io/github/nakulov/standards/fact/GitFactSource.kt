package io.github.nakulov.standards.fact

/** Факты git для решения команды — только чтение; реализация — в `:adapters`. */
interface GitFactSource {

    fun getWorkspace(): Workspace

    /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
    fun getBranch(name: String): BranchFacts
}

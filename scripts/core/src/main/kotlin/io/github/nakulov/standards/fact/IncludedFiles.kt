package io.github.nakulov.standards.fact

/**
 * Файлы основной папки для новой копии по `.worktreeinclude`: [paths] — от корня основной папки, [missing] —
 * строки-пути списка без шаблона, которых в основной папке нет.
 */
data class IncludedFiles(
    val paths: List<String>,
    val missing: List<String>,
) {

    companion object {

        const val LIST_FILE = ".worktreeinclude"
    }
}

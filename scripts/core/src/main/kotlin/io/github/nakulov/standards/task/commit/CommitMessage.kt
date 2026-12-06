package io.github.nakulov.standards.task.commit

private const val PLAN_TASK = "Задача плана:"
private const val FILES = "Файлы:"
private val FILE_LINE = Regex(pattern = "^- `([^`]+)` — .+$")

/**
 * Сообщение `task commit` по шаблону задачи плана: [title] — первая строка, [files] — пути из раздела «Файлы:»,
 * [planTask] — из строки «Задача плана: …», `null` — строки нет или она пустая. Разбор не отказывает: чего не
 * хватает, решает [decideCommit].
 */
data class CommitMessage(
    val title: String,
    val files: List<String>,
    val planTask: String? = null,
) {

    companion object {

        fun parse(text: String): CommitMessage {
            val lines = text.lines()
            val title = lines.first()
                .trim()
            return CommitMessage(
                title = title,
                files = parseFiles(lines),
                planTask = findPlanTask(lines),
            )
        }

        private fun parseFiles(lines: List<String>): List<String> {
            return lines.dropWhile { line -> line.trim() != FILES }
                .drop(n = 1)
                .mapNotNull { line -> findPath(line) }
        }

        private fun findPath(line: String): String? {
            return FILE_LINE.matchEntire(line.trim())
                ?.groupValues
                ?.get(index = 1)
        }

        private fun findPlanTask(lines: List<String>): String? {
            return lines.firstOrNull { line -> line.startsWith(PLAN_TASK) }
                ?.removePrefix(PLAN_TASK)
                ?.trim()
                ?.takeIf { task -> task.isNotEmpty() }
        }
    }
}

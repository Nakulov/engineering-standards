package io.github.nakulov.standards.task.pr

private const val PLANS = "plans/"
private const val EXTENSION = ".md"
private const val TITLE_PREFIX = "# "
private const val SEPARATOR = '/'

/** План ветки: [path] — путь от корня репозитория, [text] — текст файла; файла нет — `null`. */
data class PlanFile(
    val path: String,
    val text: String? = null,
) {

    companion object {

        /** План — файл `.md` прямо в `plans/`: `plans/done/` и `plans/journal/` — архив и журналы, не план ветки. */
        fun isPlanPath(path: String): Boolean {
            val isInPlans = path.startsWith(PLANS) && path.count { char -> char == SEPARATOR } == 1
            return isInPlans && path.endsWith(EXTENSION)
        }
    }

    /** Заголовок «# …» плана; нет — имя файла без `.md`: коммит уборки всё равно называет план. */
    fun findTitle(): String {
        return text?.lines()
            ?.firstOrNull { line -> line.startsWith(TITLE_PREFIX) }
            ?.removePrefix(TITLE_PREFIX)
            ?.trim()
            ?: path.substringAfterLast(SEPARATOR)
                .removeSuffix(EXTENSION)
    }
}

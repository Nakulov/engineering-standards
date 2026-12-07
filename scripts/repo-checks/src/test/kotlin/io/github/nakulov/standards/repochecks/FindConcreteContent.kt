package io.github.nakulov.standards.repochecks

private const val COMMENT_PATTERN = "<!--.*?-->"
private const val CONCRETE_PATTERN = "[0-9]{4}-[0-9]{2}-[0-9]{2}|#[0-9]+"

/**
 * Шаблон → даты и номера задач вне комментариев; пустая карта — шаблоны без конкретного содержимого.
 * Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
 */
fun findConcreteContent(): Map<String, List<String>> {
    val root = RepoRoot.path
        .toFile()
    val comment = Regex(pattern = COMMENT_PATTERN, option = RegexOption.DOT_MATCHES_ALL)
    val concrete = Regex(pattern = CONCRETE_PATTERN)
    val templates = root.resolve(relative = "templates")
        .walkTopDown()
        .filter { file -> file.isFile }
        .sortedBy { file -> file.path }
    val hits = templates.associate { file ->
        val text = comment.replace(input = file.readText(), replacement = "")
        val found = concrete.findAll(input = text)
            .map { match -> match.value }
            .toList()
        val relative = file.relativeTo(root)
            .path
        relative to found
    }
    return hits.filterValues { found -> found.isNotEmpty() }
}

package io.github.nakulov.standards.repochecks

import kotlin.io.path.readText

// Блок: `<!-- >>> <префикс>:<имя> -->` + перевод строки + текст + `<!-- <<< <префикс>:<имя> -->`; `\1` — то же имя.
private const val BLOCK_PATTERN = "<!-- >>> ([a-z]+:[a-z-]+) -->\\n(.*?)<!-- <<< \\1 -->"

/**
 * Блоки файла [path] от корня репозитория: имя → текст; только блоки [prefix] или `[prefix]:…`.
 * Вне стандарта: функция читает файл репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
 */
fun readMarkerBlocks(path: String, prefix: String): Map<String, String> {
    val text = RepoRoot.path
        .resolve(path)
        .readText()
    return Regex(pattern = BLOCK_PATTERN, option = RegexOption.DOT_MATCHES_ALL).findAll(input = text)
        .associate { match -> match.groupValues[1] to match.groupValues[2] }
        .filterKeys { name -> name == prefix || name.startsWith(prefix = "$prefix:") }
}

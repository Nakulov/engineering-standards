package io.github.nakulov.standards.setup

private val UNSUPPORTED = Regex(pattern = "[!?+\\[\\]]")
private const val ANY_PATH = "**"
private const val ANY_SEGMENT = "*"

// Шаблон фильтра веток GitHub Actions: `**` — любые символы, `*` — любые, кроме `/`. `!`, `?`, `+`, `[]` стандарт не
// сопоставляет: решение по ним было бы догадкой.
internal class BranchGlob(
    private val pattern: String,
) {

    val isSupported: Boolean = !UNSUPPORTED.containsMatchIn(pattern)

    fun isMatching(branch: String): Boolean {
        return toRegex().matches(branch)
    }

    private fun toRegex(): Regex {
        val body = pattern.split(ANY_PATH)
            .joinToString(separator = ".*") { part -> toSegmentRegex(part) }
        return Regex(body)
    }

    // Буквальные куски — через Regex.escape: `.` в имени ветки не значит «любой символ».
    private fun toSegmentRegex(part: String): String {
        return part.split(ANY_SEGMENT)
            .joinToString(separator = "[^/]*") { literal -> Regex.escape(literal) }
    }
}

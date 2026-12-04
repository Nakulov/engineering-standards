package io.github.nakulov.standards.action

/**
 * Ruleset GitHub в терминах стандарта: [include] — шаблоны ссылок, [isActive] — `enforcement: active`, [bypassCount] —
 * сколько участников обходят правила. Исключения ссылок стандарт не задаёт и не сверяет.
 */
data class Ruleset(
    val name: String,
    val target: String,
    val include: List<String>,
    val isActive: Boolean,
    val bypassCount: Int,
    val rules: List<RulesetRule>,
)

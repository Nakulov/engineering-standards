package io.github.nakulov.standards.action

/** Поле настроек [name] меняется с [from] на [to]; значения — строками, как их передаёт `gh api`. */
data class SettingChange(
    val name: String,
    val from: String,
    val to: String,
)

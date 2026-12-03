package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Decision

private const val NOT_ADMIN = "нет прав администратора репозитория — настройки меняет его владелец"
private val REQUIRED_SCOPES = listOf("repo", "project")

/** Права для `setup`: [scopes] — права токена `gh`, [isAdmin] — пользователь — администратор репозитория. */
data class EnvironmentFacts(
    val scopes: List<String>,
    val isAdmin: Boolean,
)

/**
 * Отказ `setup` до первого шага, во всех режимах: у токена `gh` нет нужных прав или пользователь не администратор;
 * всё есть — `null`. Права проверяются первыми: без них ответ об администраторе не о чем. Kotlin и JDK проверяет
 * запускатель: без них `setup` не запустился бы.
 */
fun EnvironmentFacts.findRefusal(): Decision.Refused? {
    val missing = REQUIRED_SCOPES.filter { scope -> scope !in scopes }
    if (missing.isNotEmpty()) return createScopeRefusal(missing)
    return if (isAdmin) null else Decision.Refused(text = NOT_ADMIN)
}

private fun createScopeRefusal(missing: List<String>): Decision.Refused {
    val names = missing.joinToString(separator = ", ")
    val flags = missing.joinToString(separator = " ") { scope -> "-s $scope" }
    return Decision.Refused(text = "у токена gh нет прав $names — выполните: gh auth refresh $flags")
}

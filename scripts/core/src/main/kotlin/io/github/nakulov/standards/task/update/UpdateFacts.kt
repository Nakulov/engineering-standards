package io.github.nakulov.standards.task.update

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.ReleaseAction

/**
 * Факты `task update`: [installed] — установленная версия, `null` — task не установлен; [versions] — версии,
 * опубликованные в GitHub Packages, не пуст: без версий адаптер фактов бросает сбой.
 */
data class UpdateFacts(
    val installed: String?,
    val versions: List<String>,
)

/**
 * Решение `task update`. Версии сравниваются по номеру выпуска. Установлена последняя или новее — заметка без
 * действий; иначе — поставить последнюю.
 */
fun UpdateFacts.decideUpdate(): Decision {
    val latest = versions.maxBy { version -> toReleaseNumber(version) }
    val current = installed
    if (current != null && toReleaseNumber(current) >= toReleaseNumber(latest)) {
        val latestNote = "task $current — последняя версия"
        return Decision.Proceed(actions = emptyList(), notes = listOf(latestNote))
    }
    return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = latest, previous = current)))
}

// Номер выпуска — последняя часть версии; локальная сборка 1.0.0 — младше любого выпуска.
private fun toReleaseNumber(version: String): Int {
    return version.substringAfterLast(delimiter = '.')
        .toIntOrNull() ?: 0
}

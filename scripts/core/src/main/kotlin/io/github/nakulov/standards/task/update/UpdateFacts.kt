package io.github.nakulov.standards.task.update

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.ReleaseAction
import io.github.nakulov.standards.task.release.ReleaseVersion
import io.github.nakulov.standards.task.release.parseReleaseVersion

/**
 * Факты `task update`: [installed] — установленная версия, `null` — task не установлен; [versions] — версии,
 * опубликованные в GitHub Packages, не пуст: без версий адаптер фактов бросает сбой.
 */
data class UpdateFacts(
    val installed: String?,
    val versions: List<String>,
)

/**
 * Решение `task update`. Версии сравниваются по семантике [ReleaseVersion]: выпуск новее сборок `dev` своего номера.
 * Установлена последняя или новее — заметка без действий; иначе — поставить последнюю.
 */
fun UpdateFacts.decideUpdate(): Decision {
    val latest = versions.maxBy { version -> toReleaseVersion(version) }
    val current = installed
    if (current != null && toReleaseVersion(current) >= toReleaseVersion(latest)) {
        val latestNote = "task $current — последняя версия"
        return Decision.Proceed(actions = emptyList(), notes = listOf(latestNote))
    }
    return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = latest, previous = current)))
}

// Версия не по формату — младше любой: такую установку task update заменяет опубликованной.
private fun toReleaseVersion(version: String): ReleaseVersion {
    return parseReleaseVersion(version) ?: ReleaseVersion.OLDEST
}

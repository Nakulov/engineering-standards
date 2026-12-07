package io.github.nakulov.standards.task.update

/**
 * Факты `task update`: [installed] — установленная версия, `null` — task не установлен; [versions] — версии,
 * опубликованные в GitHub Packages, не пуст: без версий адаптер фактов бросает сбой.
 */
data class UpdateFacts(
    val installed: String?,
    val versions: List<String>,
)

package io.github.nakulov.standards.task.release

private const val MAJOR_GROUP = 1
private const val MINOR_GROUP = 2
private const val PATCH_GROUP = 3
private const val DEV_GROUP = 4
private const val SNAPSHOT_GROUP = 5

// X.Y.Z, затем необязательно -dev.N (группа 4 — N) или -SNAPSHOT (группа 5).
private val FORMAT = Regex(pattern = "(\\d+)\\.(\\d+)\\.(\\d+)(?:-dev\\.(\\d+)|(-SNAPSHOT))?")

/** [text] — выпуск, сборка `dev` или локальная сборка; другой формат — `null`. */
fun parseReleaseVersion(text: String): ReleaseVersion? {
    val match = FORMAT.matchEntire(text) ?: return null
    val groups = match.groupValues
    // У локальной сборки номера сборки нет, но она младше выпуска своего X.Y.Z: номер 0.
    val devNumber = if (groups[SNAPSHOT_GROUP].isEmpty()) groups[DEV_GROUP].toIntOrNull() else 0
    return ReleaseVersion(
        major = groups[MAJOR_GROUP].toInt(),
        minor = groups[MINOR_GROUP].toInt(),
        patch = groups[PATCH_GROUP].toInt(),
        devNumber = devNumber,
    )
}

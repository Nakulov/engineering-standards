package sample

internal fun toTrimmed(names: List<String>): List<String> {
    return names.map { it.trim() }
}

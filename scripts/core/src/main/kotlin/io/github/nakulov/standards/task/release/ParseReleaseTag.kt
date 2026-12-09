package io.github.nakulov.standards.task.release

/** Номер из тега выпуска `vX.Y.Z`; тег не по формату — `null`. */
fun parseReleaseTag(tag: String): ReleaseVersion? {
    if (!tag.startsWith(ReleaseVersion.TAG_PREFIX)) return null
    return parseReleaseVersion(tag.removePrefix(ReleaseVersion.TAG_PREFIX))
}

package io.github.nakulov.standards.task.release

private const val DEV_SUFFIX = "-dev."

// У выпуска номера сборки нет — он идёт после любой сборки dev своего X.Y.Z.
private val ORDER = compareBy<ReleaseVersion> { version -> version.major }
    .thenBy { version -> version.minor }
    .thenBy { version -> version.patch }
    .thenBy { version -> version.devNumber ?: Int.MAX_VALUE }

/**
 * Номер версии стандарта: выпуск — `X.Y.Z` (тег `vX.Y.Z`), сборка `dev` — `X.Y.Z-dev.N`, локальная сборка —
 * `0.0.0-SNAPSHOT`. Сравнение — по семантике: `1.10.0` новее `1.9.0`, сборка `dev` младше выпуска своего `X.Y.Z`,
 * сборки `dev` между собой — по [devNumber].
 */
data class ReleaseVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val devNumber: Int? = null,
) : Comparable<ReleaseVersion> {

    companion object {

        const val TAG_PREFIX = "v"

        /** Первый выпуск: старые сборки `1.0.<номер запуска>` в GitHub Packages младше него. */
        val FIRST = ReleaseVersion(
            major = 1,
            minor = 1,
            patch = 0,
        )

        /** Младше любой опубликованной: локальная сборка `0.0.0-SNAPSHOT` и версия не по формату. */
        val OLDEST = ReleaseVersion(
            major = 0,
            minor = 0,
            patch = 0,
            devNumber = 0,
        )

        /** Прошлый выпуск, когда выпусков нет: номера первого выпуска считаются от него. */
        val NONE = ReleaseVersion(
            major = 0,
            minor = 0,
            patch = 0,
        )
    }

    override fun compareTo(other: ReleaseVersion): Int {
        return ORDER.compare(this, other)
    }

    override fun toString(): String {
        val release = "$major.$minor.$patch"
        return if (devNumber == null) release else "$release$DEV_SUFFIX$devNumber"
    }

    fun toTag(): String {
        return "$TAG_PREFIX$this"
    }

    fun nextPatch(): ReleaseVersion {
        return ReleaseVersion(
            major = major,
            minor = minor,
            patch = patch + 1,
        )
    }

    fun nextMinor(): ReleaseVersion {
        return ReleaseVersion(
            major = major,
            minor = minor + 1,
            patch = 0,
        )
    }

    fun nextMajor(): ReleaseVersion {
        return ReleaseVersion(
            major = major + 1,
            minor = 0,
            patch = 0,
        )
    }
}

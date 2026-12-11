package io.github.nakulov.standards.task.release

fun makeReleaseVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 2,
        patch = 3,
    )
}

fun makeDevVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 2,
        patch = 4,
        devNumber = 312,
    )
}

fun makeLegacyVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 0,
        patch = 36,
    )
}

fun makeFirstDevVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 1,
        patch = 0,
        devNumber = 3,
    )
}

fun makeFirstReleaseVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 1,
        patch = 0,
    )
}

fun makeNinthDevVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 1,
        patch = 1,
        devNumber = 9,
    )
}

fun makeTenthDevVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 1,
        patch = 1,
        devNumber = 10,
    )
}

fun makeMinorTenVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 10,
        patch = 0,
    )
}

fun makeNextPatchVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 2,
        patch = 4,
    )
}

fun makeNextMinorVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 1,
        minor = 3,
        patch = 0,
    )
}

fun makeNextMajorVersion(): ReleaseVersion {
    return ReleaseVersion(
        major = 2,
        minor = 0,
        patch = 0,
    )
}

package io.github.nakulov.standards.action

const val RELEASE_VERSION = "1.0.7"
const val RELEASE_PREVIOUS = "1.0.5"
const val RELEASE_DESCRIBE = "поставить task 1.0.7"
const val RELEASE_REPORT_UPDATED = "task обновлён: 1.0.5 → 1.0.7"
const val RELEASE_REPORT_NEW = "task обновлён: не установлен → 1.0.7"

fun makeInstallRelease(): ReleaseAction.InstallRelease {
    return ReleaseAction.InstallRelease(version = RELEASE_VERSION, previous = RELEASE_PREVIOUS)
}

fun makeFirstInstallRelease(): ReleaseAction.InstallRelease {
    return ReleaseAction.InstallRelease(version = RELEASE_VERSION, previous = null)
}

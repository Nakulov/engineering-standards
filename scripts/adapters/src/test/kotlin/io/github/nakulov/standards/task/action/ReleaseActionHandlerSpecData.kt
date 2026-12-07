package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.ReleaseAction

const val RELEASE_HANDLER_TOKEN = "ghp_release"
const val RELEASE_HANDLER_VERSION = "1.0.7"
const val RELEASE_ARCHIVE_URL =
    "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task/1.0.7/task-1.0.7.zip"
const val NO_ARCHIVE_MESSAGE = "нет архива task 1.0.7 в GitHub Packages"

fun makeHandlerInstallRelease(): ReleaseAction.InstallRelease {
    return ReleaseAction.InstallRelease(version = RELEASE_HANDLER_VERSION, previous = null)
}

fun makeReleaseArchive(): ByteArray {
    return "archive".toByteArray()
}

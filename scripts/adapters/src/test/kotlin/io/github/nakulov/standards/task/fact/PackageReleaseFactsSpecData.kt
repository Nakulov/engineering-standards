package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.task.update.UpdateFacts

const val RELEASE_TOKEN = "ghp_release"
const val RELEASE_INSTALLED = "1.0.5"
const val RELEASE_METADATA_URL =
    "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task/maven-metadata.xml"
const val NO_RELEASES_MESSAGE = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"

fun makeReleaseMetadata(): ByteArray {
    val xml = "<metadata><versioning><versions>" +
        "<version>1.0.9</version><version>1.0.10</version><version>1.0.5</version>" +
        "</versions></versioning></metadata>"
    return xml.toByteArray()
}

fun makeEmptyReleaseMetadata(): ByteArray {
    val xml = "<metadata><versioning><versions></versions></versioning></metadata>"
    return xml.toByteArray()
}

fun makeInstalledUpdateFacts(): UpdateFacts {
    return UpdateFacts(
        installed = RELEASE_INSTALLED,
        versions = listOf(
            "1.0.9",
            "1.0.10",
            "1.0.5",
        ),
    )
}

fun makeNotInstalledUpdateFacts(): UpdateFacts {
    return UpdateFacts(
        installed = null,
        versions = listOf(
            "1.0.9",
            "1.0.10",
            "1.0.5",
        ),
    )
}

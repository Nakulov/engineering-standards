package io.github.nakulov.standards.task.update

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.ReleaseAction

fun makeInstalledFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.5", versions = listOf(element = "1.0.9"))
}

fun makeCopiedFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.5", versions = listOf("1.0.9", "1.0.10"))
}

fun makeOlderInstalledFacts(): UpdateFacts {
    return UpdateFacts(
        installed = "1.0.9",
        versions = listOf(
            "1.0.9",
            "1.0.10",
            "1.0.8",
        ),
    )
}

fun makeNotInstalledFacts(): UpdateFacts {
    return UpdateFacts(installed = null, versions = listOf("1.0.9", "1.0.10"))
}

fun makeLocalBuildFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.0", versions = listOf(element = "1.0.3"))
}

fun makeCurrentFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.10", versions = listOf("1.0.9", "1.0.10"))
}

fun makeAheadFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.12", versions = listOf("1.0.9", "1.0.10"))
}

fun makeUpdateFromNineProceed(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.10", previous = "1.0.9")))
}

fun makeFirstInstallProceed(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.10", previous = null)))
}

fun makeLocalBuildProceed(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.0.3", previous = "1.0.0")))
}

fun makeCurrentNote(): Decision.Proceed {
    return Decision.Proceed(actions = emptyList(), notes = listOf(element = "task 1.0.10 — последняя версия"))
}

fun makeAheadNote(): Decision.Proceed {
    return Decision.Proceed(actions = emptyList(), notes = listOf(element = "task 1.0.12 — последняя версия"))
}

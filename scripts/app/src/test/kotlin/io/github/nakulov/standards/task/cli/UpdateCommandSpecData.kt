package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.ReleaseAction
import io.github.nakulov.standards.task.update.UpdateFacts

const val UPDATE_COMMAND_REPORT = "task обновлён: 1.0.9 → 1.0.10"
const val UPDATE_COMMAND_NOTE = "task 1.0.10 — последняя версия"

fun makeNewerUpdateCommandFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.9", versions = listOf("1.0.9", "1.0.10"))
}

fun makeCurrentUpdateCommandFacts(): UpdateFacts {
    return UpdateFacts(installed = "1.0.10", versions = listOf("1.0.9", "1.0.10"))
}

fun makeUpdateCommandInstall(): ReleaseAction.InstallRelease {
    return ReleaseAction.InstallRelease(version = "1.0.10", previous = "1.0.9")
}

fun makeExtraUpdateArgs(): List<String> {
    return listOf(element = "x")
}

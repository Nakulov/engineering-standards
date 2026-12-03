package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.setup.EnvironmentFacts
import io.github.nakulov.standards.setup.Finding
import io.github.nakulov.standards.setup.MessageKind
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.StepMessage
import io.github.nakulov.standards.setup.StepResult

const val AREA = "настройки"
const val SAFE_ISSUE = 221
const val DESTRUCTIVE_ISSUE = 222
const val NOTE_TEXT = "вики выключена вручную"
const val DEVIATION_TEXT = "описание репозитория пустое — заполните его"
const val LEGACY_AREA = "метки"
const val FIXED_LINE = "[исправлено] настройки: #221 → Done"
const val DEVIATION_LINE = "[отклонение] настройки: перевести #221 в «Done»"
const val NEEDS_CONFIRM_LINE = "[нужен --confirm] настройки: перевести #222 в «Done»"
const val NOTE_LINE = "[заметка] настройки: вики выключена вручную"
const val DEVIATION_MESSAGE_LINE = "[отклонение] настройки: описание репозитория пустое — заполните его"
const val OK_LINE = "[ok] настройки"
const val LEGACY_LINE = "[исправлено] метки: создана метка type:task"
const val NOT_CONVERGED_MESSAGE = "setup не сошёлся за 3 прохода: настройки"
const val NOT_ADMIN_MESSAGE = "нет прав администратора репозитория — настройки меняет его владелец"

fun makeReadyEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = true)
}

fun makeNotAdminEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = false)
}

fun makeSafeAction(): Action {
    return GitHubAction.MoveCard(issue = SAFE_ISSUE, status = Status.DONE)
}

fun makeDestructiveAction(): Action {
    return GitHubAction.MoveCard(
        issue = DESTRUCTIVE_ISSUE,
        status = Status.DONE,
        isDestructive = true,
    )
}

fun makeEmptyResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeSafeActionResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = listOf(makeSafeAction()),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = NOTE_TEXT)),
    )
}

fun makeDestructiveActionResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = listOf(makeDestructiveAction()),
        messages = emptyList(),
    )
}

fun makeDeviationResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = DEVIATION_TEXT)),
    )
}

fun makeLegacyCheckMode(): Setup.Mode {
    return Setup.Mode(apply = false, confirmed = false)
}

fun makeLegacyApplyMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = false)
}

fun makeLegacyConfirmMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = true)
}

fun makeLegacyFinding(): Finding {
    return Finding(
        status = Finding.Status.FIXED,
        area = LEGACY_AREA,
        text = "создана метка type:task",
    )
}

fun makeLegacyDeviation(): Finding {
    return Finding(
        status = Finding.Status.DEVIATION,
        area = LEGACY_AREA,
        text = "нет метки type:task",
    )
}

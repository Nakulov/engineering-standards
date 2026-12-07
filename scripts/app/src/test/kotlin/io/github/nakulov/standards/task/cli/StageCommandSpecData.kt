package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.GitHubAction

const val STAGE_COMMAND_TITLE = "Этап 1"
const val STAGE_COMMAND_DUE = "2026-12-01"
const val STAGE_COMMAND_BAD_DUE = "1 декабря"
const val STAGE_COMMAND_EXTRA = "x"
const val STAGE_COMMAND_BODY_FILE = "stage.md"
const val STAGE_COMMAND_BODY_PATH = "$COMMAND_DIRECTORY/$STAGE_COMMAND_BODY_FILE"
const val STAGE_COMMAND_TEMPLATE_PATH = "$COMMAND_DIRECTORY/templates/github/stage.md"
const val STAGE_COMMAND_TEMPLATE = "## Цель\n\n## Критерий завершения\n"
const val STAGE_COMMAND_FILLED = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.\n"
const val STAGE_COMMAND_EMPTY = "## Цель\nПилот.\n\n## Критерий завершения\n"
const val STAGE_COMMAND_URL = "https://github.com/o/r/milestone/1"
const val STAGE_COMMAND_REPORT = "веха «Этап 1» создана"
const val STAGE_COMMAND_REFUSAL =
    "в описании этапа пусты разделы: «Критерий завершения» — заполните, пустой — «Нет»"

fun makeStageCreateArgs(): List<String> {
    return listOf(
        "create",
        "--title",
        STAGE_COMMAND_TITLE,
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
        "--due",
        STAGE_COMMAND_DUE,
    )
}

fun makeStageCommandAction(): GitHubAction.CreateStage {
    return GitHubAction.CreateStage(
        title = STAGE_COMMAND_TITLE,
        description = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.",
        due = STAGE_COMMAND_DUE,
    )
}

fun makeNoSubcommandStageArgs(): List<String> {
    return listOf(
        "--title",
        STAGE_COMMAND_TITLE,
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
    )
}

fun makeUnknownSubcommandStageArgs(): List<String> {
    return listOf(
        "list",
        "--title",
        STAGE_COMMAND_TITLE,
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
    )
}

fun makeNoTitleStageArgs(): List<String> {
    return listOf(
        "create",
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
    )
}

fun makeNoBodyStageArgs(): List<String> {
    return listOf(
        "create",
        "--title",
        STAGE_COMMAND_TITLE,
    )
}

fun makeBadDueStageArgs(): List<String> {
    return listOf(
        "create",
        "--title",
        STAGE_COMMAND_TITLE,
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
        "--due",
        STAGE_COMMAND_BAD_DUE,
    )
}

fun makeExtraStageArgs(): List<String> {
    return listOf(
        "create",
        "--title",
        STAGE_COMMAND_TITLE,
        "--body-file",
        STAGE_COMMAND_BODY_FILE,
        STAGE_COMMAND_EXTRA,
    )
}

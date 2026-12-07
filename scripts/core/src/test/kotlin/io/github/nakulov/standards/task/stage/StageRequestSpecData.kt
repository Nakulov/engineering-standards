package io.github.nakulov.standards.task.stage

const val STAGE_TITLE = "Этап 1"
const val STAGE_DUE = "2026-12-01"
const val STAGE_BODY_PATH = "/work/stage.md"
const val STAGE_TEMPLATE_PATH = "/plugin/templates/github/stage.md"
const val STAGE_TEMPLATE_TEXT = "## Цель\n\n## Критерий завершения\n"
const val STAGE_BODY_TEXT = "## Цель\nПилот.\n\n## Критерий завершения\nГотов.\n"

fun makeStageRequest(): StageRequest {
    return StageRequest(
        title = STAGE_TITLE,
        bodyPath = STAGE_BODY_PATH,
        templatePath = STAGE_TEMPLATE_PATH,
        due = STAGE_DUE,
    )
}

fun makeStageTemplateOnlyFacts(): StageFacts {
    return StageFacts(template = STAGE_TEMPLATE_TEXT)
}

fun makeStageFilledFacts(): StageFacts {
    return StageFacts(template = STAGE_TEMPLATE_TEXT, body = STAGE_BODY_TEXT)
}

package io.github.nakulov.standards.task.stage

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction

const val STAGE_PARTIAL_TEXT = "## Цель\nПилот.\n\n## Критерий завершения\n"
const val STAGE_DESCRIPTION = "## Цель\nПилот.\n\n## Критерий завершения\nГотов."

fun makeStagePartialFacts(): StageFacts {
    return StageFacts(template = STAGE_TEMPLATE_TEXT, body = STAGE_PARTIAL_TEXT)
}

fun makeStageBlankFacts(): StageFacts {
    return StageFacts(template = STAGE_TEMPLATE_TEXT, body = "")
}

fun makeStageRequestWithoutDue(): StageRequest {
    return StageRequest(
        title = STAGE_TITLE,
        bodyPath = STAGE_BODY_PATH,
        templatePath = STAGE_TEMPLATE_PATH,
    )
}

fun makeStageNoTemplateRefusal(): Decision.Refused {
    return Decision.Refused(text = "нет шаблона этапа $STAGE_TEMPLATE_PATH — переустановите task")
}

fun makeStageNoBodyRefusal(): Decision.Refused {
    return Decision.Refused(text = "нет файла $STAGE_BODY_PATH — сначала запишите описание этапа по шаблону")
}

fun makeStageOneEmptyRefusal(): Decision.Refused {
    return Decision.Refused(text = "в описании этапа пусты разделы: «Критерий завершения» — заполните, пустой — «Нет»")
}

fun makeStageAllEmptyRefusal(): Decision.Refused {
    return Decision.Refused(
        text = "в описании этапа пусты разделы: «Цель», «Критерий завершения» — заполните, пустой — «Нет»",
    )
}

fun makeStageCreateProceed(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            GitHubAction.CreateStage(
                title = STAGE_TITLE,
                description = STAGE_DESCRIPTION,
                due = STAGE_DUE,
            ),
        ),
    )
}

fun makeStageCreateWithoutDueProceed(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(GitHubAction.CreateStage(title = STAGE_TITLE, description = STAGE_DESCRIPTION)),
    )
}

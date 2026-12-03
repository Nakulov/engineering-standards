package io.github.nakulov.standards.setup

const val RESULT_AREA = "настройки"
const val RESULT_TEXT = "has_wiki: true → false"

fun makeAreaResult(): StepResult {
    return StepResult(
        area = RESULT_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeMessage(kind: MessageKind): StepMessage {
    return StepMessage(kind = kind, text = RESULT_TEXT)
}

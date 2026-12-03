package io.github.nakulov.standards.setup

/** Сообщение шага `setup` без действия: [kind] — статус строки, [text] — что с областью шага. */
data class StepMessage(
    val kind: MessageKind,
    val text: String,
)

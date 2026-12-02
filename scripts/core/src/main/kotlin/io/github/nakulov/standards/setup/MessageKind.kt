package io.github.nakulov.standards.setup

/**
 * Вид сообщения шага `setup` без действия: [label] — статус в строке отчёта, [isFailing] — строка даёт код выхода 1.
 * «Недоступно» и «ждёт CI» код не роняют: их не исправить запуском `setup`, а вечный красный статус перестают
 * замечать. [DEVIATION] — отклонение, которое исправляет человек: роняет код во всех режимах.
 */
enum class MessageKind(
    val label: String,
    val isFailing: Boolean,
) {
    UNAVAILABLE(label = "недоступно", isFailing = false),
    WAITING_CI(label = "ждёт CI", isFailing = false),
    NOTE(label = "заметка", isFailing = false),
    DEVIATION(label = "отклонение", isFailing = true),
}

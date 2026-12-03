package io.github.nakulov.standards.setup

/**
 * Что исполнитель `setup` делает с действием шага в режиме: [label] — статус в строке отчёта, [isFailing] — строка
 * даёт код выхода 1.
 */
enum class ActionStatus(
    val label: String,
    val isFailing: Boolean,
) {
    FIXED(label = "исправлено", isFailing = false),
    DEVIATION(label = "отклонение", isFailing = true),
    NEEDS_CONFIRM(label = "нужен --confirm", isFailing = true),
}

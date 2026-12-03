package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action

/** Режим `setup`: [CHECK] — только сверить, [APPLY] — исправить без удаляющих действий, [CONFIRM] — исправить всё. */
enum class SetupMode {
    CHECK,
    APPLY,
    CONFIRM,
}

/** Статус [action] в режиме: сверка — отклонение; удаляющее без `--confirm` — ждёт подтверждения; иначе — выполнить. */
fun SetupMode.statusOf(action: Action): ActionStatus {
    return when (this) {
        SetupMode.CHECK -> ActionStatus.DEVIATION
        SetupMode.APPLY -> if (action.isDestructive) ActionStatus.NEEDS_CONFIRM else ActionStatus.FIXED
        SetupMode.CONFIRM -> ActionStatus.FIXED
    }
}

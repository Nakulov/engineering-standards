package io.github.nakulov.standards.task.pause

import jakarta.inject.Inject

/**
 * Пауза потоком — настоящее ожидание.
 */
class ThreadPause
@Inject constructor() : Pause {

    // Настоящая реализация паузы: ждать можно только здесь, остальной код ждёт через Pause.
    @Suppress("ForbiddenMethodCall")
    override fun sleep(millis: Long) {
        Thread.sleep(millis)
    }
}

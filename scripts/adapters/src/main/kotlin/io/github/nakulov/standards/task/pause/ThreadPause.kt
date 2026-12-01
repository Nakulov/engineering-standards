package io.github.nakulov.standards.task.pause

/**
 * Пауза потоком — настоящее ожидание.
 */
class ThreadPause : Pause {

    // Настоящая реализация паузы: ждать можно только здесь, остальной код ждёт через Pause.
    @Suppress("ForbiddenMethodCall")
    override fun sleep(millis: Long) {
        Thread.sleep(millis)
    }
}

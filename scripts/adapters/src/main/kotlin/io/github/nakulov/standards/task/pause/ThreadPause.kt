package io.github.nakulov.standards.task.pause

/**
 * Пауза потоком — настоящее ожидание.
 */
class ThreadPause : Pause {

    override fun sleep(millis: Long) {
        Thread.sleep(millis)
    }
}

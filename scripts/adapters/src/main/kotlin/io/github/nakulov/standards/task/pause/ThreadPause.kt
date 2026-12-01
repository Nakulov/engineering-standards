package io.github.nakulov.standards.task.pause

/**
 * Пауза потоком — настоящее ожидание; проверяется запуском `task`, не спекой.
 */
class ThreadPause : Pause {

    override fun sleep(millis: Long) {
        Thread.sleep(millis)
    }
}

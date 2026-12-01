package io.github.nakulov.standards.task.pause

/**
 * Пауза перед повтором запроса: в спеках подменяется, тест не ждёт.
 */
interface Pause {

    fun sleep(millis: Long)
}

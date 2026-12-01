package io.github.nakulov.standards.task.install

/**
 * Скачивание из GitHub Packages: в спеках подменяется, логика обновления тестируется без сети.
 */
interface Download {

    /** Содержимое по [url] с токеном [token]; такого файла нет — `null`. */
    fun read(url: String, token: String): ByteArray?
}

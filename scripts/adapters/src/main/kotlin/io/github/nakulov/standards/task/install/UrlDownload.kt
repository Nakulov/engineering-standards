package io.github.nakulov.standards.task.install

import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import java.io.FileNotFoundException
import java.io.IOException
import java.net.URI
import java.util.Base64

private const val NO_ACCESS =
    "нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages"
private const val CONNECT_TIMEOUT_MILLIS = 5_000
private const val READ_TIMEOUT_MILLIS = 30_000

/**
 * Скачивание по адресу с токеном: Basic, пользователь `token`, пароль — токен (так GitHub Packages принимает токен
 * вне Gradle). Нет файла (404) — `null`; другой сбой сети или доступа, в том числе таймаут, — [TaskError.Failure] с
 * подсказкой. Таймауты — потому что `task update` зовёт хук при старте каждой сессии: зависшая сеть не вешает сессию.
 */
class UrlDownload
@Inject constructor() : Download {

    override fun read(url: String, token: String): ByteArray? {
        val credentials = Base64.getEncoder()
            .encodeToString("token:$token".toByteArray())
        val connection = URI(url).toURL()
            .openConnection()
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS
        connection.setRequestProperty(/* key = */ "Authorization", /* value = */ "Basic $credentials")
        return try {
            connection.inputStream
                .use { stream -> stream.readBytes() }
        } catch (expected: FileNotFoundException) {
            // 404 у HTTP и отсутствующий файл у file: — такой версии нет, это не сбой.
            null
        } catch (error: IOException) {
            throw TaskError.Failure(message = NO_ACCESS, cause = error)
        }
    }
}

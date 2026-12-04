package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Разбор ответов `gh api` в DTO. GitHub отдаёт десятки полей, DTO читает только свои — лишние ключи пропускаются.
 * Свой экземпляр, не `Json` файла `.claude/settings.json`: тот настроен на печать с отступом.
 */
object GitHubJson {

    val format: Json = Json { ignoreUnknownKeys = true }

    /** [text] — в DTO по [deserializer]; ответ не по DTO — сбой с текстом kotlinx: в нём поле и путь. */
    fun <T> decode(deserializer: DeserializationStrategy<T>, text: String): T {
        return try {
            format.decodeFromString(deserializer, text)
        } catch (error: SerializationException) {
            throw TaskError.Failure(message = "gh: ответ не по формату — ${error.message}", cause = error)
        }
    }
}

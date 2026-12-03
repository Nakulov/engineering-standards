package io.github.nakulov.standards.task.github

import kotlinx.serialization.json.Json

/**
 * Разбор ответов `gh api` в DTO. GitHub отдаёт десятки полей, DTO читает только свои — лишние ключи пропускаются.
 * Свой экземпляр, не `Json` файла `.claude/settings.json`: тот настроен на печать с отступом.
 */
object GitHubJson {

    val format: Json = Json { ignoreUnknownKeys = true }
}

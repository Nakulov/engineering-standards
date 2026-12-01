package io.github.nakulov.standards.setup

import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText

private const val MANIFEST = ".claude-plugin/plugin.json"
private const val STANDARD_NAME = "\"name\": \"engineering-standards\""

/**
 * Корень репозитория самого стандарта, в котором лежит [directory]: ближайшая папка вверх с манифестом плагина
 * engineering-standards; не стандарт — `null`. В нём плагин сессии — сам репозиторий (`claude --plugin-dir .`).
 */
fun findStandardRepository(directory: Path): Path? {
    return generateSequence(directory) { folder -> folder.parent }
        .map { folder -> folder.resolve(MANIFEST) }
        .firstOrNull { manifest -> manifest.isRegularFile() && STANDARD_NAME in manifest.readText() }
        ?.parent
        ?.parent
}

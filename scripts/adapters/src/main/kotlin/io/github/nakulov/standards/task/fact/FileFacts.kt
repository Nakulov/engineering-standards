package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.FileFactSource
import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val NOT_INSTALLED = "нет в установке task — переустановите"
private const val GITIGNORE = ".gitignore"
private const val GITIGNORE_TEMPLATE = "templates/project/gitignore"

/**
 * Факты файлов для шагов `setup`: файлы проекта — от корня репозитория папки `-C`, эталоны — шаблоны папки
 * установки. Нет файла проекта — `null`; нет шаблона в установке или файл не читается — сбой: решать по неполным
 * фактам нельзя. Эталон читается на каждом проходе шага: файлы маленькие, кеш — лишнее состояние.
 */
class FileFacts
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
    private val launch: Launch,
) : FileFactSource {

    override fun getGitignore(): GitignoreFacts {
        val current = readOrNull(getRoot().resolve(GITIGNORE))
        return GitignoreFacts(block = readTemplate(GITIGNORE_TEMPLATE), current = current)
    }

    private fun getRoot(): Path {
        return fileSystem.getPath(repository.root())
    }

    private fun readTemplate(path: String): String {
        val file = launch.pluginRoot
            .resolve(path)
        return readOrNull(file) ?: throw TaskError.Failure(message = "$path: $NOT_INSTALLED")
    }

    private fun readOrNull(file: Path): String? {
        if (file.notExists()) return null
        return try {
            file.readText()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
        }
    }
}

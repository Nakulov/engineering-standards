package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.FileFactSource
import io.github.nakulov.standards.setup.FileCopy
import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.setup.StandardFilesFacts
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val NOT_INSTALLED = "нет в установке task — переустановите"
private const val GITIGNORE = ".gitignore"
private const val GITIGNORE_TEMPLATE = "templates/project/gitignore"
private const val ISSUE_TEMPLATES = ".github/ISSUE_TEMPLATE"
private const val ISSUE_TEMPLATES_SOURCE = "templates/github/ISSUE_TEMPLATE"

// Пары «шаблон установки → файл проекта»: копии стандарта проект не правит.
private val STANDARD_COPIES = listOf(
    "templates/github/pull_request_template.md" to ".github/pull_request_template.md",
    "templates/project/editorconfig" to ".editorconfig",
)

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

    override fun getStandardFiles(): StandardFilesFacts {
        val root = getRoot()
        val templates = listTemplateNames(ISSUE_TEMPLATES_SOURCE)
            .map { name -> "$ISSUE_TEMPLATES_SOURCE/$name" to "$ISSUE_TEMPLATES/$name" }
        val issueTemplates = listFileNames(root.resolve(ISSUE_TEMPLATES))
            .map { name -> "$ISSUE_TEMPLATES/$name" }
        return StandardFilesFacts(
            copies = (templates + STANDARD_COPIES).map { pair -> makeCopy(root, pair) },
            issueTemplates = issueTemplates,
        )
    }

    private fun getRoot(): Path {
        return fileSystem.getPath(repository.root())
    }

    private fun makeCopy(root: Path, pair: Pair<String, String>): FileCopy {
        val (source, target) = pair
        return FileCopy(
            target = target,
            standard = readTemplate(source),
            current = readOrNull(root.resolve(target)),
        )
    }

    // Папки шаблонов нет в установке — установка неполная: без сбоя копии шаблонов молча пропали бы.
    private fun listTemplateNames(path: String): List<String> {
        val folder = launch.pluginRoot
            .resolve(path)
        if (!folder.isDirectory()) throw TaskError.Failure(message = "$path: $NOT_INSTALLED")
        return listFileNames(folder)
    }

    private fun listFileNames(folder: Path): List<String> {
        if (!folder.isDirectory()) return emptyList()
        return folder.listDirectoryEntries()
            .filter { file -> file.isRegularFile() }
            .map { file -> file.name }
            .sorted()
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

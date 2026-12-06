package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.FileFactSource
import io.github.nakulov.standards.setup.FileCopy
import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.setup.PythonConfigFacts
import io.github.nakulov.standards.setup.StandardFilesFacts
import io.github.nakulov.standards.setup.TaskLinkFacts
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.newtask.IssueTemplate
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val NOT_INSTALLED = "нет в установке task — переустановите"
private const val GITIGNORE = ".gitignore"
private const val GITIGNORE_TEMPLATE = "templates/project/gitignore"
private const val ISSUE_TEMPLATES = IssueTemplate.FOLDER
private const val MARKDOWN = ".md"
private const val ISSUE_TEMPLATES_SOURCE = "templates/github/ISSUE_TEMPLATE"

// Пары «шаблон установки → файл проекта»: копии стандарта проект не правит.
private val STANDARD_COPIES = listOf(
    "templates/github/pull_request_template.md" to ".github/pull_request_template.md",
    "templates/project/editorconfig" to ".editorconfig",
)
private const val PYTHON_FILES = "*.py"
private const val RUFF_CONFIG = "ruff.toml"
private const val RUFF_DOTFILE = ".ruff.toml"
private const val PYPROJECT = "pyproject.toml"

// Копии стандарта Python — проект их не правит; заготовки — его: в них настройки и порог покрытия проекта.
private val PYTHON_COPIES = listOf(
    "templates/project/ruff-standard.toml" to "ruff-standard.toml",
    "templates/project/pytest.ini" to "pytest.ini",
)
private val PYTHON_SEEDS = listOf(
    "templates/project/ruff.toml" to RUFF_CONFIG,
    "templates/project/coveragerc" to ".coveragerc",
)

/**
 * Факты файлов для шагов `setup` и текст файла для решений команд: файлы проекта — от корня репозитория папки
 * `-C`, эталоны — шаблоны папки установки. Нет файла проекта — `null`; нет шаблона в установке или файл не читается —
 * сбой: решать по неполным фактам нельзя. Эталон читается на каждом проходе шага: файлы маленькие,
 * кеш — лишнее состояние.
 */
// Ссылку собирает LinkFacts, список файлов папки — listFileNames: в классе 11 функций — порог TooManyFunctions
// (allowedFunctionsPerClass).
class FileFacts
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
    private val launch: Launch,
    private val links: LinkFacts,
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

    // Python не в проекте — файлы не читаются: решение их не смотрит.
    override fun getPythonConfig(): PythonConfigFacts {
        if (repository.trackedPaths(PYTHON_FILES).isEmpty()) {
            return PythonConfigFacts(
                hasPythonFiles = false,
                copies = emptyList(),
                seeds = emptyList(),
                hasRuffDotfile = false,
            )
        }
        val root = getRoot()
        return PythonConfigFacts(
            hasPythonFiles = true,
            copies = PYTHON_COPIES.map { pair -> makeCopy(root, pair) },
            seeds = PYTHON_SEEDS.map { pair -> makeCopy(root, pair) },
            hasRuffDotfile = root.resolve(RUFF_DOTFILE)
                .isRegularFile(),
            ruffConfig = readOrNull(root.resolve(RUFF_CONFIG)),
            pyproject = readOrNull(root.resolve(PYPROJECT)),
        )
    }

    override fun getTaskLink(): TaskLinkFacts {
        return links.getTaskLink()
    }

    override fun getIssueTemplateTypes(): List<String> {
        val folder = getRoot()
            .resolve(ISSUE_TEMPLATES)
        return listFileNames(folder)
            .filter { name -> name.endsWith(MARKDOWN) }
            .map { name -> name.removeSuffix(MARKDOWN) }
    }

    // resolve оставляет абсолютный путь как есть: файл частей — от папки -C, его путь уже абсолютный.
    override fun findFileText(path: String): String? {
        return readOrNull(file = getRoot().resolve(path))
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

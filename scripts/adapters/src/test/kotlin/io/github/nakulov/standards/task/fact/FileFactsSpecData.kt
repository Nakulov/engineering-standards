package io.github.nakulov.standards.task.fact

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.setup.FileCopy
import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.setup.PythonConfigFacts
import io.github.nakulov.standards.setup.StandardFilesFacts
import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val FACTS_PLUGIN_ROOT = "/install"
const val FACTS_HOME = "/home/u"
const val FACTS_TEMP = "/tmp"
const val FACTS_PATH = "/home/u/.local/bin:/usr/bin"
const val FACTS_GITIGNORE_TEMPLATE = "/install/templates/project/gitignore"
const val FACTS_PROJECT_GITIGNORE = "/repo/.gitignore"
const val FACTS_BLOCK = "build/\n"
const val FACTS_GITIGNORE = "*.log\n"
const val NO_GITIGNORE_TEMPLATE_MESSAGE = "templates/project/gitignore: нет в установке task — переустановите"
const val UNREADABLE_GITIGNORE_MESSAGE = "/repo/.gitignore: не прочитан — проверьте права"

fun makeFactsFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

fun makeFactsLaunch(fileSystem: FileSystem): Launch {
    return Launch(
        directory = fileSystem.getPath(ROOT),
        debug = false,
        home = fileSystem.getPath(FACTS_HOME),
        path = FACTS_PATH,
        tempDirectory = fileSystem.getPath(FACTS_TEMP),
        pluginRoot = fileSystem.getPath(FACTS_PLUGIN_ROOT),
    )
}

// Файл с текстом и папками над ним — в установке или в проекте.
fun makeFactsFile(
    fileSystem: FileSystem,
    path: String,
    text: String,
): Path {
    val file = fileSystem.getPath(path)
    file.parent
        .createDirectories()
    file.writeText(text)
    return file
}

// Папка на месте файла: файл есть, но не читается.
fun makeFactsFolder(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
        .createDirectories()
}

fun makeMissingGitignoreFacts(): GitignoreFacts {
    return GitignoreFacts(block = FACTS_BLOCK)
}

fun makeProjectGitignoreFacts(): GitignoreFacts {
    return GitignoreFacts(block = FACTS_BLOCK, current = FACTS_GITIGNORE)
}

const val FACTS_TEMPLATE = "# Баг\n"
const val FACTS_PR_TEMPLATE = "## Что сделано\n"
const val FACTS_EDITORCONFIG = "root = true\n"
const val FACTS_OLD_EDITORCONFIG = "root = false\n"
const val FACTS_ISSUE_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
const val FACTS_FOREIGN_TEMPLATE = ".github/ISSUE_TEMPLATE/custom.md"
const val FACTS_PULL_REQUEST_TEMPLATE = ".github/pull_request_template.md"
const val FACTS_EDITORCONFIG_FILE = ".editorconfig"
const val NO_ISSUE_TEMPLATES_MESSAGE = "templates/github/ISSUE_TEMPLATE: нет в установке task — переустановите"

// Шаблоны копий стандарта в папке установки.
fun makeStandardInstallation(fileSystem: FileSystem): Path {
    makeFactsFile(
        fileSystem,
        path = "/install/templates/github/ISSUE_TEMPLATE/bug.md",
        text = FACTS_TEMPLATE,
    )
    makeFactsFile(
        fileSystem,
        path = "/install/templates/github/pull_request_template.md",
        text = FACTS_PR_TEMPLATE,
    )
    return makeFactsFile(
        fileSystem,
        path = "/install/templates/project/editorconfig",
        text = FACTS_EDITORCONFIG,
    )
}

// Проект: шаблон задачи совпадает, свой шаблон задачи, .editorconfig отличается, шаблона PR нет.
fun makeStandardProject(fileSystem: FileSystem): Path {
    makeFactsFile(
        fileSystem,
        path = "/repo/.github/ISSUE_TEMPLATE/bug.md",
        text = FACTS_TEMPLATE,
    )
    makeFactsFile(
        fileSystem,
        path = "/repo/.github/ISSUE_TEMPLATE/custom.md",
        text = FACTS_TEMPLATE,
    )
    return makeFactsFile(
        fileSystem,
        path = "/repo/.editorconfig",
        text = FACTS_OLD_EDITORCONFIG,
    )
}

fun makeProjectStandardFilesFacts(): StandardFilesFacts {
    return StandardFilesFacts(
        copies = listOf(
            FileCopy(
                target = FACTS_ISSUE_TEMPLATE,
                standard = FACTS_TEMPLATE,
                current = FACTS_TEMPLATE,
            ),
            FileCopy(target = FACTS_PULL_REQUEST_TEMPLATE, standard = FACTS_PR_TEMPLATE),
            FileCopy(
                target = FACTS_EDITORCONFIG_FILE,
                standard = FACTS_EDITORCONFIG,
                current = FACTS_OLD_EDITORCONFIG,
            ),
        ),
        issueTemplates = listOf(FACTS_ISSUE_TEMPLATE, FACTS_FOREIGN_TEMPLATE),
    )
}

fun makeBareStandardFilesFacts(): StandardFilesFacts {
    return StandardFilesFacts(
        copies = listOf(
            FileCopy(target = FACTS_ISSUE_TEMPLATE, standard = FACTS_TEMPLATE),
            FileCopy(target = FACTS_PULL_REQUEST_TEMPLATE, standard = FACTS_PR_TEMPLATE),
            FileCopy(target = FACTS_EDITORCONFIG_FILE, standard = FACTS_EDITORCONFIG),
        ),
        issueTemplates = emptyList(),
    )
}

const val FACTS_PYTHON_PATTERN = "*.py"
const val FACTS_PYTHON_STANDARD = "line-length = 120\n"
const val FACTS_RUFF_CONFIG = "extend = \"ruff-standard.toml\"\n"

fun makePythonPaths(): List<String> {
    return listOf(element = "app/main.py")
}

// Шаблоны Python в папке установки.
fun makePythonInstallation(fileSystem: FileSystem): Path {
    makeFactsFile(
        fileSystem,
        path = "/install/templates/project/ruff-standard.toml",
        text = FACTS_PYTHON_STANDARD,
    )
    makeFactsFile(
        fileSystem,
        path = "/install/templates/project/pytest.ini",
        text = FACTS_PYTHON_STANDARD,
    )
    makeFactsFile(
        fileSystem,
        path = "/install/templates/project/ruff.toml",
        text = FACTS_PYTHON_STANDARD,
    )
    return makeFactsFile(
        fileSystem,
        path = "/install/templates/project/coveragerc",
        text = FACTS_PYTHON_STANDARD,
    )
}

// Проект: свой ruff.toml и рядом .ruff.toml; копий, .coveragerc и pyproject.toml нет.
fun makePythonProject(fileSystem: FileSystem): Path {
    makeFactsFile(
        fileSystem,
        path = "/repo/ruff.toml",
        text = FACTS_RUFF_CONFIG,
    )
    return makeFactsFile(
        fileSystem,
        path = "/repo/.ruff.toml",
        text = FACTS_RUFF_CONFIG,
    )
}

fun makeNoPythonConfigFacts(): PythonConfigFacts {
    return PythonConfigFacts(
        hasPythonFiles = false,
        copies = emptyList(),
        seeds = emptyList(),
        hasRuffDotfile = false,
    )
}

fun makeProjectPythonConfigFacts(): PythonConfigFacts {
    return PythonConfigFacts(
        hasPythonFiles = true,
        copies = listOf(
            FileCopy(target = "ruff-standard.toml", standard = FACTS_PYTHON_STANDARD),
            FileCopy(target = "pytest.ini", standard = FACTS_PYTHON_STANDARD),
        ),
        seeds = listOf(
            FileCopy(
                target = "ruff.toml",
                standard = FACTS_PYTHON_STANDARD,
                current = FACTS_RUFF_CONFIG,
            ),
            FileCopy(target = ".coveragerc", standard = FACTS_PYTHON_STANDARD),
        ),
        hasRuffDotfile = true,
        ruffConfig = FACTS_RUFF_CONFIG,
    )
}

fun makeIssueTypeProject(fileSystem: FileSystem): Path {
    makeFactsFile(
        fileSystem,
        path = "/repo/.github/ISSUE_TEMPLATE/task.md",
        text = FACTS_TEMPLATE,
    )
    makeFactsFile(
        fileSystem,
        path = "/repo/.github/ISSUE_TEMPLATE/bug.md",
        text = FACTS_TEMPLATE,
    )
    return makeFactsFile(
        fileSystem,
        path = "/repo/.github/ISSUE_TEMPLATE/config.yml",
        text = FACTS_TEMPLATE,
    )
}

fun makeIssueTypes(): List<String> {
    return listOf("bug", "task")
}

const val TEXT_FILE_PLAN = "plans/groomed-plan-core.md"
const val TEXT_FILE_PLAN_PATH = "/repo/plans/groomed-plan-core.md"
const val TEXT_FILE_PLAN_TEXT = "# Команды groomed и plan по схеме ядра\n"
const val TEXT_FILE_PARTS_PATH = "/tmp/parts.md"
const val TEXT_FILE_PARTS_TEXT = "## Отклонено\n- вариант — причина\n"
const val TEXT_FILE_UNREADABLE_MESSAGE = "/repo/plans/groomed-plan-core.md: не прочитан — проверьте права"

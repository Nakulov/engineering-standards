package io.github.nakulov.standards.setup

import io.github.nakulov.standards.task.cli.SystemConsole
import io.github.nakulov.standards.task.cli.findPluginRoot
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.shell.ProcessShell
import java.io.File
import java.nio.file.FileSystems
import kotlin.system.exitProcess

private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val GITIGNORE = "templates/project/gitignore"

/**
 * Точка входа `setup`. Шаблоны — от корня из `TASK_PLUGIN_ROOT`, если он задан, иначе от папки установки task
 * ([findPluginRoot]). Репозиторий — текущая папка. Порядок шагов: сначала файлы (в том числе `.claude/settings.json` —
 * подключение плагина, #43) — первый коммит пустого репозитория берёт их, затем ветка — защита и доска ставятся на
 * существующую `dev`; последним — `~/.local/bin/task`: шаг машины, не репозитория (#43).
 */
fun main(args: Array<String>) {
    exitProcess(runSetup(File(System.getProperty(/* key = */ "user.dir")), args.toList()))
}

/**
 * `setup` в папке [directory]: отдельной точкой входа (`scripts/setup`) или подкомандой `task setup` — тогда папка
 * из `-C`. Результат — код выхода.
 */
fun runSetup(directory: File, args: List<String>): Int {
    val shell = ProcessShell(directory)
    val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
    val location = Setup::class.java
        .protectionDomain
        .codeSource
        .location
    val jar = File(location.toURI()).path
    val pluginRoot = File(findPluginRoot(System.getenv(/* name = */ "TASK_PLUGIN_ROOT"), jar))
    val setup = Setup(
        environment = Environment(gitHub),
        steps = makeSteps(
            gitHub = gitHub,
            git = Git(shell),
            pluginRoot = pluginRoot,
            directory = directory,
        ),
        console = SystemConsole,
        debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
    )
    return setup.run(args)
}

private fun makeSteps(
    gitHub: GitHub,
    git: Git,
    pluginRoot: File,
    directory: File,
): List<Setup.Step> {
    val scratch = File(System.getProperty(/* key = */ "java.io.tmpdir"), /* child = */ "engineering-standards")
    val labels = Labels.parse(text = File(pluginRoot, LABELS).readText(), file = LABELS)
    val board = BoardSetup.parse(text = File(pluginRoot, BOARD).readText(), file = BOARD)
    // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его по
    // совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
    val sessionPlugin = findStandardRepository(directory.toPath())?.toFile() ?: pluginRoot
    return listOf(
        StandardFiles(git = git, pluginRoot = pluginRoot),
        PythonConfig(git = git, pluginRoot = pluginRoot),
        GitignoreBlock(git = git, block = File(pluginRoot, GITIGNORE).readText()),
        PluginSettings(git = git, pluginRoot = sessionPlugin),
        InitialBranch(
            gitHub = gitHub,
            git = git,
            files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
        ),
        RepositorySettings(gitHub),
        Rulesets(gitHub = gitHub, scratch = scratch),
        Labels(gitHub = gitHub, standard = labels),
        BoardSetup(gitHub = gitHub, template = board, scratch = scratch),
        TaskLink(
            home = FileSystems.getDefault()
                .getPath(System.getProperty(/* key = */ "user.home")),
            path = System.getenv(/* name = */ "PATH")
                .orEmpty(),
        ),
    )
}

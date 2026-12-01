package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.setup.BoardSetup
import io.github.nakulov.standards.setup.Environment
import io.github.nakulov.standards.setup.GitignoreBlock
import io.github.nakulov.standards.setup.InitialBranch
import io.github.nakulov.standards.setup.Labels
import io.github.nakulov.standards.setup.PluginSettings
import io.github.nakulov.standards.setup.PythonConfig
import io.github.nakulov.standards.setup.RepositorySettings
import io.github.nakulov.standards.setup.Rulesets
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.StandardFiles
import io.github.nakulov.standards.setup.TaskLink
import io.github.nakulov.standards.setup.findStandardRepository
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.command.CheckRunner
import io.github.nakulov.standards.task.command.CommitCommand
import io.github.nakulov.standards.task.command.DoneCommand
import io.github.nakulov.standards.task.command.FinalCommand
import io.github.nakulov.standards.task.command.GroomedCommand
import io.github.nakulov.standards.task.command.NewCommand
import io.github.nakulov.standards.task.command.PlanArchive
import io.github.nakulov.standards.task.command.PlanCommand
import io.github.nakulov.standards.task.command.PrCommand
import io.github.nakulov.standards.task.command.Publisher
import io.github.nakulov.standards.task.command.StageCommand
import io.github.nakulov.standards.task.command.StartCommand
import io.github.nakulov.standards.task.command.WorktreeFiles
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.install.UpdateCommand
import io.github.nakulov.standards.task.install.UrlDownload
import io.github.nakulov.standards.task.shell.ProcessShell
import io.github.nakulov.standards.task.shell.Shell
import java.io.File
import java.nio.file.FileSystems
import kotlin.system.exitProcess

private const val SETUP = "setup"
private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val GITIGNORE = "templates/project/gitignore"

/**
 * Точка входа `task`. Шаблоны плагина — от папки установки ([findPluginRoot]); `setup` — подкоманда со своими кодами
 * выхода. Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]).
 */
fun main(args: Array<String>) {
    val invocation = try {
        WorkingDirectory(current = File(System.getProperty(/* key = */ "user.dir"))).split(args.toList())
    } catch (error: TaskError) {
        val message = error.message
            .orEmpty()
        SystemConsole.error(message)
        exitProcess(error.exitCode)
    }
    val location = Task::class.java
        .protectionDomain
        .codeSource
        .location
    val pluginRoot = File(findPluginRoot(File(location.toURI()).path))
    // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
    val command = invocation.args
        .firstOrNull()
    if (command == SETUP) {
        val code = runSetup(
            directory = invocation.directory,
            pluginRoot = pluginRoot,
            args = invocation.args
                .drop(n = 1),
        )
        exitProcess(code)
    }
    val task = Task(
        commands = makeCommands(invocation.directory, pluginRoot),
        console = SystemConsole,
        debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
    )
    exitProcess(task.run(invocation.args))
}

private fun runSetup(
    directory: File,
    pluginRoot: File,
    args: List<String>,
): Int {
    val shell = ProcessShell(directory)
    val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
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
        BoardSetup(
            gitHub = gitHub,
            template = board,
            scratch = scratch,
        ),
        TaskLink(
            home = FileSystems.getDefault()
                .getPath(System.getProperty(/* key = */ "user.home")),
            path = System.getenv(/* name = */ "PATH")
                .orEmpty(),
        ),
    )
}

private fun makeCommands(directory: File, pluginRoot: File): Map<String, Command> {
    val shell = ProcessShell(directory)
    val pause = { millis: Long -> Thread.sleep(millis) }
    val gitHub = GitHub(shell, pause)
    val git = Git(shell)
    val issues = Issues(gitHub)
    val board = Board(gitHub, pause)
    val pullRequests = PullRequests(gitHub)
    val publisher = makePublisher(
        shell = shell,
        git = git,
        issues = issues,
        pullRequests = pullRequests,
    )
    val stageTemplate = File(pluginRoot, /* child = */ "templates/github/stage.md")
    val flow = makeFlowCommands(
        git = git,
        issues = issues,
        board = board,
        pullRequests = pullRequests,
        publisher = publisher,
    )
    return flow + mapOf(
        "stage" to StageCommand(gitHub, stageTemplate),
        "new" to NewCommand(
            git = git,
            issues = issues,
            board = board,
        ),
        "commit" to CommitCommand(git, directory),
        "groomed" to GroomedCommand(issues, board),
        "plan" to PlanCommand(
            git = git,
            issues = issues,
            board = board,
            directory = directory,
        ),
        "update" to makeUpdateCommand(shell),
    )
}

// Команды цикла задачи: от start до final.
private fun makeFlowCommands(
    git: Git,
    issues: Issues,
    board: Board,
    pullRequests: PullRequests,
    publisher: Publisher,
): Map<String, Command> {
    return mapOf(
        "start" to StartCommand(
            git = git,
            issues = issues,
            board = board,
            files = WorktreeFiles(git),
        ),
        "pr" to PrCommand(
            git = git,
            issues = issues,
            board = board,
            pullRequests = pullRequests,
            publisher = publisher,
        ),
        "done" to DoneCommand(
            git = git,
            issues = issues,
            board = board,
        ),
        "final" to FinalCommand(
            git = git,
            issues = issues,
            board = board,
            publisher = publisher,
        ),
    )
}

private fun makePublisher(
    shell: Shell,
    git: Git,
    issues: Issues,
    pullRequests: PullRequests,
): Publisher {
    return Publisher(
        git = git,
        issues = issues,
        pullRequests = pullRequests,
        checks = CheckRunner(shell),
        archive = PlanArchive(git),
    )
}

private fun makeUpdateCommand(shell: Shell): UpdateCommand {
    val home = FileSystems.getDefault()
        .getPath(System.getProperty(/* key = */ "user.home"))
    return UpdateCommand(
        installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY)),
        token = GitHubToken(home, shell),
        download = UrlDownload(),
    )
}

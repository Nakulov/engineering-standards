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
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommand
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.install.UpdateCommand
import io.github.nakulov.standards.task.install.UrlDownload
import io.github.nakulov.standards.task.pause.ThreadPause
import io.github.nakulov.standards.task.shell.ProcessShell
import io.github.nakulov.standards.task.shell.Shell
import java.io.File
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.system.exitProcess

private const val SETUP = "setup"
private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val GITIGNORE = "templates/project/gitignore"
private const val STAGE = "templates/github/stage.md"
private const val DEBUG_ON = "1"

/**
 * Точка входа `task`. Шаблоны плагина — от папки установки ([findPluginRoot]); `setup` — подкоманда со своими кодами
 * выхода. Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]).
 */
fun main(args: Array<String>) {
    val launch = readLaunch()
    val invocation = try {
        WorkingDirectory(current = launch.directory.toFile()).split(args.toList())
    } catch (error: TaskError) {
        val message = error.message
            .orEmpty()
        SystemConsole(out = System.out, err = System.err).error(message)
        exitProcess(error.exitCode)
    }
    // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
    val command = invocation.args
        .firstOrNull()
    if (command == SETUP) {
        val code = runSetup(
            launch,
            directory = invocation.directory,
            args = invocation.args
                .drop(n = 1),
        )
        exitProcess(code)
    }
    val task = Task(
        commands = makeCommands(launch, invocation.directory),
        console = SystemConsole(out = System.out, err = System.err),
        debug = launch.debug,
    )
    exitProcess(task.run(invocation.args))
}

// Точка входа — единственное место, где программа читает окружение JVM: дальше она видит только Launch.
@Suppress("ForbiddenMethodCall")
private fun readLaunch(): Launch {
    val jar = Task::class.java
        .protectionDomain
        .codeSource
        .location
        .toURI()
    val jarPath = Path.of(jar)
    return Launch(
        directory = Path.of(System.getProperty(/* key = */ "user.dir")),
        debug = System.getenv(/* name = */ "TASK_DEBUG") == DEBUG_ON,
        home = Path.of(System.getProperty(/* key = */ "user.home")),
        path = System.getenv(/* name = */ "PATH")
            .orEmpty(),
        tempDirectory = Path.of(System.getProperty(/* key = */ "java.io.tmpdir")),
        pluginRoot = Path.of(findPluginRoot(jarPath.toString())),
    )
}

private fun readTemplate(launch: Launch, path: String): String {
    return launch.pluginRoot
        .resolve(path)
        .readText()
}

// Git :scripts — фасад частей :adapters, пока команды не переведены на факты и действия.
private fun makeGit(shell: Shell, fileSystem: FileSystem): Git {
    val command = GitCommand(shell)
    val repository = GitRepository(command, fileSystem)
    return Git(
        repository = repository,
        branches = GitBranches(command),
        branchBase = GitBranchBase(command),
        remote = GitRemote(command),
        commits = GitCommits(
            command,
            repository,
            fileSystem,
        ),
        worktrees = GitWorktrees(
            command,
            repository,
            fileSystem,
        ),
    )
}

private fun runSetup(
    launch: Launch,
    directory: File,
    args: List<String>,
): Int {
    val path = directory.toPath()
    val shell = ProcessShell(path)
    val gitHub = GitHub(shell, pause = ThreadPause())
    val setup = Setup(
        environment = Environment(gitHub),
        steps = makeSteps(
            gitHub = gitHub,
            git = makeGit(shell, fileSystem = path.fileSystem),
            launch = launch,
            directory = directory,
        ),
        console = SystemConsole(out = System.out, err = System.err),
        debug = launch.debug,
    )
    return setup.run(args)
}

private fun makeSteps(
    gitHub: GitHub,
    git: Git,
    launch: Launch,
    directory: File,
): List<Setup.Step> {
    val pluginRoot = launch.pluginRoot
        .toFile()
    val scratch = launch.getScratchDirectory()
        .toFile()
    val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
    val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
    // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его по
    // совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
    val sessionPlugin = findStandardRepository(directory.toPath())?.toFile() ?: pluginRoot
    return listOf(
        StandardFiles(git, pluginRoot),
        PythonConfig(git, pluginRoot),
        GitignoreBlock(git, block = readTemplate(launch, path = GITIGNORE)),
        PluginSettings(git, pluginRoot = sessionPlugin),
        InitialBranch(
            gitHub,
            git,
            files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
        ),
        RepositorySettings(gitHub),
        Rulesets(gitHub, scratch),
        Labels(gitHub, standard = labels),
        BoardSetup(
            gitHub,
            template = board,
            scratch,
        ),
        TaskLink(home = launch.home, path = launch.path),
    )
}

private fun makeCommands(launch: Launch, directory: File): Map<String, Command> {
    val path = directory.toPath()
    val shell = ProcessShell(path)
    val pause = ThreadPause()
    val gitHub = GitHub(shell, pause)
    val git = makeGit(shell, fileSystem = path.fileSystem)
    val issues = Issues(gitHub)
    val board = Board(gitHub, pause)
    val pullRequests = PullRequests(gitHub)
    val publisher = makePublisher(
        shell = shell,
        git = git,
        issues = issues,
        pullRequests = pullRequests,
    )
    val flow = makeFlowCommands(
        git = git,
        issues = issues,
        board = board,
        pullRequests = pullRequests,
        publisher = publisher,
    )
    return flow + mapOf(
        "stage" to makeStageCommand(gitHub, launch.pluginRoot),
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
        "update" to makeUpdateCommand(shell, launch.home),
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

private fun makeStageCommand(gitHub: GitHub, pluginRoot: Path): StageCommand {
    val template = pluginRoot
        .resolve(STAGE)
        .toFile()
    return StageCommand(gitHub, template)
}

private fun makeUpdateCommand(shell: Shell, home: Path): UpdateCommand {
    return UpdateCommand(
        installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY)),
        token = GitHubToken(home, shell),
        download = UrlDownload(),
    )
}

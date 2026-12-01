package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.setup.runSetup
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

/**
 * Точка входа `task`. Шаблоны плагина — от корня из `TASK_PLUGIN_ROOT`, если он задан, иначе от папки установки
 * ([findPluginRoot]). Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]).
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
    // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
    val command = invocation.args
        .firstOrNull()
    if (command == SETUP) {
        exitProcess(runSetup(invocation.directory, invocation.args.drop(n = 1)))
    }
    val location = Task::class.java
        .protectionDomain
        .codeSource
        .location
    val jar = File(location.toURI()).path
    val pluginRoot = File(findPluginRoot(System.getenv(/* name = */ "TASK_PLUGIN_ROOT"), jar))
    val task = Task(
        commands = makeCommands(invocation.directory, pluginRoot),
        console = SystemConsole,
        debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
    )
    exitProcess(task.run(invocation.args))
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
    return mapOf(
        "start" to StartCommand(git = git, issues = issues, board = board, files = WorktreeFiles(git)),
        "pr" to PrCommand(
            git = git,
            issues = issues,
            board = board,
            pullRequests = pullRequests,
            publisher = publisher,
        ),
        "done" to DoneCommand(git, issues, board),
        "final" to FinalCommand(git = git, issues = issues, board = board, publisher = publisher),
        "stage" to StageCommand(gitHub, stageTemplate),
        "new" to NewCommand(git, issues, board),
        "commit" to CommitCommand(git, directory),
        "groomed" to GroomedCommand(issues, board),
        "plan" to PlanCommand(git = git, issues = issues, board = board, directory = directory),
        "update" to makeUpdateCommand(shell),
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

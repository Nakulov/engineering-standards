package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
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
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path
import kotlin.io.path.readText

private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val GITIGNORE = "templates/project/gitignore"

/** `setup` со шагами стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`. */
@Module
object SetupModule {

    @Provides
    fun provideSetup(
        gitHub: GitHub,
        steps: List<@JvmSuppressWildcards Setup.Step>,
        console: Console,
        launch: Launch,
    ): Setup {
        return Setup(
            environment = Environment(gitHub),
            steps = steps,
            console = console,
            debug = launch.debug,
        )
    }

    @Provides
    fun provideSteps(
        gitHub: GitHub,
        git: Git,
        launch: Launch,
        @TaskDirectory directory: Path,
    ): List<@JvmSuppressWildcards Setup.Step> {
        val pluginRoot = launch.pluginRoot
            .toFile()
        val scratch = launch.getScratchDirectory()
            .toFile()
        val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
        val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
        // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его
        // по совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
        val sessionPlugin = findStandardRepository(directory)?.toFile() ?: pluginRoot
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

    private fun readTemplate(launch: Launch, path: String): String {
        return launch.pluginRoot
            .resolve(path)
            .readText()
    }
}

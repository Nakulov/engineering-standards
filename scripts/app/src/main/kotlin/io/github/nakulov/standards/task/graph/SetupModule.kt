package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.BoardSetup
import io.github.nakulov.standards.setup.InitialBranch
import io.github.nakulov.standards.setup.Labels
import io.github.nakulov.standards.setup.PluginSettings
import io.github.nakulov.standards.setup.RepositorySettings
import io.github.nakulov.standards.setup.Rulesets
import io.github.nakulov.standards.setup.decideGitignoreBlock
import io.github.nakulov.standards.setup.decidePythonConfig
import io.github.nakulov.standards.setup.decideStandardFiles
import io.github.nakulov.standards.setup.decideTaskLink
import io.github.nakulov.standards.setup.findStandardRepository
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.fact.TaskProgram
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.setup.SetupEntry
import io.github.nakulov.standards.task.setup.SetupRunner
import io.github.nakulov.standards.task.setup.SetupStep
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path
import kotlin.io.path.readText

private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val PROGRAM = "bin/task"

/**
 * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
 * Порядок списка — порядок шагов.
 * Перевод шага на схему ядра — замена `Legacy(…)` на вызов `create…Entry()` на том же месте.
 */
@Module
object SetupModule {

    @Provides
    fun provideSetupRunner(
        facts: FactSource,
        entries: List<@JvmSuppressWildcards SetupEntry>,
        executor: ActionExecutor,
        console: Console,
    ): SetupRunner {
        return SetupRunner(
            facts = facts,
            entries = entries,
            executor = executor,
            console = console,
        )
    }

    @Provides
    fun provideEntries(
        gitHub: GitHub,
        git: Git,
        launch: Launch,
        @TaskDirectory directory: Path,
    ): List<@JvmSuppressWildcards SetupEntry> {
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
            createStandardFilesEntry(),
            createPythonConfigEntry(),
            createGitignoreEntry(),
            SetupEntry.Legacy(PluginSettings(git, pluginRoot = sessionPlugin)),
            SetupEntry.Legacy(
                InitialBranch(
                    gitHub,
                    git,
                    files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
                ),
            ),
            SetupEntry.Legacy(RepositorySettings(gitHub)),
            SetupEntry.Legacy(Rulesets(gitHub, scratch)),
            SetupEntry.Legacy(Labels(gitHub, standard = labels)),
            SetupEntry.Legacy(
                BoardSetup(
                    gitHub,
                    template = board,
                    scratch,
                ),
            ),
            createTaskLinkEntry(),
        )
    }

    @Provides
    @TaskProgram
    fun provideTaskProgram(launch: Launch): Path {
        return launch.home
            .resolve(TaskInstallation.DIRECTORY)
            .resolve(PROGRAM)
    }

    private fun readTemplate(launch: Launch, path: String): String {
        return launch.pluginRoot
            .resolve(path)
            .readText()
    }

    private fun createStandardFilesEntry(): SetupEntry {
        return SetupEntry.Core(
            step = SetupStep { facts ->
                facts.getStandardFiles()
                    .decideStandardFiles()
            },
        )
    }

    private fun createPythonConfigEntry(): SetupEntry {
        return SetupEntry.Core(
            step = SetupStep { facts ->
                facts.getPythonConfig()
                    .decidePythonConfig()
            },
        )
    }

    private fun createGitignoreEntry(): SetupEntry {
        return SetupEntry.Core(
            step = SetupStep { facts ->
                facts.getGitignore()
                    .decideGitignoreBlock()
            },
        )
    }

    private fun createTaskLinkEntry(): SetupEntry {
        return SetupEntry.Core(
            step = SetupStep { facts ->
                facts.getTaskLink()
                    .decideTaskLink()
            },
        )
    }
}

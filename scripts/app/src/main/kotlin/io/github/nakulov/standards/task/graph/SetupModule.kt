package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.BoardSetup
import io.github.nakulov.standards.setup.decideGitignoreBlock
import io.github.nakulov.standards.setup.decideInitialBranch
import io.github.nakulov.standards.setup.decideLabels
import io.github.nakulov.standards.setup.decidePluginSettings
import io.github.nakulov.standards.setup.decidePythonConfig
import io.github.nakulov.standards.setup.decideRepositorySettings
import io.github.nakulov.standards.setup.decideRulesets
import io.github.nakulov.standards.setup.decideStandardFiles
import io.github.nakulov.standards.setup.decideTaskLink
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.fact.TaskProgram
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.setup.SetupEntry
import io.github.nakulov.standards.task.setup.SetupRunner
import io.github.nakulov.standards.task.setup.SetupStep
import java.nio.file.Path
import kotlin.io.path.readText

private const val BOARD = "templates/github/board.yml"
private const val PROGRAM = "bin/task"

/**
 * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
 * Порядок списка — порядок шагов.
 * Перевод шага на схему ядра — замена `Legacy(…)` на вызов `create…Entry()` на том же месте. `create…Entry()` —
 * функции файла, не объекта: объект не перерастает порог `TooManyFunctions`.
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
    fun provideEntries(gitHub: GitHub, launch: Launch): List<@JvmSuppressWildcards SetupEntry> {
        val scratch = launch.getScratchDirectory()
            .toFile()
        val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
        return listOf(
            createStandardFilesEntry(),
            createPythonConfigEntry(),
            createGitignoreEntry(),
            createPluginSettingsEntry(),
            createInitialBranchEntry(),
            createRepositorySettingsEntry(),
            createRulesetsEntry(),
            createLabelsEntry(),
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

private fun createPluginSettingsEntry(): SetupEntry {
    return SetupEntry.Core(
        step = SetupStep { facts ->
            facts.getPluginSettings()
                .decidePluginSettings()
        },
    )
}

private fun createInitialBranchEntry(): SetupEntry {
    return SetupEntry.Core(
        step = SetupStep { facts ->
            facts.getInitialBranch()
                .decideInitialBranch()
        },
    )
}

private fun createRepositorySettingsEntry(): SetupEntry {
    return SetupEntry.Core(
        step = SetupStep { facts ->
            facts.getRepositorySettings()
                .decideRepositorySettings()
        },
    )
}

private fun createRulesetsEntry(): SetupEntry {
    return SetupEntry.Core(
        step = SetupStep { facts ->
            facts.getRulesets()
                .decideRulesets()
        },
    )
}

private fun createLabelsEntry(): SetupEntry {
    return SetupEntry.Core(
        step = SetupStep { facts ->
            facts.getLabels()
                .decideLabels()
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

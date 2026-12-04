package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.decideBoardSetup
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
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.setup.SetupRunner
import io.github.nakulov.standards.task.setup.SetupStep
import java.nio.file.Path

private const val PROGRAM = "bin/task"

/**
 * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
 * Порядок списка — порядок шагов. `create…Step()` — функции файла, не объекта: объект не перерастает порог
 * `TooManyFunctions`.
 */
@Module
object SetupModule {

    @Provides
    fun provideSetupRunner(
        facts: FactSource,
        steps: List<@JvmSuppressWildcards SetupStep>,
        executor: ActionExecutor,
        console: Console,
    ): SetupRunner {
        return SetupRunner(
            facts = facts,
            steps = steps,
            executor = executor,
            console = console,
        )
    }

    @Provides
    fun provideSteps(): List<@JvmSuppressWildcards SetupStep> {
        return listOf(
            createStandardFilesStep(),
            createPythonConfigStep(),
            createGitignoreStep(),
            createPluginSettingsStep(),
            createInitialBranchStep(),
            createRepositorySettingsStep(),
            createRulesetsStep(),
            createLabelsStep(),
            createBoardStep(),
            createTaskLinkStep(),
        )
    }

    @Provides
    @TaskProgram
    fun provideTaskProgram(launch: Launch): Path {
        return launch.home
            .resolve(TaskInstallation.DIRECTORY)
            .resolve(PROGRAM)
    }
}

private fun createStandardFilesStep(): SetupStep {
    return SetupStep { facts ->
        facts.getStandardFiles()
            .decideStandardFiles()
    }
}

private fun createPythonConfigStep(): SetupStep {
    return SetupStep { facts ->
        facts.getPythonConfig()
            .decidePythonConfig()
    }
}

private fun createGitignoreStep(): SetupStep {
    return SetupStep { facts ->
        facts.getGitignore()
            .decideGitignoreBlock()
    }
}

private fun createPluginSettingsStep(): SetupStep {
    return SetupStep { facts ->
        facts.getPluginSettings()
            .decidePluginSettings()
    }
}

private fun createInitialBranchStep(): SetupStep {
    return SetupStep { facts ->
        facts.getInitialBranch()
            .decideInitialBranch()
    }
}

private fun createRepositorySettingsStep(): SetupStep {
    return SetupStep { facts ->
        facts.getRepositorySettings()
            .decideRepositorySettings()
    }
}

private fun createRulesetsStep(): SetupStep {
    return SetupStep { facts ->
        facts.getRulesets()
            .decideRulesets()
    }
}

private fun createLabelsStep(): SetupStep {
    return SetupStep { facts ->
        facts.getLabels()
            .decideLabels()
    }
}

private fun createBoardStep(): SetupStep {
    return SetupStep { facts ->
        facts.getBoard()
            .decideBoardSetup()
    }
}

private fun createTaskLinkStep(): SetupStep {
    return SetupStep { facts ->
        facts.getTaskLink()
            .decideTaskLink()
    }
}

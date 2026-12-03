package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.standards.setup.LinkState
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class FileFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeFactsFileSystem()
    val repository = mockk<GitRepository> {
        every { root() } returns ROOT
    }
    val links = mockk<LinkFacts> {
        every { getTaskLink() } returns makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)
    }
    val facts = FileFacts(
        repository = repository,
        fileSystem = fileSystem,
        launch = makeFactsLaunch(fileSystem),
        links = links,
    )

    given(name = "в проекте нет .gitignore") {
        makeFactsFile(
            fileSystem,
            path = FACTS_GITIGNORE_TEMPLATE,
            text = FACTS_BLOCK,
        )
        shouldReturnTest(expected = makeMissingGitignoreFacts()) {
            facts.getGitignore()
        }
    }

    given(name = ".gitignore в проекте") {
        makeFactsFile(
            fileSystem,
            path = FACTS_GITIGNORE_TEMPLATE,
            text = FACTS_BLOCK,
        )
        makeFactsFile(
            fileSystem,
            path = FACTS_PROJECT_GITIGNORE,
            text = FACTS_GITIGNORE,
        )
        shouldReturnTest(expected = makeProjectGitignoreFacts()) {
            facts.getGitignore()
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = NO_GITIGNORE_TEMPLATE_MESSAGE) {
        facts.getGitignore()
    }

    given(name = ".gitignore — папка") {
        makeFactsFile(
            fileSystem,
            path = FACTS_GITIGNORE_TEMPLATE,
            text = FACTS_BLOCK,
        )
        makeFactsFolder(fileSystem, path = FACTS_PROJECT_GITIGNORE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_GITIGNORE_MESSAGE) {
            facts.getGitignore()
        }
    }

    given(name = "копии стандарта в проекте") {
        makeStandardInstallation(fileSystem)
        makeStandardProject(fileSystem)
        shouldReturnTest(expected = makeProjectStandardFilesFacts()) {
            facts.getStandardFiles()
        }
    }

    given(name = "в проекте нет копий") {
        makeStandardInstallation(fileSystem)
        shouldReturnTest(expected = makeBareStandardFilesFacts()) {
            facts.getStandardFiles()
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = NO_ISSUE_TEMPLATES_MESSAGE) {
        facts.getStandardFiles()
    }

    given(name = "файлов Python нет") {
        every { repository.trackedPaths(FACTS_PYTHON_PATTERN) } returns emptyList()
        shouldReturnTest(expected = makeNoPythonConfigFacts()) {
            facts.getPythonConfig()
        }
    }

    given(name = "проект на Python") {
        every { repository.trackedPaths(FACTS_PYTHON_PATTERN) } returns makePythonPaths()
        makePythonInstallation(fileSystem)
        makePythonProject(fileSystem)
        shouldReturnTest(expected = makeProjectPythonConfigFacts()) {
            facts.getPythonConfig()
        }
    }

    shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)) {
        facts.getTaskLink()
    }
})

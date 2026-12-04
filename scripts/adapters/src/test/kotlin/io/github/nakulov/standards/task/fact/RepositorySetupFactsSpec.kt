package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class RepositorySetupFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val facts = RepositorySetupFacts(gitHub)

    withGivens(
        nameFn = { case -> "настройки: ${case.arg1}" },
        case(
            arg1 = "все поля",
            arg2 = SETUP_FACTS_SETTINGS,
            arg3 = makeCommitMessagesSettingsFacts(),
        ),
        case(
            arg1 = "без прав администратора",
            arg2 = SETUP_FACTS_WITHOUT_ADMIN,
            arg3 = makeWithoutAdminSettingsFacts(),
        ),
    ) { name, response, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { gitHub.read(makeRepositoryArgs()) } returns response
            facts.getRepositorySettings()
        }
    }

    given(name = "ответ настроек не по DTO") {
        every { gitHub.read(makeRepositoryArgs()) } returns SETUP_FACTS_BROKEN
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getRepositorySettings()
        }
    }
})

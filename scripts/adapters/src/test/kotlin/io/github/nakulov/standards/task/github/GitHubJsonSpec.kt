package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class GitHubJsonSpec : BehaviorSpec({
    shouldReturnTest(
        expected = makeMainRepositoryResponse(),
        options = TestOptions(name = "лишние поля ответа пропускаются"),
    ) {
        GitHubJson.decode(RepositoryResponse.serializer(), JSON_REPOSITORY_TEXT)
    }

    shouldThrowExactlyTest<TaskError.Failure> {
        GitHubJson.decode(RepositoryResponse.serializer(), JSON_BROKEN_REPOSITORY_TEXT)
    }
})

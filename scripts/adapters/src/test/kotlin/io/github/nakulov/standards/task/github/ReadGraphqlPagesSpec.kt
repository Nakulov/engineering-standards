package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class ReadGraphqlPagesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()

    shouldReturnTest(
        expected = GRAPHQL_PAGES,
        options = TestOptions(name = "все страницы: --slurp, переменные полями -F"),
    ) {
        every { gitHub.read(makeGraphqlPagesArgs()) } returns GRAPHQL_PAGES
        gitHub.readGraphqlPages(
            query = GRAPHQL_PAGED_QUERY,
            variables = mapOf("owner" to "{owner}", "name" to "{repo}"),
        )
    }

    shouldThrowWithMessageTest<IllegalArgumentException>(message = GRAPHQL_UNPAGED_MESSAGE) {
        gitHub.readGraphqlPages(query = GRAPHQL_UNPAGED_QUERY, variables = emptyMap())
    }
})

package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class RepositoryBranchFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val repository = mockk<GitRepository>()
    val facts = RepositoryBranchFacts(gitHub, repository)

    withGivens(
        nameFn = { case -> "пустой репозиторий, локальные коммиты: ${case.arg1}" },
        case(arg1 = false, arg2 = makeEmptyWithoutLocalCommits()),
        case(arg1 = true, arg2 = makeEmptyWithLocalCommits()),
    ) { hasCommits, expected ->
        shouldReturnTest(expected) {
            every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_NO_BRANCHES
            every { repository.hasCommits() } returns hasCommits
            facts.getInitialBranch()
        }
    }

    withGivens(
        nameFn = { case -> "основная main: ${case.arg1}" },
        case(
            arg1 = "история, dev нет",
            arg2 = BRANCH_FACTS_TWO_COMMITS,
            arg3 = null,
            arg4 = makeMainHistoryFacts(),
        ),
        case(
            arg1 = "один коммит, dev есть",
            arg2 = BRANCH_FACTS_ONE_COMMIT,
            arg3 = BRANCH_FACTS_DEV,
            arg4 = makeMainWithDevFacts(),
        ),
        case(
            arg1 = "один коммит, dev 404",
            arg2 = BRANCH_FACTS_ONE_COMMIT,
            arg3 = null,
            arg4 = makeBareMainFacts(),
        ),
    ) { name, commits, dev, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_ONE_BRANCH
            every { gitHub.read(makeRepositoryArgs()) } returns BRANCH_FACTS_MAIN_REPOSITORY
            every { gitHub.read(makeMainCommitsArgs()) } returns commits
            every { gitHub.findOrNull(makeDevBranchArgs()) } returns dev
            facts.getInitialBranch()
        }
    }

    given(name = "сбой gh") {
        every { gitHub.read(makeBranchesArgs()) } throws makeBranchFactsFailure()
        shouldThrowWithMessageTest<TaskError.Failure>(message = BRANCH_FACTS_FAILURE_MESSAGE) {
            facts.getInitialBranch()
        }
    }

    given(name = "ответ репозитория не по DTO") {
        every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_ONE_BRANCH
        every { gitHub.read(makeRepositoryArgs()) } returns BRANCH_FACTS_BROKEN_REPOSITORY
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getInitialBranch()
        }
    }
})

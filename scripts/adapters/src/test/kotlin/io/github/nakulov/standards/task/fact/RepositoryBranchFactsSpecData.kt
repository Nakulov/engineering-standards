package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.cli.TaskError

const val BRANCH_FACTS_NO_BRANCHES = "[]"
const val BRANCH_FACTS_ONE_BRANCH = "[{\"name\":\"main\",\"commit\":{\"sha\":\"aa21\"},\"protected\":false}]"
const val BRANCH_FACTS_MAIN_REPOSITORY = "{\"id\":1296269,\"name\":\"repo\",\"default_branch\":\"main\"}"
const val BRANCH_FACTS_BROKEN_REPOSITORY = "{\"id\":1296269,\"name\":\"repo\"}"
const val BRANCH_FACTS_ONE_COMMIT = "[{\"sha\":\"aa21\"}]"
const val BRANCH_FACTS_TWO_COMMITS = "[{\"sha\":\"bb32\"},{\"sha\":\"aa21\"}]"
const val BRANCH_FACTS_DEV = "{\"name\":\"dev\",\"commit\":{\"sha\":\"aa21\"},\"protected\":false}"
const val BRANCH_FACTS_FAILURE_MESSAGE = "gh: HTTP 401: Bad credentials (https://api.github.com/repos/owner/repo)"

fun makeBranchesArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/branches?per_page=1")
}

fun makeRepositoryArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}")
}

fun makeMainCommitsArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/commits?sha=main&per_page=2")
}

fun makeDevBranchArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/branches/dev")
}

fun makeBranchFactsFailure(): TaskError.Failure {
    return TaskError.Failure(message = BRANCH_FACTS_FAILURE_MESSAGE)
}

fun makeEmptyWithoutLocalCommits(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = false)
}

fun makeEmptyWithLocalCommits(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = true)
}

fun makeMainHistoryFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = true,
        hasDev = false,
    )
}

fun makeMainWithDevFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = true,
    )
}

fun makeBareMainFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = false,
    )
}

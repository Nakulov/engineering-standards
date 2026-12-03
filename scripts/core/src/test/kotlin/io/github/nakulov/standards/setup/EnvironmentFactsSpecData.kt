package io.github.nakulov.standards.setup

const val NO_REPO_MESSAGE = "у токена gh нет прав repo — выполните: gh auth refresh -s repo"
const val NO_PROJECT_MESSAGE = "у токена gh нет прав project — выполните: gh auth refresh -s project"
const val NO_SCOPES_MESSAGE = "у токена gh нет прав repo, project — выполните: gh auth refresh -s repo -s project"
const val NOT_ADMIN_MESSAGE = "нет прав администратора репозитория — настройки меняет его владелец"

fun makeReadyEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "project", "read:org", "repo"), isAdmin = true)
}

fun makeNoRepoEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf(element = "project"), isAdmin = true)
}

fun makeNoProjectEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "read:org", "repo"), isAdmin = true)
}

fun makeNoScopesEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = emptyList(), isAdmin = true)
}

fun makeNotAdminEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = false)
}

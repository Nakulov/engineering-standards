package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.InitialBranchFactSource
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.RepositoryResponse
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

/**
 * Факты начальной ветки: ветки и коммиты GitHub — `gh api` с разбором по DTO, пустой репозиторий — ещё и коммиты
 * локального git. Ошибки `gh` идут дальше без обёртки, как в [GitHubFacts]. Отдельно от [GitHubFacts]: порт GitHub
 * не зависит от локального git.
 */
class RepositoryBranchFacts
@Inject constructor(
    private val gitHub: GitHub,
    private val repository: GitRepository,
) : InitialBranchFactSource {

    override fun getInitialBranch(): InitialBranchFacts {
        if (countItems(path = "$REPOSITORY/branches?per_page=1") == 0) {
            return InitialBranchFacts.Empty(hasLocalCommits = repository.hasCommits())
        }
        val defaultBranch = readDefaultBranch()
        return InitialBranchFacts.Present(
            defaultBranch = defaultBranch,
            // Двух коммитов хватает: история — больше одного.
            hasHistory = countItems(path = "$REPOSITORY/commits?sha=$defaultBranch&per_page=2") > 1,
            hasDev = gitHub.findOrNull(listOf(API, "$REPOSITORY/branches/${InitialBranchFacts.DEV}")) != null,
        )
    }

    private fun readDefaultBranch(): String {
        return GitHubJson.decode(RepositoryResponse.serializer(), gitHub.read(listOf(API, REPOSITORY)))
            .defaultBranch
    }

    // Из списка нужно только число элементов — DTO элемента не заводится.
    private fun countItems(path: String): Int {
        return GitHubJson.decode(ListSerializer(JsonObject.serializer()), gitHub.read(listOf(API, path)))
            .size
    }
}

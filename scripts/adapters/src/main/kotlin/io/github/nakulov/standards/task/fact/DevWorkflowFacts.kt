package io.github.nakulov.standards.task.fact

import com.charleskorn.kaml.YamlException
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.setup.PullRequestTrigger
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHub.Companion.encodeUrlPart
import io.github.nakulov.standards.task.github.GitHubJson
import jakarta.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer

private const val WORKFLOW_FOLDER = "$REPOSITORY/contents/.github/workflows"
private const val DEV_REF = "ref=${InitialBranchFacts.DEV}"
private const val HEADER = "-H"
private const val RAW_ACCEPT = "Accept: application/vnd.github.raw+json"
private const val FILE_NAME = "name"
private const val EXTENSION_DELIMITER = "."
private val WORKFLOW_EXTENSIONS = setOf("yml", "yaml")

/**
 * Факты workflow на `dev`: `gh api` по папке `.github/workflows` и разбор триггеров job `check`. Ошибки `gh` идут
 * дальше без обёртки, как в [RepositorySetupFacts].
 */
class DevWorkflowFacts
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun read(): DevWorkflows {
        val parsed = readDevWorkflows().orEmpty()
            .mapValues { (_, text) -> parseWorkflow(text) }
        return DevWorkflows(
            unparsed = parsed.filterValues { result -> result.isFailure }
                .keys
                .toList(),
            checkTriggers = findCheckTriggers(parsed.values),
        )
    }

    // PR в long берёт workflow из базы, а long ответвляется от dev: триггеры читаются с dev. Папки нет (404) — null.
    private fun readDevWorkflows(): Map<String, String>? {
        val listing = gitHub.findOrNull(listOf(API, "$WORKFLOW_FOLDER?$DEV_REF")) ?: return null
        return GitHubJson.decode(serializer<JsonArray>(), listing)
            .map { entry -> toFileName(entry) }
            .filter { name -> name.substringAfterLast(EXTENSION_DELIMITER) in WORKFLOW_EXTENSIONS }
            .associateWith { name -> readDevWorkflow(name) }
    }

    // Из записи папки нужно одно имя — дерево без DTO.
    private fun toFileName(entry: JsonElement): String {
        return entry.jsonObject
            .getValue(FILE_NAME)
            .jsonPrimitive
            .content
    }

    // Тело — сырым текстом: без base64 из JSON-ответа contents.
    private fun readDevWorkflow(name: String): String {
        val args = listOf(
            API,
            HEADER,
            RAW_ACCEPT,
            "$WORKFLOW_FOLDER/${encodeUrlPart(name)}?$DEV_REF",
        )
        return gitHub.read(args)
    }

    // Битый YAML — не сбой setup: файл уходит в unparsed, решение — по остальным.
    private fun parseWorkflow(text: String): Result<List<PullRequestTrigger>?> {
        return try {
            Result.success(CheckTriggerParser.parse(text))
        } catch (error: YamlException) {
            Result.failure(error)
        }
    }

    // Ни в одном разобранном workflow нет job check — null: прогон check идёт не из них.
    private fun findCheckTriggers(results: Collection<Result<List<PullRequestTrigger>?>>): List<PullRequestTrigger>? {
        val triggerLists = results.mapNotNull { result -> result.getOrNull() }
        return if (triggerLists.isEmpty()) null else triggerLists.flatten()
    }
}

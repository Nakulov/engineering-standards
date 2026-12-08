package io.github.nakulov.standards.task.fact

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlList
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
import com.charleskorn.kaml.YamlNull
import com.charleskorn.kaml.YamlScalar
import com.charleskorn.kaml.yamlList
import com.charleskorn.kaml.yamlMap
import com.charleskorn.kaml.yamlScalar
import io.github.nakulov.standards.setup.PullRequestTrigger
import io.github.nakulov.standards.setup.RulesetFacts

private const val ON = "on"
private const val JOBS = "jobs"
private const val NAME = "name"
private const val BRANCHES = "branches"
private const val BRANCHES_IGNORE = "branches-ignore"
private val PULL_REQUEST_EVENTS = setOf("pull_request", "pull_request_target")

// Триггеры PR у workflow с job `check`: null — job `check` нет, пустой список — PR её не запускают. Не та форма
// (корень или jobs — не map, ветки — не строки) — YamlException, как битый YAML: такой файл не проверить.
internal object CheckTriggerParser {

    fun parse(text: String): List<PullRequestTrigger>? {
        val workflow = Yaml.default
            .parseToYamlNode(text)
            .yamlMap
        if (!hasCheckJob(workflow)) return null
        return findPullRequestTriggers(workflow.get<YamlNode>(ON))
    }

    private fun hasCheckJob(workflow: YamlMap): Boolean {
        val jobs = workflow.get<YamlMap>(JOBS) ?: return false
        return jobs.entries
            .any { (key, job) -> isCheckJob(key.content, job) }
    }

    // Имя прогона — `name` job, без него — ключ job: так GitHub называет check run.
    private fun isCheckJob(key: String, job: YamlNode): Boolean {
        val name = job.yamlMap
            .getScalar(NAME)
            ?.content
        return (name ?: key) == RulesetFacts.REQUIRED_CHECK
    }

    // `on` — событие строкой, списком событий или map событий с настройками.
    private fun findPullRequestTriggers(events: YamlNode?): List<PullRequestTrigger> {
        return when (events) {
            is YamlScalar -> listOfNotNull(toEventTrigger(events.content))

            is YamlList ->
                events.items
                    .mapNotNull { event -> toEventTrigger(event.yamlScalar.content) }

            is YamlMap ->
                events.entries
                    .filterKeys { event -> event.content in PULL_REQUEST_EVENTS }
                    .values
                    .map { settings -> toTrigger(settings) }

            else -> emptyList()
        }
    }

    private fun toEventTrigger(event: String): PullRequestTrigger? {
        return if (event in PULL_REQUEST_EVENTS) PullRequestTrigger.AnyBranch else null
    }

    // `pull_request:` без значения — фильтра веток нет.
    private fun toTrigger(settings: YamlNode): PullRequestTrigger {
        if (settings is YamlNull) return PullRequestTrigger.AnyBranch
        val filters = settings.yamlMap
        val branches = filters.get<YamlNode>(BRANCHES)
        val ignored = filters.get<YamlNode>(BRANCHES_IGNORE)
        return when {
            branches != null -> PullRequestTrigger.Branches(patterns = toPatterns(branches))
            ignored != null -> PullRequestTrigger.BranchesIgnore(patterns = toPatterns(ignored))
            else -> PullRequestTrigger.AnyBranch
        }
    }

    // Один шаблон GitHub принимает и строкой, не только списком.
    private fun toPatterns(filter: YamlNode): List<String> {
        return if (filter is YamlScalar) {
            listOf(element = filter.content)
        } else {
            filter.yamlList
                .items
                .map { pattern -> pattern.yamlScalar.content }
        }
    }
}

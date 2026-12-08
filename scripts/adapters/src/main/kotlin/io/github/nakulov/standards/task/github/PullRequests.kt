package io.github.nakulov.standards.task.github

import jakarta.inject.Inject
import kotlinx.serialization.serializer

private val LINK = Regex(pattern = "^(Closes|Part of) #[0-9]+\$")

/**
 * Запись PR через `gh`: создать, обновить, перевести из черновика. Ссылку на PR `gh` печатает сам.
 */
class PullRequests
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun create(
        base: String,
        head: String,
        title: String,
        body: String,
        draft: Boolean,
    ): String {
        val args = listOf("pr", "create", "--base", base, "--head", head, "--title", title, "--body", body)
        return url(output = gitHub.write(args = if (draft) args + "--draft" else args))
    }

    fun edit(
        head: String,
        title: String,
        body: String,
    ): String {
        return url(output = gitHub.write(args = listOf("pr", "edit", head, "--title", title, "--body", body)))
    }

    fun ready(head: String) {
        gitHub.write(args = listOf("pr", "ready", head))
    }

    /**
     * Связь с задачей из тела PR — строка `Closes #N` или `Part of #N` в любом месте: первой строкой мог быть
     * комментарий шаблона, тело правят и в вебе; нет связи — пустая строка.
     */
    fun link(head: String): String {
        val pullRequest = GitHubJson.decode(
            serializer<PullRequestBodyResponse>(),
            gitHub.read(
                listOf(
                    "pr",
                    "view",
                    head,
                    "--json",
                    "body",
                ),
            ),
        )
        return pullRequest.body
            .split("\n")
            .map { line -> line.removeSuffix(suffix = "\r") }
            .firstOrNull { line -> LINK.matches(input = line) }
            .orEmpty()
    }

    private fun url(output: String): String {
        return output.lines()
            .last()
    }
}

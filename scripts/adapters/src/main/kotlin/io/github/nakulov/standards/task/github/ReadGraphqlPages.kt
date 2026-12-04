package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.github.GitHub.Companion.API

private const val GRAPHQL = "graphql"
private const val VARIABLE_FIELD = "-F"

/**
 * Все страницы GraphQL-списка одним JSON — массив ответов (`--paginate --slurp`), для разбора в DTO. [query] обязан
 * принимать `$endCursor` и запрашивать `pageInfo`, иначе `gh` прочитает только первую страницу; [variables] — полями
 * `-F`, `{owner}` и `{repo}` `gh` подставляет сам. Расширение, а не функция [GitHub]: класс на пороге
 * `TooManyFunctions`.
 */
fun GitHub.readGraphqlPages(query: String, variables: Map<String, String>): String {
    require("\$endCursor" in query && "pageInfo" in query) {
        "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
    }
    val queryArgs = listOf(
        API,
        GRAPHQL,
        "--paginate",
        "--slurp",
        "-f",
        "query=$query",
    )
    val fields = variables.flatMap { (name, value) -> listOf(VARIABLE_FIELD, "$name=$value") }
    return read(queryArgs + fields)
}

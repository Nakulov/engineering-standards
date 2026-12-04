package io.github.nakulov.standards.task.github

const val GRAPHQL_PAGED_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){repository(owner:\$owner," +
    "name:\$name){projectsV2(first:20,after:\$endCursor){nodes{id} pageInfo{hasNextPage endCursor}}}}"
const val GRAPHQL_UNPAGED_QUERY = "query{viewer{projectsV2(first:20){nodes{id}}}}"
const val GRAPHQL_UNPAGED_MESSAGE = "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
const val GRAPHQL_PAGES = "[{\"data\":{\"repository\":{\"projectsV2\":{\"nodes\":[{\"id\":\"PVT_7\"}]}}}}]"

fun makeGraphqlPagesArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--paginate",
        "--slurp",
        "-f",
        "query=$GRAPHQL_PAGED_QUERY",
        "-F",
        "owner={owner}",
        "-F",
        "name={repo}",
    )
}

package io.github.nakulov.standards.task.board

const val ISSUE = 13
const val NODE_ID = "I_issue13"
const val DATABASE_ID = "9013"
const val ITEMS_PATH = "users/owner/projectsV2/10/items"
const val VISIBLE_NODES_JSON = """[[{"node_id":"PVTI_1"},{"node_id":"PVTI_13"}]]"""
const val HIDDEN_NODES_JSON = """[[{"node_id":"PVTI_1"}]]"""
const val VISIBILITY_PAUSE = 2000L
const val MISSING_STATUS_MESSAGE =
    "на доске нет статуса «Testing» — статусы по стандарту: Backlog, Groomed, In progress, In review, Done"
const val INVISIBLE_MESSAGE = "#13 добавлена, но не видна в списке доски — проверьте доску вручную"
const val NO_BOARD_MESSAGE = "у репозитория нет связанной доски — свяжите с репозиторием одну доску"
const val NOT_ON_BOARD_MESSAGE = "#13 не на доске — добавьте её на доску проекта"
const val SEVERAL_BOARDS_MESSAGE = "#13 на нескольких досках"
const val FORBIDDEN_MESSAGE = "gh: HTTP 403"
const val REPO_JSON = """{"name":"repo","owner":{"login":"owner"}}"""

const val BOARD_ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
    "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
    "... on ProjectV2SingleSelectField{id options{id name color description}}}} " +
    "fieldValueByName(name:\"Status\"){... on ProjectV2ItemFieldSingleSelectValue{name}}} " +
    "pageInfo{hasNextPage endCursor}}}}}"
const val BOARD_PROJECTS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
    "repository(owner:\$owner,name:\$name){projectsV2(first:20,after:\$endCursor){nodes{number " +
    "owner{__typename ... on User{login} ... on Organization{login}}} pageInfo{hasNextPage endCursor}}}}"
const val ORG_ITEMS_PATH = "orgs/org/projectsV2/10/items"
const val SEVERAL_LINKED_BOARDS_MESSAGE =
    "у репозитория несколько связанных досок — свяжите с репозиторием одну доску"
const val PROJECTS_JSON =
    """[{"data":{"repository":{"projectsV2":{"nodes":""" +
        """[{"number":10,"owner":{"__typename":"User","login":"owner"}}]}}}}]"""
const val ORG_PROJECTS_JSON =
    """[{"data":{"repository":{"projectsV2":{"nodes":""" +
        """[{"number":10,"owner":{"__typename":"Organization","login":"org"}}]}}}}]"""
const val TWO_PROJECTS_JSON =
    """[{"data":{"repository":{"projectsV2":{"nodes":""" +
        """[{"number":10,"owner":{"__typename":"User","login":"owner"}},""" +
        """{"number":11,"owner":{"__typename":"User","login":"owner"}}]}}}}]"""
const val NO_PROJECTS_JSON = """[{"data":{"repository":{"projectsV2":{"nodes":[]}}}}]"""
const val BOARD_OPTIONS_JSON =
    """[{"id":"b1","name":"Backlog","color":"GRAY","description":""},""" +
        """{"id":"g1","name":"Groomed","color":"BLUE","description":""},""" +
        """{"id":"p1","name":"In progress","color":"YELLOW","description":""},""" +
        """{"id":"r1","name":"In review","color":"PURPLE","description":""},""" +
        """{"id":"d1","name":"Done","color":"GREEN","description":""},""" +
        """{"id":"s1","name":"A=b;c","color":"RED","description":""}]"""
const val ITEM_HEAD =
    """{"id":"PVTI_13","project":{"id":"PVT_10","field":{"id":"PVTSSF_status","options":""" +
        BOARD_OPTIONS_JSON + "}}"
const val ITEM_JSON = ITEM_HEAD + ""","fieldValueByName":{"name":"Groomed"}}"""
const val ITEM_NO_STATUS_JSON = ITEM_HEAD + ""","fieldValueByName":null}"""
const val ITEM_PAGE_JSON = """{"data":{"node":{"projectItems":{"nodes":[""" + ITEM_JSON + """]}}}}"""
const val ITEMS_JSON = "[$ITEM_PAGE_JSON]"
const val TWO_ITEMS_JSON = "[$ITEM_PAGE_JSON,$ITEM_PAGE_JSON]"
const val NO_ITEMS_JSON = """[{"data":{"node":{"projectItems":{"nodes":[]}}}}]"""
const val NO_STATUS_ITEMS_JSON =
    """[{"data":{"node":{"projectItems":{"nodes":[""" + ITEM_NO_STATUS_JSON + """]}}}}]"""

const val NO_FIELD_ITEMS_JSON =
    """[{"data":{"node":{"projectItems":{"nodes":[""" +
        """{"id":"PVTI_13","project":{"id":"PVT_10","field":null},"fieldValueByName":null}]}}}}]"""
const val NO_OPTION_ID_ITEMS_JSON =
    """[{"data":{"node":{"projectItems":{"nodes":[""" +
        """{"id":"PVTI_13","project":{"id":"PVT_10","field":{"id":"PVTSSF_status","options":""" +
        """[{"name":"Backlog","color":"GRAY","description":""}]}},"fieldValueByName":null}]}}}}]"""

fun makeItemArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--paginate",
        "--slurp",
        "-f",
        "query=$BOARD_ITEMS_QUERY",
        "-F",
        "id=I_issue13",
    )
}

fun makeItem(): BoardItem {
    return makeBoardItem(status = "Groomed")
}

fun makeItemWithoutStatus(): BoardItem {
    return makeBoardItem(status = "")
}

fun makeItemWithoutField(): BoardItem {
    return BoardItem(id = "PVTI_13", projectId = "PVT_10", fieldId = "", status = "", options = emptyMap())
}

fun makeItemWithoutOptionId(): BoardItem {
    return BoardItem(
        id = "PVTI_13",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = "",
        options = mapOf("Backlog" to ""),
    )
}

private fun makeBoardItem(status: String): BoardItem {
    return BoardItem(
        id = "PVTI_13",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = status,
        options = mapOf(
            "Backlog" to "b1",
            "Groomed" to "g1",
            "In progress" to "p1",
            "In review" to "r1",
            "Done" to "d1",
            "A=b;c" to "s1",
        ),
    )
}

fun makeMoveArgs(): List<String> {
    return listOf(
        "project",
        "item-edit",
        "--id",
        "PVTI_13",
        "--project-id",
        "PVT_10",
        "--field-id",
        "PVTSSF_status",
        "--single-select-option-id",
        "p1",
    )
}

fun makeRepoArgs(): List<String> {
    return listOf(
        "repo",
        "view",
        "--json",
        "owner,name",
    )
}

fun makeProjectsArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--paginate",
        "--slurp",
        "-f",
        "query=$BOARD_PROJECTS_QUERY",
        "-F",
        "owner=owner",
        "-F",
        "name=repo",
    )
}

fun makeOrgAddArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        ORG_ITEMS_PATH,
        "-f",
        "type=Issue",
        "-F",
        "id=9013",
    )
}

fun makeAddArgs(): List<String> {
    return listOf("api", "--method", "POST", "users/owner/projectsV2/10/items", "-f", "type=Issue", "-F", "id=9013")
}

package io.github.nakulov.standards.task.board

const val ISSUE = 13
const val NODE_ID = "I_issue13"
const val DATABASE_ID = "9013"
const val ITEMS_PATH = "users/owner/projectsV2/10/items"
const val NODE_IDS_JQ = ".[].node_id"
const val VISIBILITY_PAUSE = 2000L
const val MISSING_STATUS_MESSAGE =
    "на доске нет статуса «Testing» — статусы по стандарту: Backlog, Groomed, In progress, In review, Done"
const val INVISIBLE_MESSAGE = "#13 добавлена, но не видна в списке доски — проверьте доску вручную"
const val NO_BOARD_MESSAGE = "у репозитория нет связанной доски — свяжите с репозиторием одну доску"
const val NOT_ON_BOARD_MESSAGE = "#13 не на доске — добавьте её на доску проекта"
const val SEVERAL_BOARDS_MESSAGE = "#13 на нескольких досках"
const val FORBIDDEN_MESSAGE = "gh: HTTP 403"

fun makeVariables(): Map<String, String> {
    return mapOf("id" to "I_issue13")
}

fun makeItemRows(): List<String> {
    return listOf(
        element = "PVTI_13\tPVT_10\tPVTSSF_status\tGroomed\tBacklog=b1;Groomed=g1;In progress=p1;In review=r1;Done=d1",
    )
}

fun makeTwoRows(): List<String> {
    return listOf(
        "PVTI_13\tPVT_10\tPVTSSF_status\tGroomed\tGroomed=g1",
        "PVTI_13b\tPVT_8\tPVTSSF_other\tBacklog\tBacklog=b2",
    )
}

fun makeProjectRows(): List<String> {
    return listOf(element = "users/owner\t10")
}

fun makeHiddenItems(): List<String> {
    return listOf(element = "PVTI_1")
}

fun makeVisibleItems(): List<String> {
    return listOf("PVTI_1", "PVTI_13")
}

fun makeItem(): BoardItem {
    return BoardItem(
        id = "PVTI_13",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = "Groomed",
        options = mapOf(
            "Backlog" to "b1",
            "Groomed" to "g1",
            "In progress" to "p1",
            "In review" to "r1",
            "Done" to "d1",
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
    return listOf("repo", "view", "--json", "owner,name", "--jq", ".owner.login + \"\\t\" + .name")
}

fun makeRepoVariables(): Map<String, String> {
    return mapOf("owner" to "owner", "name" to "repo")
}

fun makeAddArgs(): List<String> {
    return listOf("api", "--method", "POST", "users/owner/projectsV2/10/items", "-f", "type=Issue", "-F", "id=9013")
}

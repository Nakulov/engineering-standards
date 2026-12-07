package io.github.nakulov.standards.repochecks

const val BOARD_WORKFLOW = "## Доска\n\n| Статус | Что значит |\n|--------|------------|\n" +
    "| Backlog | задача заведена |\n| Done | PR слит |\n\n" +
    "## Дальше\n\n| Статус | Что значит |\n|--------|------------|\n| Review | не из раздела |\n"
const val BOARD_WORKFLOW_WITHOUT_SECTION = "## Дальше\n\nТекст без раздела.\n"
const val BOARD_WORKFLOW_ONLY_BACKLOG = "## Доска\n\n| Статус | Что значит |\n|--------|------------|\n" +
    "| Backlog | задача заведена |\n"
const val GROOMED_UNDOCUMENTED_ERROR = "статус Groomed есть в коде, нет в разделе «Доска» docs/workflow.md"
const val DONE_UNDOCUMENTED_ERROR = "статус Done есть в коде, нет в разделе «Доска» docs/workflow.md"
const val BACKLOG_UNDOCUMENTED_ERROR = "статус Backlog есть в коде, нет в разделе «Доска» docs/workflow.md"
const val DONE_UNKNOWN_ERROR = "статус Done есть в разделе «Доска» docs/workflow.md, нет в коде"
const val BACKLOG_UNKNOWN_ERROR = "статус Backlog есть в разделе «Доска» docs/workflow.md, нет в коде"

fun makeBacklogDoneStatuses(): List<String> {
    return listOf("Backlog", "Done")
}

fun makeBacklogGroomedDoneStatuses(): List<String> {
    return listOf(
        "Backlog",
        "Groomed",
        "Done",
    )
}

fun makeBacklogStatuses(): List<String> {
    return listOf(element = "Backlog")
}

fun makeDoneStatuses(): List<String> {
    return listOf(element = "Done")
}

fun makeGroomedUndocumentedErrors(): List<String> {
    return listOf(GROOMED_UNDOCUMENTED_ERROR)
}

fun makeDoneUnknownErrors(): List<String> {
    return listOf(DONE_UNKNOWN_ERROR)
}

fun makeAllUndocumentedErrors(): List<String> {
    return listOf(BACKLOG_UNDOCUMENTED_ERROR, DONE_UNDOCUMENTED_ERROR)
}

fun makeUndocumentedThenUnknownErrors(): List<String> {
    return listOf(DONE_UNDOCUMENTED_ERROR, BACKLOG_UNKNOWN_ERROR)
}

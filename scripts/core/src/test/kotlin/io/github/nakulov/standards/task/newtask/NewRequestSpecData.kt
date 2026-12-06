package io.github.nakulov.standards.task.newtask

const val NEW_TYPE = "task"
const val NEW_TITLE = "Новая задача"
const val NEW_BODY_PATH = "/work/body.md"
const val NEW_BODY = "## Проблема\n"
const val NEW_TEMPLATE_PATH = ".github/ISSUE_TEMPLATE/task.md"

fun makeNewRequest(): NewRequest {
    return NewRequest(
        type = NEW_TYPE,
        title = NEW_TITLE,
        bodyPath = NEW_BODY_PATH,
        blockedBy = emptyList(),
    )
}

fun makeNewTypes(): List<String> {
    return listOf("bug", "epic")
}

fun makeCollectedNewFacts(): NewFacts {
    return NewFacts(template = TASK_TEMPLATE_TEXT, body = NEW_BODY)
}

fun makeNoTemplateNewFacts(): NewFacts {
    return NewFacts(templateTypes = makeNewTypes())
}

package io.github.nakulov.standards.task.newtask

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction

const val NEW_PARENT = 14
const val NEW_BLOCKER = 13
const val NEW_UNKNOWN_TYPE_REFUSAL = "нет шаблона .github/ISSUE_TEMPLATE/task.md — типы: bug, epic"
const val NEW_NO_TYPES_REFUSAL = "нет шаблона .github/ISSUE_TEMPLATE/task.md — типы: нет шаблонов"
const val NEW_NO_LABEL_REFUSAL = "в заголовке .github/ISSUE_TEMPLATE/task.md нет метки типа — нужна строка " +
    "labels: [type:…]"
const val NEW_NO_BODY_REFUSAL = "нет файла /work/body.md — сначала запишите тело задачи по шаблону"

fun makeLinkedNewRequest(): NewRequest {
    return NewRequest(
        type = NEW_TYPE,
        title = NEW_TITLE,
        bodyPath = NEW_BODY_PATH,
        blockedBy = listOf(element = NEW_BLOCKER),
        parent = NEW_PARENT,
    )
}

fun makeNoTypesNewFacts(): NewFacts {
    return NewFacts()
}

fun makeNoLabelNewFacts(): NewFacts {
    return NewFacts(template = FOREIGN_LABEL_TEMPLATE_TEXT, body = NEW_BODY)
}

fun makeNoBodyNewFacts(): NewFacts {
    return NewFacts(template = TASK_TEMPLATE_TEXT)
}

fun makeNewDecision(): Decision {
    val create = GitHubAction.CreateTask(
        label = TASK_LABEL,
        title = NEW_TITLE,
        body = NEW_BODY,
        blockedBy = emptyList(),
    )
    return Decision.Proceed(actions = listOf(element = create))
}

fun makeLinkedNewDecision(): Decision {
    val create = GitHubAction.CreateTask(
        label = TASK_LABEL,
        title = NEW_TITLE,
        body = NEW_BODY,
        blockedBy = listOf(element = NEW_BLOCKER),
        parent = NEW_PARENT,
    )
    return Decision.Proceed(actions = listOf(element = create))
}

fun makeNewRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

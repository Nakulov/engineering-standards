package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label

const val LABEL_WRITE_RESPONSE = "{\"name\":\"type:task\"}"
const val TASK_LABEL_DESCRIPTION = "Тип: задача — изменение с решением и PR"

fun makeTaskLabelCreate(): LabelAction.CreateLabel {
    return LabelAction.CreateLabel(label = makeTaskLabel())
}

fun makeTaskLabelUpdate(): LabelAction.UpdateLabel {
    return LabelAction.UpdateLabel(label = makeTaskLabel())
}

fun makeGoodFirstIssueDelete(): LabelAction.DeleteLabel {
    return LabelAction.DeleteLabel(name = "good first issue", isDestructive = true)
}

fun makeLabelCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/labels",
        "-f",
        "name=type:task",
        "-f",
        "color=0E8A16",
        "-f",
        "description=$TASK_LABEL_DESCRIPTION",
    )
}

fun makeLabelUpdateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "PATCH",
        "repos/{owner}/{repo}/labels/type%3Atask",
        "-f",
        "color=0E8A16",
        "-f",
        "description=$TASK_LABEL_DESCRIPTION",
    )
}

fun makeLabelDeleteArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "DELETE",
        "repos/{owner}/{repo}/labels/good%20first%20issue",
    )
}

private fun makeTaskLabel(): Label {
    return Label(
        name = "type:task",
        color = "0E8A16",
        description = TASK_LABEL_DESCRIPTION,
    )
}

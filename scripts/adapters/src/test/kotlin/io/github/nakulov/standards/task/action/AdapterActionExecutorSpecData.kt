package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.action.ReleaseAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError

const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"
const val UNKNOWN_AREA_MESSAGE = "нет обработчика действия «удалить всё» — область без обработчика в " +
    "AdapterActionExecutor"
const val UNKNOWN_DESCRIPTION = "удалить всё"

fun makeMove(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS)
}

fun makeMoveFailure(): TaskError.Failure {
    return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
}

fun makeExecutorWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = ".editorconfig",
        content = "root = true\n",
        state = "нет",
    )
}

fun makeExecutorPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = "dev")
}

fun makeExecutorSwitch(): BranchAction.SwitchBranch {
    return BranchAction.SwitchBranch(branch = "task/13-task-scripts")
}

fun makeExecutorCheck(): CheckAction.RunCheck {
    return CheckAction.RunCheck(command = "./gradlew build")
}

fun makeExecutorRelease(): ReleaseAction.InstallRelease {
    return ReleaseAction.InstallRelease(version = "1.0.7", previous = null)
}

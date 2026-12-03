package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val TASK_LINK_AREA = "машина"
const val TASK_LINK_PATH = "/home/u/.local/bin/task"
const val TASK_LINK_PROGRAM = "/home/u/.local/share/engineering-standards/task/bin/task"
const val TASK_NOT_INSTALLED_TEXT = "/home/u/.local/bin/task: task не установлен — в клоне стандарта: " +
    "./gradlew :app:installDist"
const val TASK_FOREIGN_TEXT = "/home/u/.local/bin/task: чужая программа, не трогаю — task из терминала: " +
    "/home/u/.local/share/engineering-standards/task/bin/task"
const val TASK_NO_BIN_TEXT = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/.local/bin:\$PATH\""

fun makeNotInstalledLinkFacts(isBinInPath: Boolean): TaskLinkFacts {
    return makeTaskLinkFacts(
        link = LinkState.MISSING,
        isInstalled = false,
        isBinInPath = isBinInPath,
    )
}

fun makeInstalledLinkFacts(link: LinkState): TaskLinkFacts {
    return makeTaskLinkFacts(
        link = link,
        isInstalled = true,
        isBinInPath = true,
    )
}

fun makeNoBinLinkFacts(): TaskLinkFacts {
    return makeTaskLinkFacts(
        link = LinkState.TO_PROGRAM,
        isInstalled = true,
        isBinInPath = false,
    )
}

fun makeNotInstalledLinkResult(): StepResult {
    return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_NOT_INSTALLED_TEXT)))
}

fun makeNotInstalledNoBinResult(): StepResult {
    return makeTaskLinkResult(
        actions = emptyList(),
        messages = listOf(makeTaskLinkNote(TASK_NOT_INSTALLED_TEXT), makeTaskLinkNote(TASK_NO_BIN_TEXT)),
    )
}

fun makeNewLinkResult(): StepResult {
    return makeTaskLinkResult(actions = listOf(makeTaskLinkAction(isReplacingWrapper = false)), messages = emptyList())
}

fun makeWrapperLinkResult(): StepResult {
    return makeTaskLinkResult(actions = listOf(makeTaskLinkAction(isReplacingWrapper = true)), messages = emptyList())
}

fun makeEmptyLinkResult(): StepResult {
    return makeTaskLinkResult(actions = emptyList(), messages = emptyList())
}

fun makeForeignLinkResult(): StepResult {
    return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_FOREIGN_TEXT)))
}

fun makeNoBinLinkResult(): StepResult {
    return makeTaskLinkResult(actions = emptyList(), messages = listOf(makeTaskLinkNote(TASK_NO_BIN_TEXT)))
}

private fun makeTaskLinkFacts(
    link: LinkState,
    isInstalled: Boolean,
    isBinInPath: Boolean,
): TaskLinkFacts {
    return TaskLinkFacts(
        linkPath = TASK_LINK_PATH,
        program = TASK_LINK_PROGRAM,
        link = link,
        isInstalled = isInstalled,
        isBinInPath = isBinInPath,
    )
}

private fun makeTaskLinkResult(actions: List<FileAction>, messages: List<StepMessage>): StepResult {
    return StepResult(
        area = TASK_LINK_AREA,
        actions = actions,
        messages = messages,
    )
}

private fun makeTaskLinkAction(isReplacingWrapper: Boolean): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = TASK_LINK_PATH,
        target = TASK_LINK_PROGRAM,
        isReplacingWrapper = isReplacingWrapper,
    )
}

private fun makeTaskLinkNote(text: String): StepMessage {
    return StepMessage(kind = MessageKind.NOTE, text = text)
}

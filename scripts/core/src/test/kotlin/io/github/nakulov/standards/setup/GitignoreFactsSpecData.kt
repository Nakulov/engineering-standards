package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val GITIGNORE_AREA = ".gitignore"
const val GITIGNORE_FILE = ".gitignore"
const val GITIGNORE_BLOCK = "build/\n.idea/\n"
const val GITIGNORE_STANDARD = "# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n"
const val GITIGNORE_OLD = "# >>> engineering-standards\nbuild/\n# <<< engineering-standards\n\n*.log\n"
const val GITIGNORE_WITH_PROJECT = "# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n\n*.log\n"
const val GITIGNORE_NOT_FIRST = "*.log\n\n# >>> engineering-standards\nbuild/\n.idea/\n# <<< engineering-standards\n"
const val GITIGNORE_START_ONLY = "# >>> engineering-standards\nbuild/\n"
const val GITIGNORE_REVERSED = "# <<< engineering-standards\nbuild/\n# >>> engineering-standards\n"
const val GITIGNORE_UNPAIRED = ".gitignore: метки блока без пары — поправьте вручную: # >>> engineering-standards … " +
    "# <<< engineering-standards"

fun makeGitignoreFacts(current: String?): GitignoreFacts {
    return GitignoreFacts(block = GITIGNORE_BLOCK, current = current)
}

fun makeMissingBlockResult(): StepResult {
    return makeBlockWriteResult(content = GITIGNORE_STANDARD, state = "нет общего блока")
}

fun makeDifferentBlockResult(): StepResult {
    return makeBlockWriteResult(content = GITIGNORE_WITH_PROJECT, state = "общий блок отличается от стандарта")
}

fun makeNotFirstBlockResult(): StepResult {
    return makeBlockWriteResult(content = GITIGNORE_WITH_PROJECT, state = "общий блок не в начале файла")
}

fun makeEmptyGitignoreResult(): StepResult {
    return StepResult(
        area = GITIGNORE_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeUnpairedResult(): StepResult {
    return StepResult(
        area = GITIGNORE_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = GITIGNORE_UNPAIRED)),
    )
}

private fun makeBlockWriteResult(content: String, state: String): StepResult {
    val write = FileAction.WriteFile(
        path = GITIGNORE_FILE,
        content = content,
        state = state,
    )
    return StepResult(
        area = GITIGNORE_AREA,
        actions = listOf(write),
        messages = emptyList(),
    )
}

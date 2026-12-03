package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val FILES_AREA = "файлы"
const val FILES_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
const val FILES_EDITORCONFIG = ".editorconfig"
const val FILES_STANDARD = "root = true\n"

fun makeFilesFacts(): StandardFilesFacts {
    return StandardFilesFacts(
        copies = listOf(
            FileCopy(
                target = FILES_TEMPLATE,
                standard = FILES_STANDARD,
                current = FILES_STANDARD,
            ),
            FileCopy(target = FILES_EDITORCONFIG, standard = FILES_STANDARD),
        ),
        issueTemplates = listOf(
            ".github/ISSUE_TEMPLATE/question.md",
            FILES_TEMPLATE,
            ".github/ISSUE_TEMPLATE/custom.md",
        ),
    )
}

fun makeFilesResult(): StepResult {
    val write = FileAction.WriteFile(
        path = FILES_EDITORCONFIG,
        content = FILES_STANDARD,
        state = "нет",
    )
    return StepResult(
        area = FILES_AREA,
        actions = listOf(write),
        messages = listOf(
            StepMessage(kind = MessageKind.NOTE, text = "шаблон вне стандарта: .github/ISSUE_TEMPLATE/custom.md"),
            StepMessage(kind = MessageKind.NOTE, text = "шаблон вне стандарта: .github/ISSUE_TEMPLATE/question.md"),
        ),
    )
}

fun makeMatchingFilesFacts(): StandardFilesFacts {
    val copy = FileCopy(
        target = FILES_TEMPLATE,
        standard = FILES_STANDARD,
        current = FILES_STANDARD,
    )
    return StandardFilesFacts(copies = listOf(copy), issueTemplates = listOf(element = FILES_TEMPLATE))
}

fun makeEmptyFilesResult(): StepResult {
    return StepResult(
        area = FILES_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

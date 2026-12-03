package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val COPY_EDITORCONFIG = ".editorconfig"
const val COPY_PYTEST = "pytest.ini"
const val COPY_STANDARD = "root = true\n"
const val COPY_CHANGED = "root = false\n"

fun makeMixedCopies(): List<FileCopy> {
    return listOf(
        FileCopy(target = COPY_EDITORCONFIG, standard = COPY_STANDARD),
        FileCopy(
            target = COPY_PYTEST,
            standard = COPY_STANDARD,
            current = COPY_CHANGED,
        ),
        FileCopy(
            target = ".github/pull_request_template.md",
            standard = COPY_STANDARD,
            current = COPY_STANDARD,
        ),
    )
}

fun makeMixedWrites(): List<FileAction.WriteFile> {
    return listOf(
        FileAction.WriteFile(
            path = COPY_EDITORCONFIG,
            content = COPY_STANDARD,
            state = "нет",
        ),
        FileAction.WriteFile(
            path = COPY_PYTEST,
            content = COPY_STANDARD,
            state = "отличается от стандарта",
        ),
    )
}

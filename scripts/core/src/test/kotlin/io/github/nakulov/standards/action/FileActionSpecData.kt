package io.github.nakulov.standards.action

const val WRITE_PATH = ".editorconfig"
const val WRITE_CONTENT = "root = true\n"
const val WRITE_STATE = "отличается от стандарта"
const val WRITE_DESCRIPTION = ".editorconfig: отличается от стандарта"
const val WRITE_REPORT = ".editorconfig: отличается от стандарта — записан, закоммитьте через задачу"
const val LINK_PATH = "/home/u/.local/bin/task"
const val LINK_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
const val NEW_LINK_DESCRIPTION = "/home/u/.local/bin/task: ссылки нет — поставлю ссылку"
const val NEW_LINK_REPORT = "/home/u/.local/bin/task: ссылка поставлена — запись вне репозитория, одна на машину"
const val WRAPPER_LINK_DESCRIPTION = "/home/u/.local/bin/task: обёртка прошлой версии — заменю ссылкой"
const val WRAPPER_LINK_REPORT = "/home/u/.local/bin/task: обёртка заменена ссылкой — запись вне репозитория, " +
    "одна на машину"

fun makeEditorconfigWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = WRITE_PATH,
        content = WRITE_CONTENT,
        state = WRITE_STATE,
    )
}

fun makeNewLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = LINK_PATH,
        target = LINK_TARGET,
        isReplacingWrapper = false,
    )
}

fun makeWrapperLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = LINK_PATH,
        target = LINK_TARGET,
        isReplacingWrapper = true,
    )
}

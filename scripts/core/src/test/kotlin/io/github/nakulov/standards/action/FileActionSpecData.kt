package io.github.nakulov.standards.action

const val WRITE_PATH = ".editorconfig"
const val WRITE_CONTENT = "root = true\n"
const val WRITE_STATE = "отличается от стандарта"
const val WRITE_DESCRIPTION = ".editorconfig: отличается от стандарта"
const val WRITE_REPORT = ".editorconfig: отличается от стандарта — записан, закоммитьте через задачу: task new, " +
    "затем task start <N> <slug> --with-changes"
const val LINK_PATH = "/home/u/.local/bin/task"
const val LINK_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
const val NEW_LINK_DESCRIPTION = "/home/u/.local/bin/task: ссылки нет — поставлю ссылку"
const val NEW_LINK_REPORT = "/home/u/.local/bin/task: ссылка поставлена — запись вне репозитория, одна на машину"
const val WRAPPER_LINK_DESCRIPTION = "/home/u/.local/bin/task: обёртка прошлой версии — заменю ссылкой"
const val WRAPPER_LINK_REPORT = "/home/u/.local/bin/task: обёртка заменена ссылкой — запись вне репозитория, " +
    "одна на машину"

const val SETTINGS_WAS = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
const val SETTINGS_RULE = "Bash(task:*)"
const val ADD_MARKETPLACE_DESCRIPTION = ".claude/settings.json: нет маркетплейса engineering-standards"
const val ADD_MARKETPLACE_REPORT = ".claude/settings.json: маркетплейс engineering-standards добавлен — " +
    "закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
const val REPLACE_MARKETPLACE_DESCRIPTION = ".claude/settings.json: источник маркетплейса engineering-standards " +
    "отличается: {\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}} — заменит на github " +
    "Nakulov/engineering-standards"
const val REPLACE_MARKETPLACE_REPORT = ".claude/settings.json: источник маркетплейса engineering-standards заменён, " +
    "было: {\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}} — закоммитьте через задачу: " +
    "task new, затем task start <N> <slug> --with-changes"
const val ENABLE_PLUGIN_DESCRIPTION = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
    "не включён"
const val ENABLE_PLUGIN_REPORT = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
    "включён — закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
const val ADD_ALLOW_DESCRIPTION = ".claude/settings.json: нет разрешения Bash(task:*)"
const val ADD_ALLOW_REPORT = ".claude/settings.json: разрешение Bash(task:*) добавлено — закоммитьте через " +
    "задачу: task new, затем task start <N> <slug> --with-changes"

fun makeDirectoryMarketplaceReplace(): FileAction.ReplaceMarketplace {
    return FileAction.ReplaceMarketplace(was = SETTINGS_WAS)
}

fun makeTaskAllow(): FileAction.AddAllow {
    return FileAction.AddAllow(rule = SETTINGS_RULE)
}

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

const val FILE_DELETE_PATH = "plans/groomed-plan-core.md"
const val FILE_DELETE_DESCRIPTION = "plans/groomed-plan-core.md: удалить локальную копию"
const val FILE_DELETE_REPORT = "plans/groomed-plan-core.md: локальная копия удалена"

fun makePlanDelete(): FileAction.DeleteFile {
    return FileAction.DeleteFile(path = FILE_DELETE_PATH)
}

const val COPY_FILES_DESCRIPTION = ".worktreeinclude: скопировать в /repo/.worktrees/task-scripts: " +
    "local.properties, .idea/x.xml"
const val COPY_FILES_REPORT = "из .worktreeinclude скопировано: local.properties, .idea/x.xml"

fun makeIncludedCopy(): FileAction.CopyFiles {
    return FileAction.CopyFiles(
        paths = listOf("local.properties", ".idea/x.xml"),
        from = "/repo",
        to = "/repo/.worktrees/task-scripts",
    )
}

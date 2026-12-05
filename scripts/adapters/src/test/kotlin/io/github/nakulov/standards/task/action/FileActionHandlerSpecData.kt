package io.github.nakulov.standards.task.action

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.action.FileAction
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val HANDLER_ROOT = "/repo"
const val HANDLER_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
const val HANDLER_TEMPLATE_PATH = "/repo/.github/ISSUE_TEMPLATE/bug.md"
const val HANDLER_GITHUB_PATH = "/repo/.github"
const val HANDLER_GITIGNORE = ".gitignore"
const val HANDLER_GITIGNORE_PATH = "/repo/.gitignore"
const val HANDLER_CONTENT = "build/\n"
const val HANDLER_OLD_CONTENT = "*.log\n"
const val HANDLER_LINK = "/home/u/.local/bin/task"
const val HANDLER_BIN = "/home/u/.local/bin"
const val HANDLER_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
const val HANDLER_OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
const val TEMPLATE_NOT_WRITTEN_MESSAGE = "/repo/.github/ISSUE_TEMPLATE/bug.md: не записан — проверьте права на " +
    "/repo/.github/ISSUE_TEMPLATE"
const val LINK_NOT_WRITTEN_MESSAGE = "/home/u/.local/bin/task: не записан — проверьте права на /home/u/.local/bin"

const val HANDLER_SETTINGS_PATH = "/repo/.claude/settings.json"
const val HANDLER_FOREIGN_SOURCE = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
const val HANDLER_MARKETPLACE_TEXT = "{\n  \"extraKnownMarketplaces\": {\n    \"engineering-standards\": {\n" +
    "      \"source\": {\n        \"source\": \"github\",\n        \"repo\": \"Nakulov/engineering-standards\"\n" +
    "      }\n    }\n  }\n}\n"
const val HANDLER_FOREIGN_TEXT = "{\"model\": \"opus\", \"extraKnownMarketplaces\": {\"engineering-standards\": " +
    "{\"source\": {\"source\": \"directory\", \"path\": \"/tmp/standards\"}}, \"other\": {}}, \"hooks\": {}}"
const val HANDLER_REPLACED_TEXT = "{\n  \"model\": \"opus\",\n  \"extraKnownMarketplaces\": {\n" +
    "    \"engineering-standards\": {\n      \"source\": {\n        \"source\": \"github\",\n" +
    "        \"repo\": \"Nakulov/engineering-standards\"\n      }\n    },\n    \"other\": {}\n  },\n" +
    "  \"hooks\": {}\n}\n"
const val HANDLER_PLUGINS_TEXT = "{\"enabledPlugins\": {\"other@market\": false}, \"model\": \"opus\"}"
const val HANDLER_ENABLED_TEXT = "{\n  \"enabledPlugins\": {\n    \"other@market\": false,\n" +
    "    \"engineering-standards@engineering-standards\": true\n  },\n  \"model\": \"opus\"\n}\n"
const val HANDLER_ALLOW_TEXT = "{\"permissions\": {\"allow\": [\"Read\"], \"deny\": []}, \"язык\": \"русский\"}"
const val HANDLER_ALLOWED_TEXT = "{\n  \"permissions\": {\n    \"allow\": [\n      \"Read\",\n" +
    "      \"Bash(task:*)\"\n    ],\n    \"deny\": []\n  },\n  \"язык\": \"русский\"\n}\n"

fun makeHandlerMarketplaceReplace(): FileAction.ReplaceMarketplace {
    return FileAction.ReplaceMarketplace(was = HANDLER_FOREIGN_SOURCE)
}

fun makeHandlerTaskAllow(): FileAction.AddAllow {
    return FileAction.AddAllow(rule = "Bash(task:*)")
}

fun makeHandlerFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

// Файл с текстом и папками над ним — состояние диска до действия.
fun makeHandlerFile(
    fileSystem: FileSystem,
    path: String,
    text: String,
): Path {
    val file = fileSystem.getPath(path)
    file.parent
        .createDirectories()
    file.writeText(text)
    return file
}

fun makeHandlerPath(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
}

fun makeTemplateWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = HANDLER_TEMPLATE,
        content = HANDLER_CONTENT,
        state = "нет",
    )
}

fun makeGitignoreWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = HANDLER_GITIGNORE,
        content = HANDLER_CONTENT,
        state = "общий блок отличается от стандарта",
    )
}

fun makeHandlerNewLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = HANDLER_LINK,
        target = HANDLER_TARGET,
        isReplacingWrapper = false,
    )
}

fun makeHandlerWrapperLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = HANDLER_LINK,
        target = HANDLER_TARGET,
        isReplacingWrapper = true,
    )
}

const val HANDLER_PLAN = "plans/groomed-plan-core.md"
const val HANDLER_PLAN_PATH = "/repo/plans/groomed-plan-core.md"
const val HANDLER_PLAN_INNER_PATH = "/repo/plans/groomed-plan-core.md/inner.md"
const val HANDLER_NEIGHBOR_PLAN_PATH = "/repo/plans/other-plan.md"
const val PLAN_NOT_DELETED_MESSAGE = "/repo/plans/groomed-plan-core.md: не удалён — проверьте права на /repo/plans"

fun makeHandlerPlanDelete(): FileAction.DeleteFile {
    return FileAction.DeleteFile(path = HANDLER_PLAN)
}

const val HANDLER_PROPERTIES = "local.properties"
const val HANDLER_IDEA = ".idea/x.xml"
const val HANDLER_COPY_ROOT = "/repo/.worktrees/task-scripts"
const val HANDLER_PROPERTIES_PATH = "/repo/local.properties"
const val HANDLER_IDEA_PATH = "/repo/.idea/x.xml"
const val HANDLER_COPY_PROPERTIES_PATH = "/repo/.worktrees/task-scripts/local.properties"
const val HANDLER_COPY_IDEA_PATH = "/repo/.worktrees/task-scripts/.idea/x.xml"
const val HANDLER_PROPERTIES_TEXT = "sdk.dir=/sdk\n"
const val HANDLER_IDEA_TEXT = "<x/>\n"
const val INCLUDED_NOT_COPIED_MESSAGE = "/repo/local.properties: не скопирован в /repo/.worktrees/task-scripts"

fun makeHandlerIncludedCopy(): FileAction.CopyFiles {
    return FileAction.CopyFiles(
        paths = listOf(HANDLER_PROPERTIES, HANDLER_IDEA),
        from = HANDLER_ROOT,
        to = HANDLER_COPY_ROOT,
    )
}

fun makeHandlerPropertiesCopy(): FileAction.CopyFiles {
    return FileAction.CopyFiles(
        paths = listOf(HANDLER_PROPERTIES),
        from = HANDLER_ROOT,
        to = HANDLER_COPY_ROOT,
    )
}

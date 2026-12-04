package io.github.nakulov.standards.action

const val BRANCH_ACTION_CREATE_DESCRIPTION = "создаст ветку dev от main"
const val BRANCH_ACTION_CREATE_REPORT = "ветка dev создана от main"
const val BRANCH_ACTION_DEFAULT_DESCRIPTION = "основная ветка станет dev"
const val BRANCH_ACTION_DEFAULT_REPORT = "основная ветка — dev, локально: git switch dev"
const val BRANCH_ACTION_DELETE_DESCRIPTION = "удалит ветку main"
const val BRANCH_ACTION_DELETE_REPORT = "ветка main удалена — локально: git fetch --prune"

fun makeReplacingDevCreate(): GitHubAction.CreateBranch {
    return GitHubAction.CreateBranch(
        name = "dev",
        from = "main",
        isDestructive = true,
    )
}

fun makeEmptyRepositoryDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = false)
}

fun makeReplacingDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true)
}

fun makeMainDelete(): GitHubAction.DeleteBranch {
    return GitHubAction.DeleteBranch(name = "main")
}

const val SETTINGS_ACTION_TEXT = "squash_merge_commit_message: COMMIT_MESSAGES → PR_BODY, has_wiki: true → false"

fun makeSquashWikiSettingsUpdate(): GitHubAction.RepositorySetupAction.UpdateRepositorySettings {
    return GitHubAction.RepositorySetupAction.UpdateRepositorySettings(
        changes = listOf(
            SettingChange(
                name = "squash_merge_commit_title",
                from = "PR_TITLE",
                to = "PR_TITLE",
            ),
            SettingChange(
                name = "squash_merge_commit_message",
                from = "COMMIT_MESSAGES",
                to = "PR_BODY",
            ),
            SettingChange(
                name = "has_wiki",
                from = "true",
                to = "false",
            ),
        ),
    )
}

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

const val RULESET_ACTION_CREATE_DESCRIPTION = "нет ruleset standards/tags"
const val RULESET_ACTION_CREATE_REPORT = "создан ruleset standards/tags"
const val RULESET_ACTION_UPDATE_DESCRIPTION = "ruleset standards/dev отличается: enforcement, pull_request"
const val RULESET_ACTION_UPDATE_REPORT = "ruleset standards/dev исправлен"
const val PROTECTION_ACTION_DELETE_DESCRIPTION = "удалит классическую защиту dev — её заменяет ruleset"
const val PROTECTION_ACTION_DELETE_REPORT = "классическая защита dev удалена"

fun makeTagsRulesetCreate(): GitHubAction.RepositorySetupAction.CreateRuleset {
    return GitHubAction.RepositorySetupAction.CreateRuleset(
        ruleset = Ruleset(
            name = "standards/tags",
            target = "tag",
            include = listOf(element = "refs/tags/v*"),
            isActive = true,
            bypassCount = 0,
            rules = listOf(
                RulesetRule.Deletion,
                RulesetRule.Update,
                RulesetRule.NonFastForward,
            ),
        ),
    )
}

fun makeDevRulesetUpdate(): GitHubAction.RepositorySetupAction.UpdateRuleset {
    return GitHubAction.RepositorySetupAction.UpdateRuleset(
        id = 7L,
        ruleset = Ruleset(
            name = "standards/dev",
            target = "branch",
            include = listOf(element = "refs/heads/dev"),
            isActive = true,
            bypassCount = 0,
            rules = listOf(RulesetRule.Deletion),
        ),
        differing = listOf("enforcement", "pull_request"),
    )
}

fun makeDevProtectionDelete(): GitHubAction.RepositorySetupAction.DeleteBranchProtection {
    return GitHubAction.RepositorySetupAction.DeleteBranchProtection(branch = "dev")
}

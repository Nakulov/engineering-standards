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

const val LABEL_ACTION_CREATE_DESCRIPTION = "нет метки type:task"
const val LABEL_ACTION_CREATE_REPORT = "создана метка type:task"
const val LABEL_ACTION_UPDATE_DESCRIPTION = "type:task отличается цветом или описанием"
const val LABEL_ACTION_UPDATE_REPORT = "метка type:task исправлена"
const val LABEL_ACTION_DELETE_USED_DESCRIPTION = "удалит стандартную метку GitHub bug (стоит на задачах)"
const val LABEL_ACTION_DELETE_USED_REPORT = "стандартная метка GitHub bug удалена (стоит на задачах)"
const val LABEL_ACTION_DELETE_UNUSED_DESCRIPTION = "удалит стандартную метку GitHub wontfix (не используется)"
const val LABEL_ACTION_DELETE_UNUSED_REPORT = "стандартная метка GitHub wontfix удалена (не используется)"

fun makeTaskLabelCreate(): GitHubAction.RepositorySetupAction.LabelAction.CreateLabel {
    return GitHubAction.RepositorySetupAction.LabelAction.CreateLabel(label = makeTaskLabel())
}

fun makeTaskLabelUpdate(): GitHubAction.RepositorySetupAction.LabelAction.UpdateLabel {
    return GitHubAction.RepositorySetupAction.LabelAction.UpdateLabel(label = makeTaskLabel())
}

fun makeUsedBugLabelDelete(): GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel {
    return GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel(name = "bug", isDestructive = true)
}

fun makeUnusedWontfixLabelDelete(): GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel {
    return GitHubAction.RepositorySetupAction.LabelAction.DeleteLabel(name = "wontfix", isDestructive = false)
}

private fun makeTaskLabel(): Label {
    return Label(
        name = "type:task",
        color = "0E8A16",
        description = "Тип: задача — изменение с решением и PR",
    )
}

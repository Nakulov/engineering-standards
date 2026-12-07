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

const val BOARD_ACTION_COPY_DESCRIPTION = "нет доски — будет создана копия шаблона «my-service»"
const val BOARD_ACTION_COPY_REPORT = "создана доска «my-service» — копия шаблона"
const val BOARD_ACTION_LINK_DESCRIPTION = "доска https://github.com/users/owner/projects/7 будет связана " +
    "с репозиторием"
const val BOARD_ACTION_LINK_REPORT = "доска https://github.com/users/owner/projects/7 связана с репозиторием"
const val BOARD_ACTION_STATUSES_DESCRIPTION = "нет статусов: Groomed, In review"
const val BOARD_ACTION_STATUSES_REPORT = "добавлены статусы: Groomed, In review"
const val NEW_STATUS_COLOR = "GRAY"

fun makeMyServiceBoardCopy(): GitHubAction.BoardAction.CopyBoard {
    return GitHubAction.BoardAction.CopyBoard(
        templateId = "PVT_template",
        ownerId = "U_1",
        title = "my-service",
    )
}

fun makeFreshBoardLink(): GitHubAction.BoardAction.LinkBoard {
    return GitHubAction.BoardAction.LinkBoard(
        boardId = "PVT_7",
        url = "https://github.com/users/owner/projects/7",
        repositoryId = "R_1",
    )
}

fun makeMissingStatusesUpdate(): GitHubAction.BoardAction.UpdateStatusOptions {
    return GitHubAction.BoardAction.UpdateStatusOptions(
        fieldId = "PVTSSF_1",
        options = listOf(
            StatusOption(
                name = "Backlog",
                color = "BLUE",
                description = "",
                id = "o1",
            ),
            StatusOption(
                name = "Groomed",
                color = NEW_STATUS_COLOR,
                description = "",
            ),
            StatusOption(
                name = "In review",
                color = NEW_STATUS_COLOR,
                description = "",
            ),
            StatusOption(
                name = "Done",
                color = "GREEN",
                description = "",
                id = "o5",
            ),
        ),
    )
}

const val ISSUE_BODY_ACTION_TEXT = "## Проблема\nТекст.\n"
const val ISSUE_BODY_ACTION_DESCRIPTION = "обновить тело #205: части плана"
const val ISSUE_BODY_ACTION_REPORT = "#205: тело задачи обновлено"

fun makeIssueBodyEdit(): GitHubAction.EditIssueBody {
    return GitHubAction.EditIssueBody(issue = 205, body = ISSUE_BODY_ACTION_TEXT)
}

const val PULL_REQUEST_ACTION_HEAD = "task/208-pr-core"
const val PULL_REQUEST_ACTION_TITLE = "task pr работает по схеме ядра"
const val PULL_REQUEST_ACTION_BODY = "Closes #208\n"
const val PULL_REQUEST_ACTION_NUMBER = 318
const val PULL_REQUEST_ACTION_CREATE_DESCRIPTION = "открыть черновик PR из task/208-pr-core в dev"
const val PULL_REQUEST_ACTION_CREATE_REPORT = "PR (черновик) из task/208-pr-core в dev открыт"
const val PULL_REQUEST_ACTION_UPDATE_DESCRIPTION = "обновить заголовок и тело PR #318"
const val PULL_REQUEST_ACTION_UPDATE_REPORT = "PR #318 обновлён"
const val PULL_REQUEST_ACTION_READY_DESCRIPTION = "перевести PR #318 из черновика в ревью"
const val PULL_REQUEST_ACTION_READY_REPORT = "PR #318 готов к ревью"
const val PULL_REQUEST_ACTION_CREATE_READY_DESCRIPTION = "открыть PR из task/208-pr-core в dev"
const val PULL_REQUEST_ACTION_CREATE_READY_REPORT = "PR из task/208-pr-core в dev открыт"

fun makePrCoreCreate(): GitHubAction.PullRequestAction.CreatePullRequest {
    return GitHubAction.PullRequestAction.CreatePullRequest(
        base = "dev",
        head = PULL_REQUEST_ACTION_HEAD,
        title = PULL_REQUEST_ACTION_TITLE,
        body = PULL_REQUEST_ACTION_BODY,
    )
}

fun makePrCoreCreateReady(): GitHubAction.PullRequestAction.CreatePullRequest {
    return GitHubAction.PullRequestAction.CreatePullRequest(
        base = "dev",
        head = PULL_REQUEST_ACTION_HEAD,
        title = PULL_REQUEST_ACTION_TITLE,
        body = PULL_REQUEST_ACTION_BODY,
        isDraft = false,
    )
}

fun makePrCoreUpdate(): GitHubAction.PullRequestAction.UpdatePullRequest {
    return GitHubAction.PullRequestAction.UpdatePullRequest(
        number = PULL_REQUEST_ACTION_NUMBER,
        head = PULL_REQUEST_ACTION_HEAD,
        title = PULL_REQUEST_ACTION_TITLE,
        body = PULL_REQUEST_ACTION_BODY,
    )
}

fun makePrCoreReady(): GitHubAction.PullRequestAction.MarkPullRequestReady {
    return GitHubAction.PullRequestAction.MarkPullRequestReady(
        number = PULL_REQUEST_ACTION_NUMBER,
        head = PULL_REQUEST_ACTION_HEAD,
    )
}

const val TASK_ACTION_LABEL = "type:task"
const val TASK_ACTION_TITLE = "Новая задача"
const val TASK_ACTION_BODY = "## Проблема\n"
const val TASK_ACTION_DESCRIPTION = "создать задачу «$TASK_ACTION_TITLE»: $TASK_ACTION_LABEL"
const val SUBTASK_ACTION_DESCRIPTION = "создать задачу «$TASK_ACTION_TITLE»: $TASK_ACTION_LABEL, подзадача #14"
const val TASK_ACTION_REPORT = "задача создана: $TASK_ACTION_LABEL"
const val SUBTASK_ACTION_REPORT = "задача создана: $TASK_ACTION_LABEL, подзадача #14"
const val TASK_ACTION_PARENT = 14

fun makeTaskCreate(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = TASK_ACTION_LABEL,
        title = TASK_ACTION_TITLE,
        body = TASK_ACTION_BODY,
        blockedBy = emptyList(),
    )
}

fun makeSubtaskCreate(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = TASK_ACTION_LABEL,
        title = TASK_ACTION_TITLE,
        body = TASK_ACTION_BODY,
        blockedBy = emptyList(),
        parent = TASK_ACTION_PARENT,
    )
}

const val STAGE_ACTION_TITLE = "Этап 1"
const val STAGE_ACTION_DESCRIBE = "создать веху «Этап 1»"
const val STAGE_ACTION_REPORT = "веха «Этап 1» создана"

fun makeStageCreate(): GitHubAction.CreateStage {
    return GitHubAction.CreateStage(
        title = STAGE_ACTION_TITLE,
        description = "## Цель\nПилот.",
        due = null,
    )
}

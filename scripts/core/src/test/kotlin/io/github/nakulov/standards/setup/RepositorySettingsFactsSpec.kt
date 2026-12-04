package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class RepositorySettingsFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "настройки: ${case.arg1}" },
        case(
            arg1 = "по стандарту",
            arg2 = makeStandardSettingsFacts(),
            arg3 = makeSettingsOkResult(),
        ),
        case(
            arg1 = "тело squash и wiki",
            arg2 = makeSquashMessageWikiFacts(),
            arg3 = makeSquashMessageWikiResult(),
        ),
        case(
            arg1 = "только заголовок squash",
            arg2 = makeSquashTitleFacts(),
            arg3 = makeSquashTitleResult(),
        ),
        case(
            arg1 = "wiki не пришла",
            arg2 = makeNoWikiFieldFacts(),
            arg3 = makeNoWikiFieldResult(),
        ),
        case(
            arg1 = "оба поля squash",
            arg2 = makeSquashPairFacts(),
            arg3 = makeSquashPairResult(),
        ),
        case(
            arg1 = "squash выключен",
            arg2 = makeNoSquashMergeFacts(),
            arg3 = makeSingleSettingResult(name = "allow_squash_merge", from = "false", to = "true"),
        ),
        case(
            arg1 = "merge-коммит включён",
            arg2 = makeMergeCommitFacts(),
            arg3 = makeSingleSettingResult(name = "allow_merge_commit", from = "true", to = "false"),
        ),
        case(
            arg1 = "rebase включён",
            arg2 = makeRebaseMergeFacts(),
            arg3 = makeSingleSettingResult(name = "allow_rebase_merge", from = "true", to = "false"),
        ),
        case(
            arg1 = "автоудаление веток выключено",
            arg2 = makeKeepBranchFacts(),
            arg3 = makeSingleSettingResult(name = "delete_branch_on_merge", from = "false", to = "true"),
        ),
        case(
            arg1 = "Update branch выключен",
            arg2 = makeNoUpdateBranchFacts(),
            arg3 = makeSingleSettingResult(name = "allow_update_branch", from = "false", to = "true"),
        ),
        case(
            arg1 = "auto-merge включён",
            arg2 = makeAutoMergeFacts(),
            arg3 = makeSingleSettingResult(name = "allow_auto_merge", from = "true", to = "false"),
        ),
        case(
            arg1 = "issues выключены",
            arg2 = makeNoIssuesFacts(),
            arg3 = makeSingleSettingResult(name = "has_issues", from = "false", to = "true"),
        ),
        case(
            arg1 = "projects выключены",
            arg2 = makeNoProjectsFacts(),
            arg3 = makeSingleSettingResult(name = "has_projects", from = "false", to = "true"),
        ),
        case(
            arg1 = "discussions включены",
            arg2 = makeDiscussionsFacts(),
            arg3 = makeSingleSettingResult(name = "has_discussions", from = "true", to = "false"),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideRepositorySettings()
        }
    }
})

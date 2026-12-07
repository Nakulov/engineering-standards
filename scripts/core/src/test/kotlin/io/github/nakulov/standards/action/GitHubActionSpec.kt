package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.lifecycle.Status
import io.kotest.core.spec.style.BehaviorSpec

class GitHubActionSpec : BehaviorSpec({
    val moveCard = GitHubAction.MoveCard(issue = 163, status = Status.IN_REVIEW)

    shouldReturnTest(expected = "перевести #163 в «In review»") {
        moveCard.describe()
    }

    shouldReturnTest(expected = "#163 → In review") {
        moveCard.report()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "перевод карточки не удаляет")) {
        moveCard.isDestructive
    }

    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_DESCRIPTION),
        case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_DESCRIPTION),
        case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_DESCRIPTION),
        case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = SETTINGS_ACTION_TEXT),
        case(arg1 = makeTagsRulesetCreate(), arg2 = RULESET_ACTION_CREATE_DESCRIPTION),
        case(arg1 = makeDevRulesetUpdate(), arg2 = RULESET_ACTION_UPDATE_DESCRIPTION),
        case(arg1 = makeDevProtectionDelete(), arg2 = PROTECTION_ACTION_DELETE_DESCRIPTION),
        case(arg1 = makeTaskLabelCreate(), arg2 = LABEL_ACTION_CREATE_DESCRIPTION),
        case(arg1 = makeTaskLabelUpdate(), arg2 = LABEL_ACTION_UPDATE_DESCRIPTION),
        case(arg1 = makeUsedBugLabelDelete(), arg2 = LABEL_ACTION_DELETE_USED_DESCRIPTION),
        case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_DESCRIPTION),
        case(arg1 = makeMyServiceBoardCopy(), arg2 = BOARD_ACTION_COPY_DESCRIPTION),
        case(arg1 = makeFreshBoardLink(), arg2 = BOARD_ACTION_LINK_DESCRIPTION),
        case(arg1 = makeMissingStatusesUpdate(), arg2 = BOARD_ACTION_STATUSES_DESCRIPTION),
        case(arg1 = makeIssueBodyEdit(), arg2 = ISSUE_BODY_ACTION_DESCRIPTION),
        case(arg1 = makePrCoreCreate(), arg2 = PULL_REQUEST_ACTION_CREATE_DESCRIPTION),
        case(arg1 = makePrCoreCreateReady(), arg2 = PULL_REQUEST_ACTION_CREATE_READY_DESCRIPTION),
        case(arg1 = makePrCoreUpdate(), arg2 = PULL_REQUEST_ACTION_UPDATE_DESCRIPTION),
        case(arg1 = makePrCoreReady(), arg2 = PULL_REQUEST_ACTION_READY_DESCRIPTION),
        case(arg1 = makeTaskCreate(), arg2 = TASK_ACTION_DESCRIPTION),
        case(arg1 = makeSubtaskCreate(), arg2 = SUBTASK_ACTION_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_REPORT),
        case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_REPORT),
        case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_REPORT),
        case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = SETTINGS_ACTION_TEXT),
        case(arg1 = makeTagsRulesetCreate(), arg2 = RULESET_ACTION_CREATE_REPORT),
        case(arg1 = makeDevRulesetUpdate(), arg2 = RULESET_ACTION_UPDATE_REPORT),
        case(arg1 = makeDevProtectionDelete(), arg2 = PROTECTION_ACTION_DELETE_REPORT),
        case(arg1 = makeTaskLabelCreate(), arg2 = LABEL_ACTION_CREATE_REPORT),
        case(arg1 = makeTaskLabelUpdate(), arg2 = LABEL_ACTION_UPDATE_REPORT),
        case(arg1 = makeUsedBugLabelDelete(), arg2 = LABEL_ACTION_DELETE_USED_REPORT),
        case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_REPORT),
        case(arg1 = makeMyServiceBoardCopy(), arg2 = BOARD_ACTION_COPY_REPORT),
        case(arg1 = makeFreshBoardLink(), arg2 = BOARD_ACTION_LINK_REPORT),
        case(arg1 = makeMissingStatusesUpdate(), arg2 = BOARD_ACTION_STATUSES_REPORT),
        case(arg1 = makeIssueBodyEdit(), arg2 = ISSUE_BODY_ACTION_REPORT),
        case(arg1 = makePrCoreCreate(), arg2 = PULL_REQUEST_ACTION_CREATE_REPORT),
        case(arg1 = makePrCoreCreateReady(), arg2 = PULL_REQUEST_ACTION_CREATE_READY_REPORT),
        case(arg1 = makePrCoreUpdate(), arg2 = PULL_REQUEST_ACTION_UPDATE_REPORT),
        case(arg1 = makePrCoreReady(), arg2 = PULL_REQUEST_ACTION_READY_REPORT),
        case(arg1 = makeTaskCreate(), arg2 = TASK_ACTION_REPORT),
        case(arg1 = makeSubtaskCreate(), arg2 = SUBTASK_ACTION_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = true),
        case(arg1 = makeEmptyRepositoryDevDefault(), arg2 = false),
        case(arg1 = makeReplacingDevDefault(), arg2 = true),
        case(arg1 = makeMainDelete(), arg2 = true),
        case(arg1 = makeSquashWikiSettingsUpdate(), arg2 = false),
        case(arg1 = makeTagsRulesetCreate(), arg2 = false),
        case(arg1 = makeDevRulesetUpdate(), arg2 = false),
        case(arg1 = makeDevProtectionDelete(), arg2 = true),
        case(arg1 = makeTaskLabelCreate(), arg2 = false),
        case(arg1 = makeTaskLabelUpdate(), arg2 = false),
        case(arg1 = makeUsedBugLabelDelete(), arg2 = true),
        case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = false),
        case(arg1 = makeMyServiceBoardCopy(), arg2 = false),
        case(arg1 = makeFreshBoardLink(), arg2 = false),
        case(arg1 = makeMissingStatusesUpdate(), arg2 = false),
        case(arg1 = makeIssueBodyEdit(), arg2 = false),
        case(arg1 = makePrCoreCreate(), arg2 = false),
        case(arg1 = makePrCoreCreateReady(), arg2 = false),
        case(arg1 = makePrCoreUpdate(), arg2 = false),
        case(arg1 = makePrCoreReady(), arg2 = false),
        case(arg1 = makeTaskCreate(), arg2 = false),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }

    shouldReturnTest(expected = STAGE_ACTION_DESCRIBE, options = TestOptions(name = "веха: строка вместо выполнения")) {
        makeStageCreate().describe()
    }

    shouldReturnTest(expected = STAGE_ACTION_REPORT, options = TestOptions(name = "веха: строка после выполнения")) {
        makeStageCreate().report()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "создание вехи не удаляет")) {
        makeStageCreate().isDestructive
    }
})

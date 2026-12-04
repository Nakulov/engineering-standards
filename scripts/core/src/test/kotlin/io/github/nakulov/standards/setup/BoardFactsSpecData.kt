package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.BoardAction
import io.github.nakulov.standards.action.StatusOption

const val BOARD_YML_FILE = "board.yml"

// `board.yml` с комментарием и пустой строкой — их разбор пропускает.
const val BOARD_YML_TEXT = "# Доска-шаблон\n\nowner: owner\nnumber: 12\n"
const val BOARD_YML_NO_OWNER_TEXT = "number: 12\n"
const val BOARD_YML_BAD_NUMBER_TEXT = "owner: owner\nnumber: twelve\n"
const val BOARD_YML_MESSAGE = "board.yml: нужны строки «owner: <владелец>» и «number: <номер доски>»"

fun makeBoardTemplateAddress(): BoardTemplateAddress {
    return BoardTemplateAddress(owner = "owner", number = 12)
}

const val BOARD_AREA = "доска"
const val BOARD_REPOSITORY_ID = "R_1"
const val BOARD_OWNER_ID = "U_1"
const val BOARD_REPOSITORY_NAME = "my-service"
const val BOARD_TEMPLATE_ID = "PVT_template"
const val BOARD_FIELD_ID = "PVTSSF_1"
const val BOARD_URL = "https://github.com/users/owner/projects/7"
const val SECOND_BOARD_URL = "https://github.com/users/owner/projects/8"
const val BOARD_ID = "PVT_7"
const val SECOND_BOARD_ID = "PVT_8"
const val NEW_STATUS_COLOR = "GRAY"
const val ITEM_CLOSED = "Item closed"
const val PULL_REQUEST_MERGED = "Pull request merged"
const val TWO_LINKED_BOARDS_MESSAGE = "с репозиторием связано досок: 2 — task работает с одной, лишние отвяжите"
const val TWO_COPIES_MESSAGE = "несвязанные доски «my-service»: $BOARD_URL, $SECOND_BOARD_URL — привяжите вручную"
const val COPY_WITH_ITEMS_MESSAGE = "несвязанные доски «my-service»: $BOARD_URL — привяжите вручную"
const val NO_STATUS_FIELD_MESSAGE = "на доске $BOARD_URL нет поля Status"
const val EXTRA_STATUSES_MESSAGE = "статусы вне стандарта: Blocked — не удаляются: на них могут стоять задачи"
const val DISABLED_WORKFLOWS_MESSAGE = "выключены workflow: $PULL_REQUEST_MERGED — включите: $BOARD_URL/workflows"

fun makeTwoLinkedBoardsFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(
            makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = makeTemplateWorkflows()),
            LinkedBoard(
                id = SECOND_BOARD_ID,
                url = SECOND_BOARD_URL,
                enabledWorkflows = makeTemplateWorkflows(),
            ),
        ),
        owned = emptyList(),
    )
}

fun makeTwoLinkedBoardsResult(): StepResult {
    return makeBoardDeviationResult(text = TWO_LINKED_BOARDS_MESSAGE)
}

fun makeNoBoardFacts(): BoardFacts {
    return makeBoardFacts(linked = emptyList(), owned = emptyList())
}

fun makeCopyBoardResult(): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = listOf(
            BoardAction.CopyBoard(
                templateId = BOARD_TEMPLATE_ID,
                ownerId = BOARD_OWNER_ID,
                title = BOARD_REPOSITORY_NAME,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeFreshCopyFacts(): BoardFacts {
    return makeBoardFacts(linked = emptyList(), owned = listOf(makeFreshCopy(id = BOARD_ID, url = BOARD_URL)))
}

fun makeLinkBoardResult(): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = listOf(
            BoardAction.LinkBoard(
                boardId = BOARD_ID,
                url = BOARD_URL,
                repositoryId = BOARD_REPOSITORY_ID,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeTwoCopiesFacts(): BoardFacts {
    return makeBoardFacts(
        linked = emptyList(),
        owned = listOf(
            makeFreshCopy(id = BOARD_ID, url = BOARD_URL),
            makeFreshCopy(id = SECOND_BOARD_ID, url = SECOND_BOARD_URL),
        ),
    )
}

fun makeTwoCopiesResult(): StepResult {
    return makeBoardDeviationResult(text = TWO_COPIES_MESSAGE)
}

fun makeCopyWithItemsFacts(): BoardFacts {
    return makeBoardFacts(
        linked = emptyList(),
        owned = listOf(
            OwnerBoard(
                id = BOARD_ID,
                title = BOARD_REPOSITORY_NAME,
                url = BOARD_URL,
                itemCount = 3,
                linkedCount = 0,
            ),
        ),
    )
}

fun makeCopyWithItemsResult(): StepResult {
    return makeBoardDeviationResult(text = COPY_WITH_ITEMS_MESSAGE)
}

fun makeTemplateAmongOwnedFacts(): BoardFacts {
    return makeBoardFacts(linked = emptyList(), owned = listOf(makeFreshCopy(id = BOARD_TEMPLATE_ID, url = BOARD_URL)))
}

fun makeSimilarTitleFacts(): BoardFacts {
    return makeBoardFacts(
        linked = emptyList(),
        owned = listOf(
            OwnerBoard(
                id = BOARD_ID,
                title = "my-service old",
                url = BOARD_URL,
                itemCount = 0,
                linkedCount = 0,
            ),
        ),
    )
}

fun makeLinkedElsewhereFacts(): BoardFacts {
    return makeBoardFacts(
        linked = emptyList(),
        owned = listOf(
            OwnerBoard(
                id = BOARD_ID,
                title = BOARD_REPOSITORY_NAME,
                url = BOARD_URL,
                itemCount = 0,
                linkedCount = 1,
            ),
        ),
    )
}

// Без поля Status и с выключенным workflow — workflow уже не проверяются.
fun makeNoStatusFieldFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(
            LinkedBoard(
                id = BOARD_ID,
                url = BOARD_URL,
                enabledWorkflows = listOf(ITEM_CLOSED),
            ),
        ),
        owned = emptyList(),
    )
}

fun makeNoStatusFieldResult(): StepResult {
    return makeBoardDeviationResult(text = NO_STATUS_FIELD_MESSAGE)
}

// Нет Groomed и In review, лишний Blocked — посередине.
fun makeMissingStatusesFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(
            makeLinkedBoard(
                options = listOf(
                    makeBacklogOption(),
                    makeInProgressOption(),
                    makeBlockedOption(),
                    makeDoneOption(),
                ),
                enabledWorkflows = makeTemplateWorkflows(),
            ),
        ),
        owned = emptyList(),
    )
}

// Порядок стандарта, текущие — со своими id, новые — серые без описания, лишний Blocked — в конце.
fun makeMissingStatusesResult(): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = listOf(
            BoardAction.UpdateStatusOptions(
                fieldId = BOARD_FIELD_ID,
                options = listOf(
                    makeBacklogOption(),
                    StatusOption(
                        name = "Groomed",
                        color = NEW_STATUS_COLOR,
                        description = "",
                    ),
                    makeInProgressOption(),
                    StatusOption(
                        name = "In review",
                        color = NEW_STATUS_COLOR,
                        description = "",
                    ),
                    makeDoneOption(),
                    makeBlockedOption(),
                ),
            ),
        ),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = EXTRA_STATUSES_MESSAGE)),
    )
}

fun makeExtraStatusFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(
            makeLinkedBoard(
                options = listOf(
                    makeBacklogOption(),
                    makeGroomedOption(),
                    makeInProgressOption(),
                    makeInReviewOption(),
                    makeDoneOption(),
                    makeBlockedOption(),
                ),
                enabledWorkflows = makeTemplateWorkflows(),
            ),
        ),
        owned = emptyList(),
    )
}

fun makeExtraStatusResult(): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = EXTRA_STATUSES_MESSAGE)),
    )
}

fun makeDisabledWorkflowFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = listOf(ITEM_CLOSED))),
        owned = emptyList(),
    )
}

fun makeDisabledWorkflowResult(): StepResult {
    return makeBoardDeviationResult(text = DISABLED_WORKFLOWS_MESSAGE)
}

fun makeMatchingBoardFacts(): BoardFacts {
    return makeBoardFacts(
        linked = listOf(makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = makeTemplateWorkflows())),
        owned = emptyList(),
    )
}

fun makeMatchingBoardResult(): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

private fun makeBoardFacts(linked: List<LinkedBoard>, owned: List<OwnerBoard>): BoardFacts {
    return BoardFacts(
        repositoryId = BOARD_REPOSITORY_ID,
        ownerId = BOARD_OWNER_ID,
        repositoryName = BOARD_REPOSITORY_NAME,
        linked = linked,
        owned = owned,
        template = BoardTemplate(id = BOARD_TEMPLATE_ID, enabledWorkflows = makeTemplateWorkflows()),
    )
}

private fun makeTemplateWorkflows(): List<String> {
    return listOf(ITEM_CLOSED, PULL_REQUEST_MERGED)
}

private fun makeLinkedBoard(options: List<StatusOption>, enabledWorkflows: List<String>): LinkedBoard {
    return LinkedBoard(
        id = BOARD_ID,
        url = BOARD_URL,
        enabledWorkflows = enabledWorkflows,
        statusField = StatusField(id = BOARD_FIELD_ID, options = options),
    )
}

// Несвязанная пустая доска с названием репозитория: копия шаблона, прерванная до связи.
private fun makeFreshCopy(id: String, url: String): OwnerBoard {
    return OwnerBoard(
        id = id,
        title = BOARD_REPOSITORY_NAME,
        url = url,
        itemCount = 0,
        linkedCount = 0,
    )
}

private fun makeBoardDeviationResult(text: String): StepResult {
    return StepResult(
        area = BOARD_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}

private fun makeStandardOptions(): List<StatusOption> {
    return listOf(
        makeBacklogOption(),
        makeGroomedOption(),
        makeInProgressOption(),
        makeInReviewOption(),
        makeDoneOption(),
    )
}

private fun makeBacklogOption(): StatusOption {
    return StatusOption(
        name = "Backlog",
        color = "BLUE",
        description = "Ещё не взята",
        id = "o1",
    )
}

private fun makeGroomedOption(): StatusOption {
    return StatusOption(
        name = "Groomed",
        color = "PURPLE",
        description = "",
        id = "o2",
    )
}

private fun makeInProgressOption(): StatusOption {
    return StatusOption(
        name = "In progress",
        color = "YELLOW",
        description = "",
        id = "o3",
    )
}

private fun makeInReviewOption(): StatusOption {
    return StatusOption(
        name = "In review",
        color = "ORANGE",
        description = "",
        id = "o4",
    )
}

private fun makeDoneOption(): StatusOption {
    return StatusOption(
        name = "Done",
        color = "GREEN",
        description = "",
        id = "o5",
    )
}

private fun makeBlockedOption(): StatusOption {
    return StatusOption(
        name = "Blocked",
        color = "RED",
        description = "Ждёт другую задачу",
        id = "o9",
    )
}

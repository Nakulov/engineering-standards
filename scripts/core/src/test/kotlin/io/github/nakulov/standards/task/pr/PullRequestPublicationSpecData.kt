package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.PullRequestFacts

const val PUBLICATION_HEAD = "task/13-final"
const val PUBLICATION_BASE = "dev"
const val PUBLICATION_TITLE = "Итоговый PR"
const val PUBLICATION_LINK = "Closes #13"
const val PUBLICATION_CHECK = "./gradlew build"
const val PUBLICATION_MAIN_ROOT = "/repo"
const val PUBLICATION_DONE_FOLDER = "/repo/plans/done"
const val PUBLICATION_PLAN_PATH = "plans/big.md"
const val PUBLICATION_PLAN_TEXT = "# Большая задача\n"
const val PUBLICATION_ARCHIVE_MESSAGE = "Убрать план: Большая задача"
const val PUBLICATION_PR_NUMBER = 321
const val PUBLICATION_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
const val PUBLICATION_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
    "**Вручную:**\n- [ ] Нет.\n"
const val PUBLICATION_NO_AUTOMATIC_TEXT = "## Проверки\n**Вручную:**\n- [ ] Нет.\n"
const val PUBLICATION_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

// internal: PullRequestPublication — internal-тип, публичная функция не может его вернуть; класс не открываем —
// он нужен только ядру.
internal fun makeNewDraftPublication(): PullRequestPublication {
    return makePublication(
        text = PUBLICATION_TEXT,
        plans = emptyList(),
        pullRequest = null,
        isDraft = true,
    )
}

internal fun makeNewReadyPublication(): PullRequestPublication {
    return makePublication(
        text = PUBLICATION_TEXT,
        plans = listOf(makePublicationPlan()),
        pullRequest = null,
        isDraft = false,
    )
}

internal fun makeOpenPublication(): PullRequestPublication {
    return makePublication(
        text = PUBLICATION_TEXT,
        plans = emptyList(),
        pullRequest = makePublicationPullRequest(),
        isDraft = false,
    )
}

internal fun makeNoAutomaticPublication(): PullRequestPublication {
    return makePublication(
        text = PUBLICATION_NO_AUTOMATIC_TEXT,
        plans = emptyList(),
        pullRequest = null,
        isDraft = true,
    )
}

fun makeNewDraftPublicationDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            makePublicationCheck(),
            makePublicationPush(),
            PullRequestAction.CreatePullRequest(
                base = PUBLICATION_BASE,
                head = PUBLICATION_HEAD,
                title = PUBLICATION_TITLE,
                body = PUBLICATION_BODY,
            ),
        ),
    )
}

fun makeNewReadyPublicationDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            GitAction.ArchivePlans(
                paths = listOf(PUBLICATION_PLAN_PATH),
                doneFolder = PUBLICATION_DONE_FOLDER,
                message = PUBLICATION_ARCHIVE_MESSAGE,
            ),
            makePublicationCheck(),
            makePublicationPush(),
            PullRequestAction.CreatePullRequest(
                base = PUBLICATION_BASE,
                head = PUBLICATION_HEAD,
                title = PUBLICATION_TITLE,
                body = PUBLICATION_BODY,
                isDraft = false,
            ),
        ),
    )
}

fun makeOpenPublicationDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            makePublicationCheck(),
            makePublicationPush(),
            PullRequestAction.UpdatePullRequest(
                number = PUBLICATION_PR_NUMBER,
                head = PUBLICATION_HEAD,
                title = PUBLICATION_TITLE,
                body = PUBLICATION_BODY,
            ),
        ),
    )
}

fun makeNoAutomaticPublicationDecision(): Decision {
    return Decision.Refused(text = PUBLICATION_NO_AUTOMATIC_REFUSAL)
}

private fun makePublication(
    text: String,
    plans: List<PlanFile>,
    pullRequest: PullRequestFacts?,
    isDraft: Boolean,
): PullRequestPublication {
    return PullRequestPublication(
        head = PUBLICATION_HEAD,
        base = PUBLICATION_BASE,
        title = PUBLICATION_TITLE,
        text = text,
        link = PUBLICATION_LINK,
        checks = listOf(PUBLICATION_CHECK),
        plans = plans,
        pullRequest = pullRequest,
        mainRoot = PUBLICATION_MAIN_ROOT,
        isDraft = isDraft,
    )
}

private fun makePublicationPlan(): PlanFile {
    return PlanFile(path = PUBLICATION_PLAN_PATH, text = PUBLICATION_PLAN_TEXT)
}

private fun makePublicationPullRequest(): PullRequestFacts {
    return PullRequestFacts(
        number = PUBLICATION_PR_NUMBER,
        isMerged = false,
        isClosingIssue = true,
    )
}

private fun makePublicationCheck(): Action {
    return CheckAction.RunCheck(command = PUBLICATION_CHECK)
}

private fun makePublicationPush(): Action {
    return GitAction.PushBranch(branch = PUBLICATION_HEAD)
}

package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status

const val PLAN_COMMAND_ISSUE = 53
const val PLAN_COMMAND_BRANCH = "long/53-commit-commands"
const val PLAN_COMMAND_SHORT_BRANCH = "task/53-commit-commands"
const val PLAN_COMMAND_PLAN = "plans/commit-commands.md"
const val PLAN_COMMAND_PARTS = "/work/parts.md"
const val PLAN_COMMAND_RELATIVE_PARTS = "parts.md"
const val PLAN_COMMAND_PARTS_TEXT = "## Отклонено\n- вариант — причина\n"
const val PLAN_COMMAND_BODY = "## Проблема\nТекст.\n"
const val PLAN_COMMAND_NO_PLAN_TEXT = "нет plans/commit-commands.md — сначала напишите план"

fun makePlanArgs(): List<String> {
    return listOf(
        "53",
        "commit-commands",
        "--long",
        "--issue-parts",
        PLAN_COMMAND_PARTS,
    )
}

// Файл частей от папки -C (COMMAND_DIRECTORY): тот же /work/parts.md.
fun makeRelativePlanArgs(): List<String> {
    return listOf(
        "53",
        "commit-commands",
        "--long",
        "--issue-parts",
        PLAN_COMMAND_RELATIVE_PARTS,
    )
}

// Без --long ветка task/<N>-<slug>.
fun makeShortPlanArgs(): List<String> {
    return listOf(
        "53",
        "commit-commands",
        "--issue-parts",
        PLAN_COMMAND_PARTS,
    )
}

fun makeNoPlanArgs(): List<String> {
    return emptyList()
}

fun makeWordIssuePlanArgs(): List<String> {
    return listOf(
        "abc",
        "commit-commands",
        "--issue-parts",
        PLAN_COMMAND_PARTS,
    )
}

fun makeNoPartsPlanArgs(): List<String> {
    return listOf("53", "commit-commands")
}

fun makeExtraPlanArgs(): List<String> {
    return listOf(
        "53",
        "commit-commands",
        "extra",
        "--issue-parts",
        PLAN_COMMAND_PARTS,
    )
}

fun makeBadSlugPlanArgs(): List<String> {
    return listOf(
        "53",
        "Bad_Slug",
        "--issue-parts",
        PLAN_COMMAND_PARTS,
    )
}

fun makePlanCommandTask(): TaskFacts {
    return TaskFacts(
        number = PLAN_COMMAND_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.BACKLOG,
    )
}

fun makePlanCommandBranch(): BranchFacts {
    return BranchFacts(
        name = PLAN_COMMAND_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

fun makePlanCommandShortBranch(): BranchFacts {
    return BranchFacts(
        name = PLAN_COMMAND_SHORT_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.standards.fact.Workspace

fun makeFinalRequest(): FinalRequest {
    return FinalRequest(
        issue = FINAL_ISSUE,
        title = FINAL_TITLE,
        bodyPath = FINAL_BODY_PATH,
        checks = listOf(FINAL_CHECK),
    )
}

fun makeDevWorkspace(): Workspace {
    return Workspace(
        root = FINAL_ROOT,
        mainRoot = FINAL_MAIN_ROOT,
        commonDir = FINAL_COMMON_DIR,
        isWorktree = false,
        isClean = true,
        changes = emptyList(),
        currentBranch = FINAL_DEV,
        worktrees = listOf(element = FINAL_ROOT),
    )
}

fun makeDevFinalFacts(): FinalFacts {
    return FinalFacts(workspace = makeDevWorkspace())
}

fun makeNoLongFinalFacts(): FinalFacts {
    return FinalFacts(workspace = makeFinalWorkspaceOnFinal())
}

// Final только в origin: планы читаются из origin/task/13-final.
fun makeRemoteFinalFacts(): FinalFacts {
    return FinalFacts(
        workspace = makeLongWorkspace(),
        longBranch = makeFinalLongBranch(),
        finalBranch = makeRemoteFinalBranch(),
        task = makeFinalTask(),
        body = FINAL_TEXT,
    )
}

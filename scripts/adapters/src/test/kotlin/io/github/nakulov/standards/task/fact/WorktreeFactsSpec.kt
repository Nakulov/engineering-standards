package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class WorktreeFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeWorktreeFileSystem()
    val repository = mockk<GitRepository> {
        every { mainRoot() } returns WORKTREE_MAIN
    }
    val worktrees = mockk<GitWorktrees> {
        every { copyPath(WORKTREE_SLUG) } returns WORKTREE_COPY
        every { openedAt(WORKTREE_BRANCH) } returns WORKTREE_COPY
    }
    val commits = mockk<GitCommits>()
    val files = mockk<FileFacts>()
    val facts = WorktreeFacts(
        repository = repository,
        worktrees = worktrees,
        commits = commits,
        files = files,
        fileSystem = fileSystem,
    )

    shouldReturnTest(expected = makeAbsentCopy(), options = TestOptions(name = "папки копии нет")) {
        facts.getCopy(WORKTREE_SLUG)
    }

    withGivens(
        nameFn = { case -> "папка копии есть, копии репозитория: ${case.arg2}, правки: ${case.arg3}" },
        case(
            arg1 = makeForeignCopy(),
            arg2 = makeMainOnlyWorktrees(),
            arg3 = false,
        ),
        case(
            arg1 = makeCleanCopy(),
            arg2 = makeCopyWorktrees(),
            arg3 = false,
        ),
        case(
            arg1 = makeChangedCopy(),
            arg2 = makeCopyWorktrees(),
            arg3 = true,
        ),
    ) { expected, paths, hasChanges ->
        makeWorktreeFolder(fileSystem, path = WORKTREE_COPY)
        every { worktrees.worktrees() } returns paths
        every { commits.hasChanges(WORKTREE_COPY) } returns hasChanges
        shouldReturnTest(expected) {
            facts.getCopy(WORKTREE_SLUG)
        }
    }

    shouldReturnTest(expected = makeNoIncludedFiles(), options = TestOptions(name = "нет .worktreeinclude")) {
        every { files.findFileText(WORKTREE_LIST) } returns null
        facts.getIncludedFiles()
    }

    given(name = "список .worktreeinclude: файл, папка, шаблон, комментарий, исключение и путь, которого нет") {
        makeWorktreeFile(
            fileSystem,
            path = WORKTREE_PROPERTIES,
            text = WORKTREE_PROPERTIES_TEXT,
        )
        makeWorktreeFolder(fileSystem, path = WORKTREE_IDEA)
        every { files.findFileText(WORKTREE_LIST) } returns WORKTREE_LIST_TEXT
        every { worktrees.includedPaths(WORKTREE_MAIN, WORKTREE_LIST) } returns makeWorktreeIncludedPaths()
        shouldReturnTest(expected = makeListedIncludedFiles()) {
            facts.getIncludedFiles()
        }
    }

    shouldReturnTest(expected = makeCopyWorktrees()) {
        every { worktrees.worktrees() } returns makeCopyWorktrees()
        facts.getWorktrees()
    }

    shouldReturnTest(expected = WORKTREE_COPY, input = WORKTREE_BRANCH) { branch ->
        facts.findOpenedAt(branch)
    }
})

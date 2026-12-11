package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitTags
import io.github.nakulov.standards.task.git.TAGS_COMMIT
import io.github.nakulov.standards.task.git.TAGS_LAST
import io.github.nakulov.standards.task.git.TAGS_REF
import io.github.nakulov.standards.task.git.TAGS_WORKFLOW
import io.github.nakulov.standards.task.git.makeTagCommits
import io.github.nakulov.standards.task.git.makeTagHistory
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val repository = mockk<GitRepository> {
        every { root() } returns ROOT
        every { mainRoot() } returns ROOT
        every { commonDir() } returns COMMON_DIR
        every { isWorktree() } returns false
        every { currentBranch() } returns BRANCH
    }
    val commits = mockk<GitCommits>()
    val worktree = mockk<WorktreeFacts> {
        every { getWorktrees() } returns makeWorktreePaths()
        every { findOpenedAt(BRANCH) } returns WORKTREE
        every { getCopy(WORKTREE_SLUG) } returns makeCleanCopy()
        every { getIncludedFiles() } returns makeListedIncludedFiles()
    }
    val remote = mockk<GitRemote> {
        justRun { fetch() }
    }
    val branches = mockk<GitBranches>()
    val branchBase = mockk<GitBranchBase> {
        every { base(BRANCH) } returns BASE_BRANCH
    }
    val tags = mockk<GitTags> {
        justRun { fetch() }
    }
    val git = GitFacts(
        repository = repository,
        commits = commits,
        worktree = worktree,
        remote = remote,
        branches = branches,
        branchBase = branchBase,
        tags = tags,
    )

    withGivens(
        nameFn = { case -> "изменённые файлы: ${case.arg2}" },
        case(arg1 = makeCleanWorkspace(), arg2 = emptyList<String>()),
        case(arg1 = makeDirtyWorkspace(), arg2 = makeChangedPaths()),
    ) { expected, changes ->
        every { commits.changedPaths() } returns changes
        shouldReturnTest(expected) {
            git.getWorkspace()
        }
    }

    withGivens(
        nameFn = { case -> "origin — предок локальной: ${case.arg2}, локальная — предок origin: ${case.arg3}" },
        case(arg1 = makeBranch(Sync.SAME), arg2 = true, arg3 = true),
        case(arg1 = makeBranch(Sync.AHEAD), arg2 = true, arg3 = false),
        case(arg1 = makeBranch(Sync.BEHIND), arg2 = false, arg3 = true),
        case(arg1 = makeBranch(Sync.DIVERGED), arg2 = false, arg3 = false),
    ) { expected, isRemoteAncestor, isLocalAncestor ->
        every { branches.hasLocalBranch(BRANCH) } returns true
        every { branches.hasRemoteBranch(BRANCH) } returns true
        every { branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH) } returns isRemoteAncestor
        every { branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH) } returns isLocalAncestor
        shouldReturnTest(expected) {
            git.getBranch(BRANCH)
        }
    }

    withGivens(
        nameFn = { case -> "локальная есть: ${case.arg2}, в origin есть: ${case.arg3}" },
        case(arg1 = makeRemoteOnlyBranch(), arg2 = false, arg3 = true),
        case(arg1 = makeLocalOnlyBranch(), arg2 = true, arg3 = false),
    ) { expected, hasLocal, hasRemote ->
        every { branches.hasLocalBranch(BRANCH) } returns hasLocal
        every { branches.hasRemoteBranch(BRANCH) } returns hasRemote
        shouldReturnTest(expected) {
            git.getBranch(BRANCH)
        }
    }

    given(name = "ветка есть локально и в origin") {
        every { branches.hasLocalBranch(BRANCH) } returns true
        every { branches.hasRemoteBranch(BRANCH) } returns true
        every { branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH) } returns true
        every { branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH) } returns true
        `when` {
            git.getBranch(BRANCH)
            then {
                verifySequence {
                    remote.fetch()
                    branches.hasLocalBranch(BRANCH)
                    branches.hasRemoteBranch(BRANCH)
                    branchBase.isAncestor(ancestor = ORIGIN_BRANCH, descendant = BRANCH)
                    branchBase.isAncestor(ancestor = BRANCH, descendant = ORIGIN_BRANCH)
                    branchBase.base(BRANCH)
                    worktree.findOpenedAt(BRANCH)
                }
            }
        }
    }

    shouldReturnTest(expected = makeCleanCopy(), input = WORKTREE_SLUG) { slug ->
        git.getCopy(slug)
    }

    shouldReturnTest(expected = makeListedIncludedFiles()) {
        git.getIncludedFiles()
    }

    shouldReturnTest(expected = makeAddedPaths()) {
        every { repository.addedPaths(ADDED_BASE) } returns makeAddedPaths()
        git.getAddedPaths(ADDED_BASE)
    }

    shouldReturnTest(
        expected = makeAddedPaths(),
        options = TestOptions(name = "файлы, добавленные в ветке: $ADDED_BRANCH"),
    ) {
        every { repository.addedPathsIn(ADDED_BRANCH, ADDED_BASE) } returns makeAddedPaths()
        git.getBranchAddedPaths(ADDED_BRANCH, ADDED_BASE)
    }

    withGivens(
        nameFn = { case -> "long-ветка задачи: ${case.arg2}" },
        case(arg1 = makeRemoteLongBranch(), arg2 = LONG_BRANCH),
        case(arg1 = null, arg2 = null),
    ) { expected, name ->
        every { branches.longBranch(LONG_ISSUE) } returns name
        every { branches.hasLocalBranch(LONG_BRANCH) } returns false
        every { branches.hasRemoteBranch(LONG_BRANCH) } returns true
        every { branchBase.base(LONG_BRANCH) } returns null
        every { worktree.findOpenedAt(LONG_BRANCH) } returns null
        shouldReturnTest(expected) {
            git.findLongBranch(LONG_ISSUE)
        }
    }

    shouldReturnTest(expected = makeTagHistory(), options = TestOptions(name = "история выпуска на origin/dev")) {
        every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
        every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
        every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
        every { tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW) } returns true
        git.getReleaseHistory()
    }

    given(name = "история выпуска — после свежих тегов, workflow — на коммите origin/dev") {
        every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
        every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
        every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
        every { tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW) } returns true
        `when` {
            git.getReleaseHistory()
            then {
                verifySequence {
                    tags.fetch()
                    tags.findLastTag(TAGS_REF)
                    tags.resolveCommit(TAGS_REF)
                    tags.findCommitsSince(TAGS_LAST, TAGS_REF)
                    tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
                }
            }
        }
    }
})

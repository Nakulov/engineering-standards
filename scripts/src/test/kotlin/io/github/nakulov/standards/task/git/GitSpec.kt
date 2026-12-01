package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

// Фасад до перевода команд на факты и действия: каждый метод — пересылка части; проверяется, какой и с чем.
class GitSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val repository = mockk<GitRepository>()
    val branches = mockk<GitBranches>(relaxUnitFun = true)
    val branchBase = mockk<GitBranchBase>(relaxUnitFun = true)
    val remote = mockk<GitRemote>(relaxUnitFun = true)
    val commits = mockk<GitCommits>(relaxUnitFun = true)
    val worktrees = mockk<GitWorktrees>(relaxUnitFun = true)
    val git = Git(
        repository = repository,
        branches = branches,
        branchBase = branchBase,
        remote = remote,
        commits = commits,
        worktrees = worktrees,
    )

    withGivens(
        nameFn = { given -> given.arg1 },
        case(arg1 = "fetch", arg2 = { facade: Git -> facade.fetch() }, arg3 = { remote.fetch() }),
        case(
            arg1 = "createBranch",
            arg2 = { facade: Git -> facade.createBranch(name = "task/1-x", base = "origin/dev") },
            arg3 = { branches.createBranch(name = "task/1-x", base = "origin/dev") },
        ),
        case(
            arg1 = "switchTo",
            arg2 = { facade: Git -> facade.switchTo(name = "task/1-x") },
            arg3 = { branches.switchTo(name = "task/1-x") },
        ),
        case(
            arg1 = "fastForward",
            arg2 = { facade: Git -> facade.fastForward(name = "dev") },
            arg3 = { remote.fastForward(name = "dev") },
        ),
        case(
            arg1 = "detach",
            arg2 = { facade: Git -> facade.detach(ref = "origin/dev") },
            arg3 = { branches.detach(ref = "origin/dev") },
        ),
        case(arg1 = "updateDev", arg2 = { facade: Git -> facade.updateDev() }, arg3 = { branches.updateDev() }),
        case(
            arg1 = "deleteBranch",
            arg2 = { facade: Git -> facade.deleteBranch(name = "task/1-x") },
            arg3 = { branches.deleteBranch(name = "task/1-x") },
        ),
        case(
            arg1 = "push",
            arg2 = { facade: Git -> facade.push(name = "task/1-x") },
            arg3 = { remote.push(name = "task/1-x") },
        ),
        case(
            arg1 = "setBase",
            arg2 = { facade: Git -> facade.setBase(branch = "task/5-v", base = "long/5-v") },
            arg3 = { branchBase.setBase(branch = "task/5-v", base = "long/5-v") },
        ),
        case(
            arg1 = "deleteRemoteBranch",
            arg2 = { facade: Git -> facade.deleteRemoteBranch(name = "long/7-big") },
            arg3 = { remote.deleteRemoteBranch(name = "long/7-big") },
        ),
        case(
            arg1 = "firstCommit",
            arg2 = { facade: Git ->
                facade.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(element = ".github"))
            },
            arg3 = { commits.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(element = ".github")) },
        ),
        case(
            arg1 = "commitPaths",
            arg2 = { facade: Git -> facade.commitPaths(paths = listOf(element = "a.txt"), messageFile = "/tmp/m.txt") },
            arg3 = { commits.commitPaths(paths = listOf(element = "a.txt"), messageFile = "/tmp/m.txt") },
        ),
        case(
            arg1 = "removeAndCommit",
            arg2 = { facade: Git ->
                facade.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П")
            },
            arg3 = { commits.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П") },
        ),
        case(
            arg1 = "addWorktree",
            arg2 = { facade: Git -> facade.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
            arg3 = { worktrees.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
        ),
        case(
            arg1 = "removeWorktree",
            arg2 = { facade: Git -> facade.removeWorktree(path = "/tmp/plan") },
            arg3 = { worktrees.removeWorktree(path = "/tmp/plan") },
        ),
        case(
            arg1 = "addBranchWorktree",
            arg2 = { facade: Git -> facade.addBranchWorktree(path = "/c", name = "task/1-x", base = "origin/dev") },
            arg3 = { worktrees.addBranchWorktree(path = "/c", name = "task/1-x", base = "origin/dev") },
        ),
        case(
            arg1 = "addWorktreeOn",
            arg2 = { facade: Git -> facade.addWorktreeOn(path = "/c", name = "task/1-x") },
            arg3 = { worktrees.addWorktreeOn(path = "/c", name = "task/1-x") },
        ),
        case(
            arg1 = "fastForwardIn",
            arg2 = { facade: Git -> facade.fastForwardIn(path = "/c", name = "long/7-big") },
            arg3 = { remote.fastForwardIn(path = "/c", name = "long/7-big") },
        ),
        case(
            arg1 = "switchIn",
            arg2 = { facade: Git -> facade.switchIn(path = "/c", name = "long/7-big") },
            arg3 = { worktrees.switchIn(path = "/c", name = "long/7-big") },
        ),
        case(
            arg1 = "commitAll",
            arg2 = { facade: Git -> facade.commitAll(path = "/c", message = "Добавить план: Q") },
            arg3 = { commits.commitAll(path = "/c", message = "Добавить план: Q") },
        ),
        case(
            arg1 = "pushHead",
            arg2 = { facade: Git -> facade.pushHead(path = "/c", branch = "task/1-x") },
            arg3 = { remote.pushHead(path = "/c", branch = "task/1-x") },
        ),
        case(
            arg1 = "moveBranch",
            arg2 = { facade: Git -> facade.moveBranch(branch = "long/7-big", commit = "abc123") },
            arg3 = { branches.moveBranch(branch = "long/7-big", commit = "abc123") },
        ),
    ) { _, call, delegate ->
        `when` {
            call(git)
            then {
                verifySequence { delegate() }
            }
        }
    }

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "isWorktree",
            arg2 = { facade: Git -> facade.isWorktree() },
            arg3 = { repository.isWorktree() },
            arg4 = true,
        ),
        case(
            arg1 = "isClean",
            arg2 = { facade: Git -> facade.isClean() },
            arg3 = { repository.isClean() },
            arg4 = false,
        ),
        case(
            arg1 = "hasLocalBranch",
            arg2 = { facade: Git -> facade.hasLocalBranch(name = "dev") },
            arg3 = { branches.hasLocalBranch(name = "dev") },
            arg4 = true,
        ),
        case(
            arg1 = "hasRemoteBranch",
            arg2 = { facade: Git -> facade.hasRemoteBranch(name = "dev") },
            arg3 = { branches.hasRemoteBranch(name = "dev") },
            arg4 = true,
        ),
        case(
            arg1 = "merge",
            arg2 = { facade: Git -> facade.merge(ref = "origin/dev") },
            arg3 = { branches.merge(ref = "origin/dev") },
            arg4 = true,
        ),
        case(
            arg1 = "hasCommits",
            arg2 = { facade: Git -> facade.hasCommits() },
            arg3 = { repository.hasCommits() },
            arg4 = true,
        ),
        case(
            arg1 = "isAncestor",
            arg2 = { facade: Git -> facade.isAncestor(ancestor = "task/1-x", descendant = "origin/dev") },
            arg3 = { branchBase.isAncestor(ancestor = "task/1-x", descendant = "origin/dev") },
            arg4 = true,
        ),
        case(
            arg1 = "hasChanges",
            arg2 = { facade: Git -> facade.hasChanges(path = "/c") },
            arg3 = { commits.hasChanges(path = "/c") },
            arg4 = true,
        ),
    ) { _, call, delegate, expected ->
        shouldReturnTest(expected) {
            every { delegate() } returns expected
            call(git)
        }
    }

    withGivens(
        nameFn = { given -> given.arg1 },
        case(arg1 = "root", arg2 = { facade: Git -> facade.root() }, arg3 = { repository.root() }, arg4 = "/repo"),
        case(
            arg1 = "currentBranch",
            arg2 = { facade: Git -> facade.currentBranch() },
            arg3 = { repository.currentBranch() },
            arg4 = "task/1-x",
        ),
        case(
            arg1 = "commonDir",
            arg2 = { facade: Git -> facade.commonDir() },
            arg3 = { repository.commonDir() },
            arg4 = "/repo/.git",
        ),
        case(
            arg1 = "mainRoot",
            arg2 = { facade: Git -> facade.mainRoot() },
            arg3 = { repository.mainRoot() },
            arg4 = "/repo",
        ),
        case(
            arg1 = "copyPath",
            arg2 = { facade: Git -> facade.copyPath(slug = "x") },
            arg3 = { worktrees.copyPath(slug = "x") },
            arg4 = "/repo/.worktrees/x",
        ),
        case(
            arg1 = "head",
            arg2 = { facade: Git -> facade.head(path = "/c") },
            arg3 = { worktrees.head(path = "/c") },
            arg4 = "abc123",
        ),
    ) { _, call, delegate, expected ->
        shouldReturnTest(expected) {
            every { delegate() } returns expected
            call(git)
        }
    }

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "base",
            arg2 = { facade: Git -> facade.base(branch = "task/5-v") },
            arg3 = { branchBase.base(branch = "task/5-v") },
            arg4 = "long/5-v",
        ),
        case(
            arg1 = "longBranch",
            arg2 = { facade: Git -> facade.longBranch(issue = 7) },
            arg3 = { branches.longBranch(issue = 7) },
            arg4 = "long/7-big",
        ),
        case(
            arg1 = "openedAt",
            arg2 = { facade: Git -> facade.openedAt(branch = "task/1-x") },
            arg3 = { worktrees.openedAt(branch = "task/1-x") },
            arg4 = "/repo/.worktrees/x",
        ),
    ) { _, call, delegate, expected ->
        shouldReturnTest(expected) {
            every { delegate() } returns expected
            call(git)
        }
    }

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "changedPaths",
            arg2 = { facade: Git -> facade.changedPaths() },
            arg3 = { commits.changedPaths() },
            arg4 = listOf(element = "a.txt"),
        ),
        case(
            arg1 = "addedPaths",
            arg2 = { facade: Git -> facade.addedPaths(base = "origin/dev") },
            arg3 = { repository.addedPaths(base = "origin/dev") },
            arg4 = listOf(element = "plans/p.md"),
        ),
        case(
            arg1 = "trackedPaths",
            arg2 = { facade: Git -> facade.trackedPaths(pattern = "*.py") },
            arg3 = { repository.trackedPaths(pattern = "*.py") },
            arg4 = listOf(element = "src/a.py"),
        ),
        case(
            arg1 = "includedPaths",
            arg2 = { facade: Git -> facade.includedPaths(path = "/c", listFile = "/repo/.worktreeinclude") },
            arg3 = { worktrees.includedPaths(path = "/c", listFile = "/repo/.worktreeinclude") },
            arg4 = listOf(element = "local.properties"),
        ),
        case(
            arg1 = "worktrees",
            arg2 = { facade: Git -> facade.worktrees() },
            arg3 = { worktrees.worktrees() },
            arg4 = listOf(element = "/repo"),
        ),
    ) { _, call, delegate, expected ->
        shouldReturnTest(expected) {
            every { delegate() } returns expected
            call(git)
        }
    }
})

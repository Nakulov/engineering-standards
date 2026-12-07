package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.fact.Sync
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class AdapterFactSourceSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val git = mockk<GitFacts> {
        every { getWorkspace() } returns makeCleanWorkspace()
        every { getBranch(BRANCH) } returns makeBranch(Sync.SAME)
        every { getCopy(WORKTREE_SLUG) } returns makeCleanCopy()
        every { getIncludedFiles() } returns makeListedIncludedFiles()
    }
    val gitHub = mockk<GitHubFacts> {
        every { getTask(ISSUE) } returns makeOpenTaskFacts()
        every { getIssueBody(ISSUE) } returns GITHUB_FACTS_BODY
        every { findPullRequest(BRANCH) } returns makeOpenClosingPullRequestFacts()
        every { getEnvironment() } returns makeTokenEnvironment()
    }
    val file = mockk<FileFacts> {
        every { getGitignore() } returns makeProjectGitignoreFacts()
        every { getStandardFiles() } returns makeBareStandardFilesFacts()
        every { getPythonConfig() } returns makeNoPythonConfigFacts()
        every { getTaskLink() } returns makeNoBinTaskLinkFacts()
        every { findFileText(TEXT_FILE_PLAN) } returns TEXT_FILE_PLAN_TEXT
    }
    val settings = mockk<SettingsFacts> {
        every { getPluginSettings() } returns makeConnectedPluginSettingsFacts()
    }
    val repository = mockk<RepositoryFacts> {
        every { getInitialBranch() } returns makeBareMainFacts()
        every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
        every { getRulesets() } returns makeNoDevRulesetFacts()
        every { getBoard() } returns makeLinkedBoardsFacts()
    }
    val release = mockk<PackageReleaseFacts> {
        every { getUpdateFacts() } returns makeInstalledUpdateFacts()
    }
    val source = AdapterFactSource(
        git = git,
        gitHub = gitHub,
        file = file,
        settings = settings,
        repository = repository,
        release = release,
    )

    shouldReturnTest(expected = makeCleanWorkspace()) {
        source.getWorkspace()
    }

    shouldReturnTest(expected = makeBranch(Sync.SAME), input = BRANCH) { name ->
        source.getBranch(name)
    }

    shouldReturnTest(expected = makeOpenTaskFacts(), input = ISSUE) { number ->
        source.getTask(number)
    }

    shouldReturnTest(expected = GITHUB_FACTS_BODY, input = ISSUE) { number ->
        source.getIssueBody(number)
    }

    shouldReturnTest(expected = makeOpenClosingPullRequestFacts(), input = BRANCH) { branch ->
        source.findPullRequest(branch)
    }

    shouldReturnTest(expected = makeTokenEnvironment()) {
        source.getEnvironment()
    }

    shouldReturnTest(expected = makeProjectGitignoreFacts()) {
        source.getGitignore()
    }

    shouldReturnTest(expected = makeBareStandardFilesFacts()) {
        source.getStandardFiles()
    }

    shouldReturnTest(expected = makeNoPythonConfigFacts()) {
        source.getPythonConfig()
    }

    shouldReturnTest(expected = makeNoBinTaskLinkFacts()) {
        source.getTaskLink()
    }

    shouldReturnTest(expected = makeConnectedPluginSettingsFacts()) {
        source.getPluginSettings()
    }

    shouldReturnTest(expected = makeBareMainFacts()) {
        source.getInitialBranch()
    }

    shouldReturnTest(expected = makeCommitMessagesSettingsFacts()) {
        source.getRepositorySettings()
    }

    shouldReturnTest(expected = makeNoDevRulesetFacts()) {
        source.getRulesets()
    }

    shouldReturnTest(expected = makeLinkedBoardsFacts()) {
        source.getBoard()
    }

    shouldReturnTest(expected = TEXT_FILE_PLAN_TEXT, input = TEXT_FILE_PLAN) { path ->
        source.findFileText(path)
    }

    shouldReturnTest(expected = makeCleanCopy(), input = WORKTREE_SLUG) { slug ->
        source.getCopy(slug)
    }

    shouldReturnTest(expected = makeListedIncludedFiles()) {
        source.getIncludedFiles()
    }

    shouldReturnTest(expected = makeInstalledUpdateFacts()) {
        source.getUpdateFacts()
    }
})

package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.setup.RulesetFacts
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class RepositorySetupFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val fileSystem = makeFactsFileSystem()
    val facts = RepositorySetupFacts(
        gitHub,
        launch = makeFactsLaunch(fileSystem),
        devWorkflows = DevWorkflowFacts(gitHub),
    )

    withGivens(
        nameFn = { case -> "настройки: ${case.arg1}" },
        case(
            arg1 = "все поля",
            arg2 = SETUP_FACTS_SETTINGS,
            arg3 = makeCommitMessagesSettingsFacts(),
        ),
        case(
            arg1 = "без прав администратора",
            arg2 = SETUP_FACTS_WITHOUT_ADMIN,
            arg3 = makeWithoutAdminSettingsFacts(),
        ),
    ) { name, response, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { gitHub.read(makeRepositoryArgs()) } returns response
            facts.getRepositorySettings()
        }
    }

    given(name = "ответ настроек не по DTO") {
        every { gitHub.read(makeRepositoryArgs()) } returns SETUP_FACTS_BROKEN
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getRepositorySettings()
        }
    }

    shouldReturnTest(
        expected = RulesetFacts.Unavailable,
        options = TestOptions(name = "ruleset'ы: 403 плана — других запросов нет"),
    ) {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns null
        facts.getRulesets()
    }

    given(name = "ruleset'ы: две страницы, чужой без подробностей, прогон check есть, папки workflow нет") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_RULESET_PAGES
        every { gitHub.read(makeTagsRulesetArgs()) } returns SETUP_FACTS_TAGS_RULESET
        every { gitHub.read(makeDevRulesetArgs()) } returns SETUP_FACTS_DEV_RULESET
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
        every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns null
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldReturnTest(makeTagsAndDevRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset'ов нет, прогон check есть — workflow на dev: ci.yml, README.md, битый broken.yaml") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
        every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns SETUP_FACTS_WORKFLOW_LISTING
        every { gitHub.read(makeCiWorkflowArgs()) } returns SETUP_FACTS_CI_WORKFLOW
        every { gitHub.read(makeBrokenWorkflowArgs()) } returns SETUP_FACTS_BROKEN_WORKFLOW
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldReturnTest(makeDevWorkflowRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset'ов нет, прогон check есть — в папке workflow только README.md") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
        every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns SETUP_FACTS_README_LISTING
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldReturnTest(makeNoWorkflowFilesRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset'ов нет, прогон check есть — три workflow, один без check, имя с пробелом") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
        every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns SETUP_FACTS_THREE_WORKFLOWS_LISTING
        every { gitHub.read(makeSpacedWorkflowArgs()) } returns SETUP_FACTS_CI_WORKFLOW
        every { gitHub.read(makeReleaseWorkflowArgs()) } returns SETUP_FACTS_RELEASE_WORKFLOW
        every { gitHub.read(makeExtraWorkflowArgs()) } returns SETUP_FACTS_EXTRA_WORKFLOW
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldReturnTest(makeMergedWorkflowsRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset'ов нет, прогон check есть — чтение workflow упало") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
        every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns SETUP_FACTS_WORKFLOW_LISTING
        every { gitHub.read(makeCiWorkflowArgs()) } throws makeWorkflowReadFailure()
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldThrowWithMessageTest<TaskError.Failure>(message = SETUP_FACTS_WORKFLOW_READ_MESSAGE) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset'ов нет, ветки dev нет — без check-runs") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns null
        every { gitHub.read(makeWorkflowsArgs()) } returns SETUP_FACTS_ZERO_COUNT
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
        shouldReturnTest(makeNoDevRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "прогона check нет, workflow есть, классическая защита dev есть") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
        every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
        every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ZERO_COUNT
        every { gitHub.read(makeWorkflowsArgs()) } returns SETUP_FACTS_TWO_WORKFLOWS
        every { gitHub.findOrNull(makeDevProtectionArgs()) } returns SETUP_FACTS_PROTECTION
        shouldReturnTest(makeProtectedNoRunRulesetFacts()) {
            facts.getRulesets()
        }
    }

    given(name = "ruleset не по DTO") {
        every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_DEV_PAGES
        every { gitHub.read(makeDevRulesetArgs()) } returns SETUP_FACTS_BROKEN_RULESET
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getRulesets()
        }
    }

    given(name = "метки: две страницы, «используется» — только для стандартных GitHub, bug на задачах") {
        makeFactsFile(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE, text = SETUP_FACTS_LABELS_YML)
        every { gitHub.readPages(SETUP_FACTS_LABELS_PATH) } returns SETUP_FACTS_LABEL_PAGES
        every { gitHub.read(makeBugUsageArgs()) } returns SETUP_FACTS_ONE_ISSUE
        every { gitHub.read(makeGoodFirstIssueUsageArgs()) } returns SETUP_FACTS_NO_ISSUES
        shouldReturnTest(makeRepositoryLabelFacts()) {
            facts.getLabels()
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = SETUP_FACTS_NO_LABELS_MESSAGE) {
        facts.getLabels()
    }

    given(name = "метки: папка на месте labels.yml — не читается") {
        makeFactsFolder(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = SETUP_FACTS_UNREADABLE_LABELS_MESSAGE) {
            facts.getLabels()
        }
    }

    given(name = "метки: ответ не по DTO") {
        makeFactsFile(fileSystem, path = SETUP_FACTS_LABELS_TEMPLATE, text = SETUP_FACTS_LABELS_YML)
        every { gitHub.readPages(SETUP_FACTS_LABELS_PATH) } returns SETUP_FACTS_BROKEN_LABELS
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getLabels()
        }
    }
})

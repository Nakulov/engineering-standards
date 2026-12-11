package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GitTagsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val tags = GitTags(command)

    given(name = "свежие теги origin") {
        every { command.read(makeFetchTagsArgs()) } returns ""
        `when` {
            tags.fetch()
            then {
                verifySequence { command.read(makeFetchTagsArgs()) }
            }
        }
    }

    withGivens(
        nameFn = { case -> "теги выпуска в истории: ${case.arg2}" },
        case(arg1 = TAGS_LAST, arg2 = makeTagLines()),
        case(arg1 = null, arg2 = emptyList<String>()),
    ) { expected, lines ->
        every { command.readLines(makeMergedTagsArgs()) } returns lines
        shouldReturnTest(expected) {
            tags.findLastTag(TAGS_REF)
        }
    }

    shouldReturnTest(expected = TAGS_COMMIT, options = TestOptions(name = "коммит ссылки")) {
        every { command.read(makeResolveArgs()) } returns TAGS_COMMIT
        tags.resolveCommit(TAGS_REF)
    }

    withGivens(
        nameFn = { case -> "коммиты после тега: ${case.arg1}" },
        case(arg1 = TAGS_LAST, arg2 = makeRangeLogArgs()),
        case(arg1 = null, arg2 = makeFullLogArgs()),
    ) { tag, args ->
        every { command.read(args) } returns TAGS_LOG
        shouldReturnTest(expected = makeTagCommits()) {
            tags.findCommitsSince(tag, TAGS_REF)
        }
    }

    withGivens(
        nameFn = { case -> "файл в коммите: ${case.arg2}" },
        case(arg1 = true, arg2 = makeWorkflowLines()),
        case(arg1 = false, arg2 = emptyList<String>()),
    ) { expected, lines ->
        every { command.readLines(makeLsTreeArgs()) } returns lines
        shouldReturnTest(expected) {
            tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
        }
    }

    given(name = "файл в коммите: сбой git") {
        every { command.readLines(makeLsTreeArgs()) } throws TaskError.Failure(message = TAGS_LS_TREE_FAILURE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = TAGS_LS_TREE_FAILURE) {
            tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
        }
    }

    given(name = "тег выпуска отправлен") {
        every { command.read(makeAnnotateArgs()) } returns ""
        every { command.read(makePushTagArgs()) } returns ""
        `when` {
            tags.pushReleaseTag(
                TAGS_NEW,
                TAGS_COMMIT,
                TAGS_NOTES_FILE,
            )
            then {
                verifySequence {
                    command.read(makeAnnotateArgs())
                    command.read(makePushTagArgs())
                }
            }
        }
    }

    // Удаление проверяет строгий мок: вызов без заглушки delete упал бы MockKException, а не сбоем git push.
    given(name = "тег выпуска не отправлен") {
        every { command.read(makeAnnotateArgs()) } returns ""
        every { command.read(makePushTagArgs()) } throws TaskError.Failure(message = TAGS_PUSH_FAILURE)
        every { command.read(makeDeleteTagArgs()) } returns ""
        shouldThrowWithMessageTest<TaskError.Failure>(message = TAGS_PUSH_FAILURE) {
            tags.pushReleaseTag(
                TAGS_NEW,
                TAGS_COMMIT,
                TAGS_NOTES_FILE,
            )
        }
    }
})

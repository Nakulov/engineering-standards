package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.TestOptions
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
})

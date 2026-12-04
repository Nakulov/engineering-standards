package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.pause.Pause
import io.github.nakulov.standards.task.shell.Shell
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitHubSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val shell = mockk<Shell>()
    val pause = mockk<Pause> {
        justRun { sleep(millis = any()) }
    }
    val gitHub = GitHub(shell, pause)

    given(name = "чтение без сбоя") {
        every { shell.run(command = makeViewCommand()) } returns makeTitleResult()
        `when` {
            val out = gitHub.read(makeViewArgs())
            then {
                out shouldBe TITLE
                verifySequence { shell.run(command = makeViewCommand()) }
            }
        }
    }

    given(name = "чтение: 502, повтор успешен") {
        every { shell.run(command = makeViewCommand()) } returnsMany listOf(makeBadGateway(), makeTitleResult())
        `when` {
            val out = gitHub.read(makeViewArgs())
            then {
                out shouldBe TITLE
                verifySequence {
                    shell.run(command = makeViewCommand())
                    pause.sleep(millis = RETRY_PAUSE)
                    shell.run(command = makeViewCommand())
                }
            }
        }
    }

    given(name = "чтение: 502 дважды") {
        every { shell.run(command = makeViewCommand()) } returns makeBadGateway()
        `when` {
            val error = shouldThrow<TaskError.Failure> { gitHub.read(makeViewArgs()) }
            then {
                error.message shouldBe BAD_GATEWAY_MESSAGE
                verifySequence {
                    shell.run(command = makeViewCommand())
                    pause.sleep(millis = RETRY_PAUSE)
                    shell.run(command = makeViewCommand())
                }
            }
        }
    }

    given(name = "чтение: 404 не повторяется") {
        every { shell.run(command = makeViewCommand()) } returns makeNotFound()
        `when` {
            val error = shouldThrow<TaskError.Failure> { gitHub.read(makeViewArgs()) }
            then {
                error.message shouldBe NOT_FOUND_MESSAGE
                verifySequence { shell.run(command = makeViewCommand()) }
            }
        }
    }

    given(name = "запись: 502 не повторяется") {
        every { shell.run(command = makeEditCommand()) } returns makeBadGateway()
        `when` {
            val error = shouldThrow<TaskError.Failure> { gitHub.write(makeEditArgs()) }
            then {
                error.message shouldBe BAD_GATEWAY_MESSAGE
                verifySequence { shell.run(command = makeEditCommand()) }
            }
        }
    }

    given(name = "запись с телом") {
        every {
            shell.run(command = makeRulesetCreateCommand(), input = RULESET_BODY)
        } returns makeRulesetCreateResult()
        `when` {
            val out = gitHub.write(makeRulesetCreateArgs(), input = RULESET_BODY)
            then {
                out shouldBe RULESET_RESPONSE
                verifySequence { shell.run(command = makeRulesetCreateCommand(), input = RULESET_BODY) }
            }
        }
    }

    given(name = "REST-список") {
        every { shell.run(command = makeRestListCommand()) } returns makeIdsResult()
        `when` {
            val ids = gitHub.listRest(path = OPEN_ISSUES_PATH, jq = NUMBERS_JQ)
            then {
                ids shouldBe makeIds()
                verifySequence { shell.run(command = makeRestListCommand()) }
            }
        }
    }

    withGivens(
        nameFn = { case -> "все страницы: ${case.arg1}" },
        case(arg1 = LABELS_PATH, arg2 = makeLabelsPagesCommand()),
        case(arg1 = OPEN_ISSUES_PATH, arg2 = makeIssuesPagesCommand()),
    ) { path, command ->
        shouldReturnTest(PAGES) {
            every { shell.run(command) } returns makePagesResult()
            gitHub.readPages(path)
        }
    }

    given(name = "GraphQL-список") {
        every { shell.run(command = makeGraphqlListCommand()) } returns makeIdsResult()
        `when` {
            val ids = gitHub.listGraphql(
                query = makePagedQuery(),
                jq = ".data.user.projectV2.items.nodes[].id",
                variables = mapOf("n" to "10"),
            )
            then {
                ids shouldBe makeIds()
                verifySequence { shell.run(command = makeGraphqlListCommand()) }
            }
        }
    }

    shouldThrowWithMessageTest<IllegalArgumentException>(message = UNPAGED_QUERY_MESSAGE) {
        gitHub.listGraphql(query = UNPAGED_QUERY, jq = ".", variables = emptyMap())
    }

    shouldReturnTest(emptyList<String>()) {
        every { shell.run(command = makeRestListCommand()) } returns makeEmptyResult()
        gitHub.listRest(path = OPEN_ISSUES_PATH, jq = NUMBERS_JQ)
    }

    withGivens(
        nameFn = { case -> "найти: ${case.arg1}" },
        case(arg1 = "есть", arg2 = makeTitleResult(), arg3 = TITLE),
        case(arg1 = "404", arg2 = makeHttpNotFound(), arg3 = null),
    ) { name, result, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { shell.run(command = makeViewCommand()) } returns result
            gitHub.findOrNull(makeViewArgs())
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_FOUND_MESSAGE) {
        every { shell.run(command = makeViewCommand()) } returns makeNotFound()
        gitHub.findOrNull(makeViewArgs())
    }

    withGivens(
        nameFn = { case -> "прочитать без 403 плана: ${case.arg1}" },
        case(arg1 = "есть", arg2 = makeTitleResult(), arg3 = TITLE),
        case(arg1 = "403 плана", arg2 = makePlanLimited(), arg3 = null),
    ) { name, result, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { shell.run(command = makeViewCommand()) } returns result
            gitHub.readUnlessPlanLimited(makeViewArgs())
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(
        message = NOT_FOUND_MESSAGE,
        options = TestOptions(name = "прочитать без 403 плана: прочая ошибка"),
    ) {
        every { shell.run(command = makeViewCommand()) } returns makeNotFound()
        gitHub.readUnlessPlanLimited(makeViewArgs())
    }

    withGivens(
        nameFn = { case -> "все страницы без 403 плана: ${case.arg1}" },
        case(arg1 = "есть", arg2 = makePagesResult(), arg3 = PAGES),
        case(arg1 = "403 плана", arg2 = makePlanLimited(), arg3 = null),
    ) { name, result, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { shell.run(command = makeRulesetsPagesCommand()) } returns result
            gitHub.readPagesUnlessPlanLimited(RULESETS_PATH)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(
        message = NOT_FOUND_MESSAGE,
        options = TestOptions(name = "все страницы без 403 плана: прочая ошибка"),
    ) {
        every { shell.run(command = makeRulesetsPagesCommand()) } returns makeNotFound()
        gitHub.readPagesUnlessPlanLimited(RULESETS_PATH)
    }
})

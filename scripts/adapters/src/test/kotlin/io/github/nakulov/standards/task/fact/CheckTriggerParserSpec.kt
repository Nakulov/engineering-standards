package io.github.nakulov.standards.task.fact

import com.charleskorn.kaml.YamlException
import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.setup.PullRequestTrigger
import io.kotest.core.spec.style.BehaviorSpec

class CheckTriggerParserSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "триггеры: ${case.arg1}" },
        case(
            arg1 = "on: строковым ключом, кавычки, комментарий",
            arg2 = PARSER_QUOTED_BRANCHES,
            arg3 = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/**"))),
        ),
        case(
            arg1 = "событие строкой",
            arg2 = PARSER_EVENT,
            arg3 = listOf(element = PullRequestTrigger.AnyBranch),
        ),
        case(
            arg1 = "события списком",
            arg2 = PARSER_EVENT_LIST,
            arg3 = listOf(element = PullRequestTrigger.AnyBranch),
        ),
        case(
            arg1 = "pull_request без настроек",
            arg2 = PARSER_NO_SETTINGS,
            arg3 = listOf(element = PullRequestTrigger.AnyBranch),
        ),
        case(
            arg1 = "pull_request_target, branches-ignore строкой",
            arg2 = PARSER_TARGET_IGNORE,
            arg3 = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev"))),
        ),
        case(
            arg1 = "pull_request и pull_request_target",
            arg2 = PARSER_BOTH_EVENTS,
            arg3 = listOf(
                PullRequestTrigger.Branches(patterns = listOf(element = "dev")),
                PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev")),
            ),
        ),
        case(
            arg1 = "pull_request, branches строкой",
            arg2 = PARSER_BRANCHES_STRING,
            arg3 = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
        ),
        case(
            arg1 = "on без значения",
            arg2 = PARSER_ON_WITHOUT_VALUE,
            arg3 = emptyList(),
        ),
        case(
            arg1 = "job с name: check",
            arg2 = PARSER_NAMED_CHECK,
            arg3 = listOf(element = PullRequestTrigger.AnyBranch),
        ),
        case(
            arg1 = "check только на push",
            arg2 = PARSER_PUSH_ONLY,
            arg3 = emptyList(),
        ),
        case(
            arg1 = "pull_request с types, без фильтра веток",
            arg2 = PARSER_TYPES_ONLY,
            arg3 = listOf(element = PullRequestTrigger.AnyBranch),
        ),
        case(
            arg1 = "check без ключа on",
            arg2 = PARSER_WITHOUT_ON,
            arg3 = emptyList(),
        ),
    ) { name, text, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            CheckTriggerParser.parse(text)
        }
    }

    withGivens(
        nameFn = { case -> "без check: ${case.arg1}" },
        case(arg1 = "ключ check, name: Build", arg2 = PARSER_RENAMED_CHECK),
        case(arg1 = "job build", arg2 = PARSER_WITHOUT_CHECK),
        case(arg1 = "без jobs", arg2 = PARSER_WITHOUT_JOBS),
    ) { name, text ->
        shouldReturnTest(expected = null, options = TestOptions(name)) {
            CheckTriggerParser.parse(text)
        }
    }

    withGivens(
        nameFn = { case -> "битый workflow: ${case.arg1}" },
        case(arg1 = "незакрытый список", arg2 = PARSER_UNCLOSED_LIST),
        case(arg1 = "корень — список", arg2 = PARSER_LIST_ROOT),
        case(arg1 = "jobs — список", arg2 = PARSER_JOBS_LIST),
        case(arg1 = "on — список со вложенным списком", arg2 = PARSER_ON_NESTED_LIST),
        case(arg1 = "branches без значения", arg2 = PARSER_BRANCHES_WITHOUT_VALUE),
    ) { name, text ->
        shouldThrowTest<YamlException>(options = TestOptions(name)) {
            CheckTriggerParser.parse(text)
        }
    }
})

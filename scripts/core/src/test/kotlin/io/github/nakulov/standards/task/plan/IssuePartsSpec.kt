package io.github.nakulov.standards.task.plan

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class IssuePartsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "части в тело: ${case.arg1}" },
        case(
            arg1 = "дописать метки",
            arg2 = ISSUE_PARTS_BODY,
            arg3 = ISSUE_PARTS_PARTS,
            arg4 = ISSUE_PARTS_MERGED,
        ),
        case(
            arg1 = "повтор заменяет содержимое меток",
            arg2 = ISSUE_PARTS_MERGED,
            arg3 = ISSUE_PARTS_NEW_PARTS,
            arg4 = ISSUE_PARTS_REMERGED,
        ),
        case(
            arg1 = "повтор без изменений",
            arg2 = ISSUE_PARTS_MERGED,
            arg3 = ISSUE_PARTS_PARTS,
            arg4 = ISSUE_PARTS_MERGED,
        ),
        case(
            arg1 = "повтор на теле с \\r\\n",
            arg2 = ISSUE_PARTS_CRLF_MERGED,
            arg3 = ISSUE_PARTS_NEW_PARTS,
            arg4 = ISSUE_PARTS_REMERGED,
        ),
        case(
            arg1 = "последний раздел тела",
            arg2 = ISSUE_PARTS_BODY,
            arg3 = ISSUE_PARTS_LAST_PARTS,
            arg4 = ISSUE_PARTS_LAST_MERGED,
        ),
        case(
            arg1 = "жирный текст в строке — не подраздел",
            arg2 = ISSUE_PARTS_BODY,
            arg3 = ISSUE_PARTS_BOLD_TEXT_PARTS,
            arg4 = ISSUE_PARTS_BOLD_TEXT_MERGED,
        ),
        case(
            arg1 = "тело без заголовков, частей нет",
            arg2 = ISSUE_PARTS_PLAIN_BODY,
            arg3 = "",
            arg4 = ISSUE_PARTS_PLAIN_MERGED,
        ),
    ) { name, body, parts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            IssueParts.merge(
                body,
                parts,
                planLine = ISSUE_PARTS_PLAN_LINE,
            )
        }
    }

    withGivens(
        nameFn = { case -> "отказ: ${case.arg1}" },
        case(
            arg1 = ISSUE_PARTS_UNKNOWN_MESSAGE,
            arg2 = ISSUE_PARTS_BODY,
            arg3 = ISSUE_PARTS_UNKNOWN_PARTS,
        ),
        case(
            arg1 = ISSUE_PARTS_UNPAIRED_MESSAGE,
            arg2 = ISSUE_PARTS_BROKEN,
            arg3 = ISSUE_PARTS_PARTS,
        ),
        case(
            arg1 = ISSUE_PARTS_SUBHEADING_MESSAGE,
            arg2 = ISSUE_PARTS_BODY,
            arg3 = ISSUE_PARTS_SUBHEADING_PARTS,
        ),
    ) { message, body, parts ->
        shouldThrowWithMessageTest<TaskError.Refusal>(message) {
            IssueParts.merge(
                body,
                parts,
                planLine = ISSUE_PARTS_PLAN_LINE,
            )
        }
    }
})

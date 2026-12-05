package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class PrBodySpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "тело PR: ${case.arg1}" },
        case(
            arg1 = "связь Part of и проверка, подсказки шаблона вырезаны",
            arg2 = PR_BODY_TEXT,
            arg3 = PR_BODY_PART_OF_LINK,
            arg4 = makePrBodyChecks(),
            arg5 = PR_BODY_COMPOSED,
        ),
        case(
            arg1 = "без проверок",
            arg2 = PR_BODY_TEXT,
            arg3 = PR_BODY_CLOSES_LINK,
            arg4 = emptyList<String>(),
            arg5 = PR_BODY_NO_CHECKS,
        ),
        case(
            arg1 = "без заготовки связи — связь первой строкой",
            arg2 = PR_BODY_NO_LINK_TEXT,
            arg3 = PR_BODY_CLOSES_LINK,
            arg4 = emptyList<String>(),
            arg5 = PR_BODY_NO_LINK,
        ),
        case(
            arg1 = "комментарии не на всю строку, в блоке кода и без конца остаются",
            arg2 = PR_BODY_QUOTED_TEXT,
            arg3 = PR_BODY_QUOTED_LINK,
            arg4 = emptyList<String>(),
            arg5 = PR_BODY_QUOTED,
        ),
    ) { name, text, link, checks, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            PrBody.compose(
                text,
                link,
                checks,
            )
        }
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = PR_BODY_NO_AUTOMATIC_MESSAGE) {
        PrBody.compose(
            text = PR_BODY_NO_AUTOMATIC_TEXT,
            link = PR_BODY_CLOSES_LINK,
            checks = emptyList(),
        )
    }
})

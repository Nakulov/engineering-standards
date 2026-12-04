package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class LabelFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "метки: ${case.arg1}" },
        case(
            arg1 = "по стандарту, цвет в другом регистре",
            arg2 = makeLowercaseColorLabelFacts(),
            arg3 = makeOkLabelsResult(),
        ),
        case(
            arg1 = "другое описание",
            arg2 = makeOtherDescriptionLabelFacts(),
            arg3 = makeUpdateTaskLabelResult(),
        ),
        case(
            arg1 = "другой цвет",
            arg2 = makeOtherColorLabelFacts(),
            arg3 = makeUpdateTaskLabelResult(),
        ),
        case(
            arg1 = "репозиторий без меток",
            arg2 = makeEmptyRepositoryLabelFacts(),
            arg3 = makeCreateAllLabelsResult(),
        ),
        case(
            arg1 = "стандартные метки GitHub: bug на задачах, wontfix нет",
            arg2 = makeDefaultsLabelFacts(),
            arg3 = makeDeleteDefaultsResult(),
        ),
        case(
            arg1 = "чужие метки — одна заметка по алфавиту",
            arg2 = makeForeignLabelFacts(),
            arg3 = makeForeignLabelsResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideLabels()
        }
    }

    shouldReturnTest(
        expected = makeStandardLabels(),
        options = TestOptions(name = "labels.yml: комментарий и пустая строка пропускаются"),
    ) {
        LabelFacts.parseLabels(text = LABELS_TEXT, file = LABELS_FILE)
    }

    withGivens(
        nameFn = { case -> "сломанный labels.yml: ${case.arg1}" },
        case(arg1 = LABELS_BAD_LINE_MESSAGE, arg2 = LABELS_BAD_LINE_TEXT),
        case(arg1 = LABELS_MISSING_FIELD_MESSAGE, arg2 = LABELS_MISSING_FIELD_TEXT),
        case(arg1 = LABELS_NAMELESS_MESSAGE, arg2 = LABELS_NAMELESS_TEXT),
        case(arg1 = LABELS_UNQUOTED_MESSAGE, arg2 = LABELS_UNQUOTED_TEXT),
        case(arg1 = LABELS_ESCAPED_MESSAGE, arg2 = LABELS_ESCAPED_TEXT),
    ) { message, text ->
        shouldThrowWithMessageTest<TaskError.Failure>(message) {
            LabelFacts.parseLabels(text, file = LABELS_FILE)
        }
    }
})

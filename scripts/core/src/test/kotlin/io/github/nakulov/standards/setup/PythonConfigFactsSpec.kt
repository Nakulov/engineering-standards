package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class PythonConfigFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "python: ${case.arg1}" },
        case(arg1 = "файлов *.py нет", arg2 = makeNoPythonFacts(), arg3 = makeEmptyPythonResult()),
        case(arg1 = "конфиги по стандарту", arg2 = makeCleanPythonFacts(), arg3 = makeEmptyPythonResult()),
        case(
            arg1 = "ruff.toml и pyproject.toml нет",
            arg2 = makeNoConfigsPythonFacts(),
            arg3 = makeNoConfigsPythonResult(),
        ),
        case(
            arg1 = "копии, заготовка, отклонения",
            arg2 = makeBrokenPythonFacts(),
            arg3 = makeBrokenPythonResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decidePythonConfig()
        }
    }
})

package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val PYTHON_AREA = "python"
const val PYTHON_RUFF_STANDARD = "ruff-standard.toml"
const val PYTHON_PYTEST = "pytest.ini"
const val PYTHON_RUFF_CONFIG = "ruff.toml"
const val PYTHON_COVERAGE = ".coveragerc"
const val PYTHON_STANDARD = "line-length = 120\n"
const val PYTHON_CHANGED = "line-length = 80\n"
const val PYTHON_RUFF_WITH_EXTEND = "  extend = \"ruff-standard.toml\"  \nline-length = 100\n"
const val PYTHON_RUFF_WITHOUT_EXTEND = "line-length = 100\n"
const val PYTHON_PYPROJECT = "[project]\nname = \"demo\"\n[tool.ruff]\n[tool.pytest.ini_options]\n[tool.coverage.run]\n"
const val PYTHON_SEED_STATE = "нет, заготовка — дальше его ведёт проект"
const val PYTHON_NO_EXTEND_TEXT = "ruff.toml: нет строки extend = \"ruff-standard.toml\" — стандарт не действует"
const val PYTHON_DOTFILE_TEXT = ".ruff.toml: ruff читает его вместо ruff.toml — перенесите настройки в ruff.toml"
const val PYTHON_TOOL_RUFF_TEXT = "pyproject.toml: [tool.ruff] не действует рядом с ruff.toml — перенесите " +
    "настройки в ruff.toml"
const val PYTHON_TOOL_PYTEST_TEXT = "pyproject.toml: [tool.pytest] не действует рядом с pytest.ini — настройки " +
    "pytest задаёт стандарт, уберите раздел"
const val PYTHON_TOOL_COVERAGE_TEXT = "pyproject.toml: [tool.coverage] не действует рядом с .coveragerc — " +
    "перенесите настройки в .coveragerc"

fun makeNoPythonFacts(): PythonConfigFacts {
    return PythonConfigFacts(
        hasPythonFiles = false,
        copies = emptyList(),
        seeds = emptyList(),
        hasRuffDotfile = false,
    )
}

// Копии совпадают, заготовки есть, ruff.toml подключает стандарт строкой с отступами.
fun makeCleanPythonFacts(): PythonConfigFacts {
    val copy = FileCopy(
        target = PYTHON_PYTEST,
        standard = PYTHON_STANDARD,
        current = PYTHON_STANDARD,
    )
    val seed = FileCopy(
        target = PYTHON_RUFF_CONFIG,
        standard = PYTHON_STANDARD,
        current = PYTHON_RUFF_WITH_EXTEND,
    )
    return PythonConfigFacts(
        hasPythonFiles = true,
        copies = listOf(copy),
        seeds = listOf(seed),
        hasRuffDotfile = false,
        ruffConfig = PYTHON_RUFF_WITH_EXTEND,
    )
}

// Копии нет и копия отличается, заготовки .coveragerc нет, ruff.toml без extend, рядом .ruff.toml и разделы
// pyproject.toml.
fun makeBrokenPythonFacts(): PythonConfigFacts {
    return PythonConfigFacts(
        hasPythonFiles = true,
        copies = listOf(
            FileCopy(target = PYTHON_RUFF_STANDARD, standard = PYTHON_STANDARD),
            FileCopy(
                target = PYTHON_PYTEST,
                standard = PYTHON_STANDARD,
                current = PYTHON_CHANGED,
            ),
        ),
        seeds = listOf(
            FileCopy(
                target = PYTHON_RUFF_CONFIG,
                standard = PYTHON_STANDARD,
                current = PYTHON_RUFF_WITHOUT_EXTEND,
            ),
            FileCopy(target = PYTHON_COVERAGE, standard = PYTHON_STANDARD),
        ),
        hasRuffDotfile = true,
        ruffConfig = PYTHON_RUFF_WITHOUT_EXTEND,
        pyproject = PYTHON_PYPROJECT,
    )
}

// Проект на Python без ruff.toml и pyproject.toml: заготовки без current.
fun makeNoConfigsPythonFacts(): PythonConfigFacts {
    return PythonConfigFacts(
        hasPythonFiles = true,
        copies = emptyList(),
        seeds = listOf(
            FileCopy(target = PYTHON_RUFF_CONFIG, standard = PYTHON_STANDARD),
            FileCopy(target = PYTHON_COVERAGE, standard = PYTHON_STANDARD),
        ),
        hasRuffDotfile = false,
        ruffConfig = null,
        pyproject = null,
    )
}

fun makeNoConfigsPythonResult(): StepResult {
    return StepResult(
        area = PYTHON_AREA,
        actions = listOf(
            FileAction.WriteFile(
                path = PYTHON_RUFF_CONFIG,
                content = PYTHON_STANDARD,
                state = PYTHON_SEED_STATE,
            ),
            FileAction.WriteFile(
                path = PYTHON_COVERAGE,
                content = PYTHON_STANDARD,
                state = PYTHON_SEED_STATE,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeEmptyPythonResult(): StepResult {
    return StepResult(
        area = PYTHON_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeBrokenPythonResult(): StepResult {
    return StepResult(
        area = PYTHON_AREA,
        actions = listOf(
            FileAction.WriteFile(
                path = PYTHON_RUFF_STANDARD,
                content = PYTHON_STANDARD,
                state = "нет",
            ),
            FileAction.WriteFile(
                path = PYTHON_PYTEST,
                content = PYTHON_STANDARD,
                state = "отличается от стандарта",
            ),
            FileAction.WriteFile(
                path = PYTHON_COVERAGE,
                content = PYTHON_STANDARD,
                state = PYTHON_SEED_STATE,
            ),
        ),
        messages = listOf(
            StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_NO_EXTEND_TEXT),
            StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_DOTFILE_TEXT),
            StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_RUFF_TEXT),
            StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_PYTEST_TEXT),
            StepMessage(kind = MessageKind.DEVIATION, text = PYTHON_TOOL_COVERAGE_TEXT),
        ),
    )
}

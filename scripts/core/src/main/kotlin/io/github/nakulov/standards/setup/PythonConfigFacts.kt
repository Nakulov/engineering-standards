package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

private const val AREA = "python"
private const val RUFF_CONFIG = "ruff.toml"
private const val RUFF_DOTFILE = ".ruff.toml"
private const val PYTEST_CONFIG = "pytest.ini"
private const val COVERAGE_CONFIG = ".coveragerc"
private const val PYPROJECT = "pyproject.toml"
private const val TOOL_RUFF = "[tool.ruff"
private const val TOOL_PYTEST = "[tool.pytest"
private const val TOOL_COVERAGE = "[tool.coverage"
private const val SEED_STATE = "нет, заготовка — дальше его ведёт проект"

/**
 * Факты конфигов Python: [hasPythonFiles] — git отслеживает файлы `*.py`; [copies] — копии стандарта
 * (`ruff-standard.toml`, `pytest.ini`), [seeds] — заготовки проекта (`ruff.toml`, `.coveragerc`); [hasRuffDotfile] —
 * в проекте есть `.ruff.toml`; [ruffConfig] и [pyproject] — тексты файлов проекта, `null` — файла нет.
 */
data class PythonConfigFacts(
    val hasPythonFiles: Boolean,
    val copies: List<FileCopy>,
    val seeds: List<FileCopy>,
    val hasRuffDotfile: Boolean,
    val ruffConfig: String? = null,
    val pyproject: String? = null,
) {

    companion object {

        /** Строка `ruff.toml` проекта, которая подключает стандарт. */
        const val EXTEND_LINE = "extend = \"ruff-standard.toml\""
    }
}

/**
 * Конфиги Python — только в проекте, где git отслеживает файлы `*.py`. Копии стандарта переписываются при
 * расхождении; заготовка пишется, только если её нет: в ней настройки и порог покрытия проекта. Настройки мимо
 * `ruff.toml` — отклонение с советом: ruff их не читает или читает вместо стандарта.
 */
fun PythonConfigFacts.decidePythonConfig(): StepResult {
    if (!hasPythonFiles) {
        return StepResult(
            area = AREA,
            actions = emptyList(),
            messages = emptyList(),
        )
    }
    val seedWrites = seeds.filter { seed -> seed.current == null }
        .map { seed ->
            FileAction.WriteFile(
                path = seed.target,
                content = seed.standard,
                state = SEED_STATE,
            )
        }
    val messages = findDeviations().map { text -> StepMessage(kind = MessageKind.DEVIATION, text = text) }
    return StepResult(
        area = AREA,
        actions = copies.toWrites() + seedWrites,
        messages = messages,
    )
}

// Ruff, pytest и coverage берут первый найденный конфиг: рядом с ruff.toml, pytest.ini и .coveragerc разделы
// pyproject.toml молча не действуют.
private fun PythonConfigFacts.findDeviations(): List<String> {
    val texts = mutableListOf<String>()
    if (ruffConfig != null && PythonConfigFacts.EXTEND_LINE !in toTrimmedLines(ruffConfig)) {
        texts += "$RUFF_CONFIG: нет строки ${PythonConfigFacts.EXTEND_LINE} — стандарт не действует"
    }
    if (hasRuffDotfile) {
        texts += "$RUFF_DOTFILE: ruff читает его вместо $RUFF_CONFIG — перенесите настройки в $RUFF_CONFIG"
    }
    val pyprojectLines = toTrimmedLines(pyproject)
    if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_RUFF) }) {
        texts += "$PYPROJECT: [tool.ruff] не действует рядом с $RUFF_CONFIG — перенесите настройки в $RUFF_CONFIG"
    }
    if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_PYTEST) }) {
        texts += "$PYPROJECT: [tool.pytest] не действует рядом с $PYTEST_CONFIG — " +
            "настройки pytest задаёт стандарт, уберите раздел"
    }
    if (pyprojectLines.any { line -> line.startsWith(prefix = TOOL_COVERAGE) }) {
        texts += "$PYPROJECT: [tool.coverage] не действует рядом с $COVERAGE_CONFIG — " +
            "перенесите настройки в $COVERAGE_CONFIG"
    }
    return texts
}

private fun toTrimmedLines(text: String?): List<String> {
    return text?.lines()
        .orEmpty()
        .map { line -> line.trim() }
}

package io.github.nakulov.standards.repochecks

import io.github.nakulov.standards.setup.PythonConfigFacts
import kotlin.io.path.readLines

private const val TEMPLATE = "templates/project/ruff.toml"

// Исключение KT-TEST-6: читает настоящий шаблон — спека decidePythonConfig работает с текстами в данных и не видит,
// что строка extend, по которой решение проверяет ruff.toml проекта, есть в заготовке.
fun hasRuffSeedExtend(): Boolean {
    val lines = RepoRoot.path
        .resolve(TEMPLATE)
        .readLines()
        .map { line -> line.trim() }
    return PythonConfigFacts.EXTEND_LINE in lines
}

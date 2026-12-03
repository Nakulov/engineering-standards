package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.setup.PythonConfigFacts
import io.github.nakulov.standards.setup.StandardFilesFacts

/**
 * Факты файлов для шагов `setup`: файлы проекта и эталоны папки установки — только чтение;
 * реализация — `:adapters`.
 */
interface FileFactSource {

    /** `.gitignore` проекта и общий блок стандарта. */
    fun getGitignore(): GitignoreFacts

    /** Копии стандарта — шаблоны задач и PR, `.editorconfig` — и шаблоны задач проекта. */
    fun getStandardFiles(): StandardFilesFacts

    /** Конфиги Python проекта и их эталоны; файлов `*.py` в git нет — остальное не читается. */
    fun getPythonConfig(): PythonConfigFacts
}

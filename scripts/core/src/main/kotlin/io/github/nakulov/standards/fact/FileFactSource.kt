package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.GitignoreFacts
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
}

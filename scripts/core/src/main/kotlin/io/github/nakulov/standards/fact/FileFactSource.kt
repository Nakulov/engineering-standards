package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.setup.PythonConfigFacts
import io.github.nakulov.standards.setup.StandardFilesFacts
import io.github.nakulov.standards.setup.TaskLinkFacts

/**
 * Факты файлов: для шагов `setup` — файлы проекта, эталоны папки установки и ссылка `task` на машине, для решений
 * команд — текст файла; только чтение; реализация — `:adapters`.
 */
interface FileFactSource {

    /** `.gitignore` проекта и общий блок стандарта. */
    fun getGitignore(): GitignoreFacts

    /** Копии стандарта — шаблоны задач и PR, `.editorconfig` — и шаблоны задач проекта. */
    fun getStandardFiles(): StandardFilesFacts

    /** Конфиги Python проекта и их эталоны; файлов `*.py` в git нет — остальное не читается. */
    fun getPythonConfig(): PythonConfigFacts

    /** Ссылка `~/.local/bin/task` на установленный task и `PATH`. */
    fun getTaskLink(): TaskLinkFacts

    /** Текст файла [path]: относительный — от корня репозитория папки `-C`, абсолютный — как есть; нет — `null`. */
    fun findFileText(path: String): String?
}

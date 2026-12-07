package io.github.nakulov.standards.fact

import io.github.nakulov.standards.task.update.UpdateFacts

/** Факты версий task для решения `update`: установленная и опубликованные; только чтение, реализация — `:adapters`. */
interface ReleaseFactSource {

    fun getUpdateFacts(): UpdateFacts
}

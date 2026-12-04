package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.RepositorySettingsFacts

/** Факты шагов `setup` над репозиторием GitHub — только чтение; реализация — `:adapters`. */
interface RepositorySetupFactSource {

    /** Настройки репозитория, которые сверяет стандарт. */
    fun getRepositorySettings(): RepositorySettingsFacts
}

package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.LabelFacts
import io.github.nakulov.standards.setup.RepositorySettingsFacts
import io.github.nakulov.standards.setup.RulesetFacts

/** Факты шагов `setup` над репозиторием GitHub — только чтение; реализация — `:adapters`. */
interface RepositorySetupFactSource {

    /** Настройки репозитория, которые сверяет стандарт. */
    fun getRepositorySettings(): RepositorySettingsFacts

    /**
     * Ruleset'ы и классическая защита `dev`;
     * приватный репозиторий на бесплатном плане — [RulesetFacts.Unavailable].
     */
    fun getRulesets(): RulesetFacts

    /** Метки репозитория, эталон из `labels.yml` и стандартные метки GitHub, которые стоят на задачах. */
    fun getLabels(): LabelFacts
}

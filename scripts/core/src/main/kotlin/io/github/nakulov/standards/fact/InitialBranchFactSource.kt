package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.InitialBranchFacts

/** Факты начальной ветки для шага `setup` — только чтение; реализация — `:adapters`. */
interface InitialBranchFactSource {

    /** Ветки репозитория на GitHub; пустой репозиторий — ещё и коммиты локального git. */
    fun getInitialBranch(): InitialBranchFacts
}

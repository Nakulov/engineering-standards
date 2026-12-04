package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.BoardFacts

/** Факты шага `setup` «доска» — только чтение; реализация — `:adapters`. */
interface BoardSetupFactSource {

    /** Доски репозитория и доска-шаблон из `board.yml`; доски владельца — только когда связанных нет. */
    fun getBoard(): BoardFacts
}

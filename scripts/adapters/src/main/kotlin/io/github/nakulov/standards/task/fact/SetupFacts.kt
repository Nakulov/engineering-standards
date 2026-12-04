package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.BoardSetupFactSource
import io.github.nakulov.standards.fact.RepositorySetupFactSource
import jakarta.inject.Inject

/**
 * Факты шагов `setup`: каждый шаг — своим сборщиком, здесь только делегирование портов.
 * Новые шаги `setup` добавляются сюда, конструктор [AdapterFactSource] от них не растёт.
 */
class SetupFacts
@Inject constructor(
    repository: RepositorySetupFacts,
    board: BoardSetupFacts,
) : RepositorySetupFactSource by repository,
    BoardSetupFactSource by board

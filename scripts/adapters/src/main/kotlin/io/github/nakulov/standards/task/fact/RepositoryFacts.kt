package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.BoardSetupFactSource
import io.github.nakulov.standards.fact.InitialBranchFactSource
import io.github.nakulov.standards.fact.RepositorySetupFactSource
import jakarta.inject.Inject

/** Факты о настройке репозитория: начальная ветка, установка, доска. */
class RepositoryFacts
@Inject constructor(
    initialBranch: RepositoryBranchFacts,
    setup: SetupFacts,
) : InitialBranchFactSource by initialBranch,
    RepositorySetupFactSource by setup,
    BoardSetupFactSource by setup

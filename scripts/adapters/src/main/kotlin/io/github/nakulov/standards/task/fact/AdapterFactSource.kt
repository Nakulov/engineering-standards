package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.BoardSetupFactSource
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.fact.FileFactSource
import io.github.nakulov.standards.fact.GitFactSource
import io.github.nakulov.standards.fact.GitHubFactSource
import io.github.nakulov.standards.fact.InitialBranchFactSource
import io.github.nakulov.standards.fact.ReleaseFactSource
import io.github.nakulov.standards.fact.RepositorySetupFactSource
import io.github.nakulov.standards.fact.SettingsFactSource
import jakarta.inject.Inject

/** Сбор фактов для решений команд: каждая область — своим адаптером, здесь только делегирование. */
class AdapterFactSource
@Inject constructor(
    git: GitFacts,
    gitHub: GitHubFacts,
    file: FileFacts,
    settings: SettingsFacts,
    repository: RepositoryFacts,
    release: PackageReleaseFacts,
) : FactSource,
    GitFactSource by git,
    GitHubFactSource by gitHub,
    FileFactSource by file,
    SettingsFactSource by settings,
    InitialBranchFactSource by repository,
    RepositorySetupFactSource by repository,
    BoardSetupFactSource by repository,
    ReleaseFactSource by release

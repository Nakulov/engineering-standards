package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.fact.FileFactSource
import io.github.nakulov.standards.fact.GitFactSource
import io.github.nakulov.standards.fact.GitHubFactSource
import jakarta.inject.Inject

/** Сбор фактов для решений команд: каждая область — своим адаптером, здесь только делегирование. */
class AdapterFactSource
@Inject constructor(
    git: GitFacts,
    gitHub: GitHubFacts,
    file: FileFacts,
) : FactSource,
    GitFactSource by git,
    GitHubFactSource by gitHub,
    FileFactSource by file

package io.github.nakulov.standards.fact

/**
 * Сбор фактов для решения команды — порты областей вместе; реализация — в `:adapters`. Кусок собирается целиком,
 * оболочка команды берёт нужные куски. Новая область — свой порт и строка здесь: порт одной области не растёт до
 * порога `TooManyFunctions`.
 */
interface FactSource :
    GitFactSource,
    GitHubFactSource,
    FileFactSource,
    SettingsFactSource,
    InitialBranchFactSource,
    RepositorySetupFactSource,
    BoardSetupFactSource,
    ReleaseFactSource

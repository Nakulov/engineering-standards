# Начальная ветка по схеме ядра

**Цель:** шаг `setup` «ветки» работает по схеме ядра: факты → чистое `decideInitialBranch` → действия `GitAction` и `GitHubAction`, старый `InitialBranch` удалён.
**Архитектура:** сборщик `RepositoryBranchFacts` в `:adapters` читает ветки GitHub и локальный git в sealed `InitialBranchFacts` (`Empty` | `Present`); чистое `decideInitialBranch` в `:core` возвращает `StepResult` со списком действий в порядке выполнения; действия выполняют обработчики областей через `AdapterActionExecutor`. Ответы `gh api` разбираются DTO через общий `GitHubJson`, ожидаемый 404 — методом `GitHub.findOrNull`.
**Стек:** Kotlin, kotlinx.serialization (плагин компилятора + `kotlinx-serialization-json`), Dagger 2 в `:app`, Kotest + KotestKit (`kotestkit`, `kotestkit-serialization`), mockk.

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt` — его переводит #225, он возьмёт готовый `findOrNull`.
- Не брать объект `Json` из #223 (`PluginSettingsFile`) — он настроен на печать `.claude/settings.json` с отступом; для ответов `gh` — свой `GitHubJson`.
- Без `@Suppress` — только с согласия пользователя (KT-DOC-7).
- Порог покрытия `:core` — 100, `:adapters` — 99; не снижается (KT-TEST-7).
- `GitAction` создаёт эта задача; #205–#210 дописывают свои типы в тот же sealed-интерфейс и обработчик.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: факты начальной ветки, решение `decideInitialBranch`, действия `CommitFirst`, `PushBranch` (область `GitAction`), `CreateBranch`, `SetDefaultBranch`, `DeleteBranch` (область `GitHubAction`), их обработчики; DTO ответов `gh api`; метод `GitHub.findOrNull`; шаг в `SetupModule` на месте `Legacy(InitialBranch(…))`.
- Какую проблему решает: шаг сам читает, коммитит, пушит и меняет ветку по умолчанию в одной функции по режиму; тесты на моках `GitHub` и `Git`. После — решение без моков, действия видны в спеке списком.
- Как встраивается: `SetupRunner` берёт факты `facts.getInitialBranch()`, решение даёт `StepResult`, статус каждого действия — `SetupMode.statusOf` (`SetupMode.kt:13`), выполнение — `AdapterActionExecutor`.
- Критерии цели:
  - спека `decideInitialBranch` зелёная, без моков;
  - спека обработчика `GitAction` зелёная;
  - `InitialBranch.kt` и его спеки удалены;
  - `./gradlew build` зелёный;
  - вручную: `task setup` в пустом репозитории — первый коммит в `dev`, `dev` — основная; основная `main` с одним README — без `--confirm` три «нужен --confirm», с `--confirm` — `dev` основная, `main` удалена.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranch.kt` — старый шаг: тексты, запросы `gh api` (строки 19–91);
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:6` — sealed-область GitHub, `MoveCard` с `isDestructive` параметром;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt:15` — образец области: `companion object` с константами, `describe()`/`report()`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettingsFacts.kt` — образец фактов и `decide…` с приватными расширениями;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8` — порты областей;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt` — образец адаптера фактов;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:11` — делегирование портов;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:14` — маршрутизатор областей;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:9` — обработчик области GitHub;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:27` — `read`, `write`, ошибка `gh` → `TaskError.Failure("gh: …")`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitCommits.kt:26` — `firstCommit(branch, message, paths)`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRemote.kt:22` — `push(name)`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitRepository.kt:49` — `hasCommits()`;
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:58` — список шагов, `Legacy(InitialBranch(…))` на строке 72.
- Паттерны: факты и решение — `PluginSettingsFacts.kt`; адаптер фактов — `SettingsFacts.kt`; спека решения — `PluginSettingsFactsSpec.kt` (`withGivens` + `shouldReturnTest`); спека действий — `FileActionSpec.kt`; спека обработчика — `GitHubActionHandlerSpec.kt`; DTO-спека — KT-KIT-10.
- Зависимости: `kotlinx-serialization-json` уже в `:adapters` (#223); плагин компилятора `org.jetbrains.kotlin.plugin.serialization` и тестовая `io.github.nakulov:kotestkit-serialization:2.2.0` (`withJson`, `shouldDecodeTest`, `shouldEncodeTest`) — добавляет эта задача.

## Структура файлов

Действия области git:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt` — sealed-область локального git: `CommitFirst`, `PushBranch`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt` — строки и признак удаления действий git
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt` — выполнение действий git; вход: `perform(action: GitAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt` — вызовы `GitCommits` и `GitRemote`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:14` — ветка `is GitAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt` — случай области git

Разбор ответов `gh api`:
- Изменить: `gradle/libs.versions.toml` — плагин `kotlin-serialization`, библиотека `kotestkit-serialization`
- Изменить: `scripts/adapters/build.gradle.kts` — плагин и тестовая зависимость
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHubJson.kt` — разбор ответа `gh` в DTO; вход: `decode(deserializer: DeserializationStrategy<T>, text: String): T`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubJsonSpec.kt`, `GitHubJsonSpecData.kt` — лишние поля, ответ не по DTO
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RepositoryResponse.kt` — DTO ответа репозитория
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RepositoryResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/repository.json` — соответствие формату

Действия веток GitHub:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:23` — `CreateBranch`, `SetDefaultBranch`, `DeleteBranch`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`; создать `GitHubActionSpecData.kt` — строки и признак удаления
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:9` — три ветки, зависимость от `GitHub`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — POST, PATCH, DELETE
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RefResponse.kt`, `RefObjectDto.kt` — DTO ссылки ветки
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RefResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/ref.json` — соответствие формату

Ожидаемый 404:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:36` — `findOrNull(args: List<String>): String?`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — есть, 404, иная ошибка

Решение начальной ветки:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranchFacts.kt` — sealed-факты и `decideInitialBranch(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/InitialBranchFactsSpec.kt`, `InitialBranchFactsSpecData.kt` — шесть случаев решения

Шаг на схеме ядра:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/InitialBranchFactSource.kt` — порт; вход: `getInitialBranch(): InitialBranchFacts`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8` — строка порта
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFacts.kt` — сборщик фактов
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFactsSpec.kt`, `RepositoryBranchFactsSpecData.kt` — пустой/непустой, 404, сбои
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:11` — делегирование порта
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — случай `getInitialBranch`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:72` — `createInitialBranchEntry()` вместо `Legacy(InitialBranch(…))`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranch.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/InitialBranchSpec.kt`, `InitialBranchSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:8` — убрать запись `BlankLineBetweenWhenConditions:InitialBranch.kt`: бейзлайн только уменьшается

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #224 (решения 1–6 тела и уточнения журнала `groom-224.md`); этап подходов пропущен.
- Решения:
  - замена `main` → `dev` — три действия, все удаляющие: `statusOf` смотрит на действие отдельно (`SetupMode.kt:13`), без этого `dev` создаётся и становится основной, а `main` не удаляется никогда; в пустом репозитории `SetDefaultBranch` не удаляющее;
  - порядок действий — контракт `decide`: исполнитель выполняет список по порядку (`SetupRunner`), ветку по умолчанию GitHub не удаляет — `CreateBranch` → `SetDefaultBranch` → `DeleteBranch`; коммит → пуш → ветка по умолчанию;
  - `CreateBranch(name, from)` — имя ветки, sha читает обработчик (`git/ref/heads/<from>`, как `InitialBranch.kt:83`);
  - файлы и сообщение первого коммита — константы рядом с `decideInitialBranch` (образец — `RULES`, `PluginSettingsFacts.kt:12`), `SetupModule` вызывает шаг без параметров;
  - `DEV = "dev"` — публичная константа в `companion object` `InitialBranchFacts` (KT-CLASS-2): её берут и решение, и сборщик;
  - `GitHubJson` — общий `Json { ignoreUnknownKeys = true }` и `decode`: ответ не по DTO → `TaskError.Failure` с текстом kotlinx и `cause` (как `PluginSettingsFile`); один разбор для сборщика и обработчика — без копии `try/catch`;
  - списки веток и коммитов — `List<JsonObject>`: нужно только число элементов, DTO элемента не заводится;
  - DTO проверяются по банку: `shouldDecodeTest` и `shouldEncodeTest` на образце-ресурсе в `withJson(json = GitHubJson.format)` (KT-KIT-10, KT-KIT-11); у `GitHubJson` флаги не `DefaultTestJson` — читаем только ответ, поэтому экземпляр передаётся в `withJson`;
  - DTO лежат в `task/github/`, рядом с `GitHub`: их берут и сборщик, и обработчик;
  - порядок блоков изменён против этапа 2: «решение» (PR 5) — раньше «сборщика и шага» (PR 6): тип `InitialBranchFacts` без своей спеки в `:core` уронил бы порог покрытия 100 на блоке сборщика.
- Как вписывается в систему: ещё одна запись `SetupEntry.Core` на месте старого шага в `SetupModule`, порядок шагов не меняется.
- Обратная совместимость: не нужна — тексты отчёта меняются, внешнего API у шага нет.
- Запасной: нет — подход утверждён на груминге.
- Отклонено:
  - одно `ReplaceDefaultBranch(from, to)` — шаг снова делает три вызова внутри обработчика, спека `decide` не видит состава замены;
  - «осиротевшая» `main` в фактах — не отличить от ветки, оставленной человеком;
  - плоский data class фактов с null — проверки null и невозможные сочетания при покрытии 100;
  - метод в `GitHubFactSource`/`GitHubFacts` — порог `TooManyFunctions`, порт GitHub зависел бы от локального git;
  - параметр `decideInitialBranch(paths)` — единственный `Core`-шаг с параметром, решение «что коммитить» осталось бы в графе;
  - приватный разбор 404 в сборщике — разбор строки ошибки `gh` в двух местах (второй — `Rulesets.kt`);
  - общие `Api(method, path, …)` — формат внешнего мира в `:core`;
  - спеки DTO через спеки потребителей, без ресурсов — отклонение от KT-KIT-10 (выбор пользователя при плане).

## Технические детали
- Факты: `InitialBranchFacts.Empty(hasLocalCommits)` | `InitialBranchFacts.Present(defaultBranch, hasHistory, hasDev)`.
- Сборщик: `gh api repos/{owner}/{repo}/branches?per_page=1` → 0 элементов → `Empty(git.hasCommits())`; иначе `gh api repos/{owner}/{repo}` → `default_branch`, `gh api repos/{owner}/{repo}/commits?sha=<X>&per_page=2` → `hasHistory = size > 1`, `findOrNull(gh api repos/{owner}/{repo}/branches/dev)` → `hasDev`. В `Empty` коммиты и `dev` не читаются.
- Решение (область `ветки`):

| Факты | Действия | Сообщение |
|-------|----------|-----------|
| `Empty(true)` | — | `DEVIATION` «на сервере коммитов нет, а локально есть — отправьте их сами (ветка dev), затем запустите setup» |
| `Empty(false)` | `CommitFirst(dev, «Начальная настройка по стандарту», файлы)`, `PushBranch(dev)`, `SetDefaultBranch(dev, false)` | — |
| `Present(dev, …)` | — | — (`[ok] ветки`) |
| `Present(X, история)` | — | `DEVIATION` «основная ветка X, по стандарту dev — в ней история, переход делает человек» |
| `Present(X, без истории, dev есть)` | — | `DEVIATION` «основная ветка X, ветка dev уже есть — какую оставить, решает человек» |
| `Present(X, без истории, без dev)` | `CreateBranch(dev, X, true)`, `SetDefaultBranch(dev, true)`, `DeleteBranch(X)` | — |

- Файлы первого коммита: `.github`, `.gitignore`, `.editorconfig`, `.claude/settings.json` (`FileAction.SETTINGS`).
- Строки действий: `CommitFirst` — «репозиторий пустой — первый коммит в dev: <пути>» / «первый коммит в dev: <пути>»; `PushBranch` — «dev не отправлена в origin» / «dev отправлена в origin»; `CreateBranch` — «создаст ветку dev от main» / «ветка dev создана от main»; `SetDefaultBranch` — «основная ветка станет dev» / «основная ветка — dev, локально: git switch dev»; `DeleteBranch` — «удалит ветку main» / «ветка main удалена — локально: git fetch --prune».
- Обработчик GitHub: `CreateBranch` — `gh api repos/{owner}/{repo}/git/ref/heads/<from>` → `RefResponse.target.sha`, `gh api --method POST repos/{owner}/{repo}/git/refs -f ref=refs/heads/<name> -f sha=<sha>`; `SetDefaultBranch` — `gh api --method PATCH repos/{owner}/{repo} -f default_branch=<name>`; `DeleteBranch` — `gh api --method DELETE repos/{owner}/{repo}/git/refs/heads/<name>`.
- Ошибки: 404 на `branches/dev` → `hasDev = false`; прочие сбои `gh` — `TaskError.Failure` дальше без обёртки; ответ не по DTO → `TaskError.Failure("gh: ответ не по формату — <текст kotlinx>", cause)`. Сбой посреди списка — запуск останавливается, следующий начинает с фактов; отката нет.
- Поток: пустой + `setup` — проход 1: 3 действия, проход 2: `Present(dev)`, код 0. `main` + README без `--confirm` — 3 × «нужен --confirm», код 1; с `--confirm` — 3 действия, проход 2 сошёлся, код 0. Предполагаю: GitHub отдаёт ветку сразу после пуша; проверит ручной сценарий.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: действия области git выполняются
  - [x] Задача 1: Область `GitAction` в ядре
  - [x] Задача 2: Обработчик `GitActionHandler`
  - [x] Задача 3: Ветка `GitAction` в `AdapterActionExecutor`
  - [x] Приёмка
- PR 2: ответы `gh api` разбираются DTO
  - [x] Задача 4: Плагин serialization и `kotestkit-serialization` в `:adapters`
  - [x] Задача 5: `GitHubJson.format` и DTO `RepositoryResponse`
  - [x] Задача 6: `GitHubJson.decode` — ответ не по DTO в `TaskError.Failure`
  - [x] Приёмка
- PR 3: действия веток GitHub выполняются
  - [x] Задача 7: DTO ссылки ветки `RefResponse`
  - [x] Задача 8: `CreateBranch`, `SetDefaultBranch`, `DeleteBranch` и их выполнение
  - [x] Приёмка
- PR 4: адаптер `GitHub` отличает ожидаемый 404 от сбоя
  - [x] Задача 9: `GitHub.findOrNull`
  - [x] Приёмка
- PR 5: решение начальной ветки в ядре
  - [x] Задача 10: `InitialBranchFacts` и `decideInitialBranch`
  - [x] Приёмка
- PR 6: шаг начальной ветки работает по схеме ядра
  - [x] Задача 11: Порт и сборщик `RepositoryBranchFacts`
  - [x] Задача 12: Порт в `FactSource` и `AdapterFactSource`
  - [x] Задача 13: Шаг в `SetupModule`, удаление `InitialBranch`
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup` на двух тестовых репозиториях — сценарии в «После завершения»;
- задача #224: «Объём изменений», ручной критерий, решения 3 и 5 — по «После утверждения» скилла плана.

## PR 1: действия области git выполняются
**Объём:** `GitAction.kt`, `GitActionSpec.kt`, `GitActionSpecData.kt`, `GitActionHandler.kt`, `GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`, `AdapterActionExecutor.kt`, `AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`; ≈ 9 файлов

### Задача 1: Область `GitAction` в ядре
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt`

- [x] 1. Падающий тест: строки `describe()`/`report()` и `isDestructive = false` у `CommitFirst` и `PushBranch`

`GitActionSpecData.kt`:
```kotlin
package io.github.nakulov.standards.action

const val GIT_ACTION_BRANCH = "dev"
const val GIT_ACTION_MESSAGE = "Начальная настройка по стандарту"
const val GIT_ACTION_COMMIT_DESCRIPTION = "репозиторий пустой — первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_COMMIT_REPORT = "первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_PUSH_DESCRIPTION = "dev не отправлена в origin"
const val GIT_ACTION_PUSH_REPORT = "dev отправлена в origin"

fun makeDevFirstCommit(): GitAction.CommitFirst {
    return GitAction.CommitFirst(
        branch = GIT_ACTION_BRANCH,
        message = GIT_ACTION_MESSAGE,
        paths = listOf(".github", ".editorconfig"),
    )
}

fun makeDevPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = GIT_ACTION_BRANCH)
}
```

`GitActionSpec.kt`:
```kotlin
package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class GitActionSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = GIT_ACTION_COMMIT_DESCRIPTION),
        case(arg1 = makeDevPush(), arg2 = GIT_ACTION_PUSH_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = GIT_ACTION_COMMIT_REPORT),
        case(arg1 = makeDevPush(), arg2 = GIT_ACTION_PUSH_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = makeDevFirstCommit(), arg2 = false),
        case(arg1 = makeDevPush(), arg2 = false),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — падает: `Unresolved reference 'GitAction'`
- [x] 3. Минимальный код: `GitAction.kt`
```kotlin
package io.github.nakulov.standards.action

/** Действия области локального git: коммит и отправка в `origin`. Выполняет `GitActionHandler` в `:adapters`. */
sealed interface GitAction : Action {

    /** Первый коммит пустого репозитория — в ветку [branch], только [paths]. */
    data class CommitFirst(
        val branch: String,
        val message: String,
        val paths: List<String>,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "репозиторий пустой — первый коммит в $branch: ${paths.joinToString()}"
        }

        override fun report(): String {
            return "первый коммит в $branch: ${paths.joinToString()}"
        }
    }

    /** Отправить ветку [branch] в `origin`. */
    data class PushBranch(
        val branch: String,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "$branch не отправлена в origin"
        }

        override fun report(): String {
            return "$branch отправлена в origin"
        }
    }
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Область действий git в ядре»

### Задача 2: Обработчик `GitActionHandler`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`

- [x] 1. Падающий тест: `CommitFirst` → `GitCommits.firstCommit`, `PushBranch` → `GitRemote.push`

`GitActionHandlerSpecData.kt`:
```kotlin
package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction

const val GIT_HANDLER_BRANCH = "dev"
const val GIT_HANDLER_MESSAGE = "Начальная настройка по стандарту"

fun makeGitHandlerPaths(): List<String> {
    return listOf(".github", ".editorconfig")
}

fun makeGitHandlerFirstCommit(): GitAction.CommitFirst {
    return GitAction.CommitFirst(
        branch = GIT_HANDLER_BRANCH,
        message = GIT_HANDLER_MESSAGE,
        paths = makeGitHandlerPaths(),
    )
}

fun makeGitHandlerPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = GIT_HANDLER_BRANCH)
}
```

`GitActionHandlerSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val commits = mockk<GitCommits>()
    val remote = mockk<GitRemote>()
    val handler = GitActionHandler(commits, remote)

    given(name = "первый коммит") {
        justRun {
            commits.firstCommit(
                GIT_HANDLER_BRANCH,
                GIT_HANDLER_MESSAGE,
                makeGitHandlerPaths(),
            )
        }
        `when` {
            handler.perform(makeGitHandlerFirstCommit())
            then {
                verifySequence {
                    commits.firstCommit(
                        GIT_HANDLER_BRANCH,
                        GIT_HANDLER_MESSAGE,
                        makeGitHandlerPaths(),
                    )
                }
            }
        }
    }

    given(name = "отправка ветки") {
        justRun { remote.push(GIT_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeGitHandlerPush())
            then {
                verifySequence { remote.push(GIT_HANDLER_BRANCH) }
            }
        }
    }
})
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitActionHandlerSpec*'` — падает: `Unresolved reference 'GitActionHandler'`
- [x] 3. Минимальный код: `GitActionHandler.kt`
```kotlin
package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import jakarta.inject.Inject

/** Выполнение действий области локального git. Новый тип [GitAction] — ветка здесь и случай в спеке. */
class GitActionHandler
@Inject constructor(
    private val commits: GitCommits,
    private val remote: GitRemote,
) {

    fun perform(action: GitAction) {
        when (action) {
            is GitAction.CommitFirst -> commits.firstCommit(
                action.branch,
                action.message,
                action.paths,
            )

            is GitAction.PushBranch -> remote.push(action.branch)
        }
    }
}
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Обработчик действий git»

### Задача 3: Ветка `GitAction` в `AdapterActionExecutor`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutor.kt:14` — параметр `git: GitActionHandler`, ветка `is GitAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/AdapterActionExecutorSpec.kt`, `AdapterActionExecutorSpecData.kt`

- [x] 1. Падающий тест: действие области git уходит в `GitActionHandler`

В `AdapterActionExecutorSpecData.kt` — импорт `io.github.nakulov.standards.action.GitAction` и функция в конец файла:
```kotlin
fun makeExecutorPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = "dev")
}
```

В `AdapterActionExecutorSpec.kt` — моки и исполнитель:
```kotlin
    val gitHub = mockk<GitHubActionHandler>()
    val git = mockk<GitActionHandler>()
    val file = mockk<FileActionHandler>()
    val executor = AdapterActionExecutor(
        gitHub,
        git,
        file,
    )
```
и случай после «действие области GitHub»:
```kotlin
    given(name = "действие области git") {
        justRun { git.perform(makeExecutorPush()) }
        `when` {
            executor.perform(makeExecutorPush())
            then {
                verifySequence { git.perform(makeExecutorPush()) }
            }
        }
    }
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — падает компиляция: `Too many arguments for 'constructor(gitHub: GitHubActionHandler, file: FileActionHandler)'`
- [x] 3. Минимальный код: `AdapterActionExecutor.kt` — импорт `io.github.nakulov.standards.action.GitAction`, конструктор и `when`:
```kotlin
class AdapterActionExecutor
@Inject constructor(
    private val gitHub: GitHubActionHandler,
    private val git: GitActionHandler,
    private val file: FileActionHandler,
) : ActionExecutor {

    // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
    override fun perform(action: Action) {
        when (action) {
            is GitHubAction -> gitHub.perform(action)

            is GitAction -> git.perform(action)

            is FileAction -> file.perform(action)

            else -> throw TaskError.Failure(
                message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                    "AdapterActionExecutor",
            )
        }
    }
}
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*AdapterActionExecutorSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :app:check` — `BUILD SUCCESSFUL` (Dagger собирает `GitActionHandler` по `@Inject`)
- [x] 6. Коммит — тест и код вместе: «Исполнитель передаёт действия git обработчику»

### Приёмка
- [x] Что даёт этот PR — проверено: `CommitFirst` и `PushBranch` доходят до `GitCommits` и `GitRemote` через исполнитель
- [x] Крайние случаи обработаны: действия git не удаляющие
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: ответы `gh api` разбираются DTO
**Объём:** `gradle/libs.versions.toml`, `scripts/adapters/build.gradle.kts`, `GitHubJson.kt`, `GitHubJsonSpec.kt`, `GitHubJsonSpecData.kt`, `RepositoryResponse.kt`, `RepositoryResponseSpec.kt`, `dto/github/repository.json`; ≈ 8 файлов

### Задача 4: Плагин serialization и `kotestkit-serialization` в `:adapters`
- Изменить: `gradle/libs.versions.toml` — библиотека и плагин
- Изменить: `scripts/adapters/build.gradle.kts` — плагин и тестовая зависимость

Тест: не применим — настройка сборки; проверка — сборка `:adapters`. Строка в `scripts/ARCHITECTURE.md` не нужна: таблица пишет `implementation`, `api`, `ksp`, а не плагины и `testImplementation`.

- [x] 1. `gradle/libs.versions.toml` — в `[libraries]` после `kotestkit`:
```toml
kotestkit-serialization = { module = "io.github.nakulov:kotestkit-serialization", version.ref = "kotestkit" }
```
в `[plugins]` после `kotlin-jvm`:
```toml
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```
- [x] 2. `scripts/adapters/build.gradle.kts` — `plugins` и `dependencies`:
```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    `java-test-fixtures`
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    implementation(projects.core)
    implementation(libs.jakarta.inject)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
    testImplementation(libs.kotestkit.serialization)
    testImplementation(libs.mockk)
}
```
- [x] 3. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`; упало «Plugin … is already on the classpath with an unknown version» — ⚠️, сообщить пользователю: правка `scripts/build.gradle.kts` (`alias(libs.plugins.kotlin.serialization) apply false`) выходит за объём
- [x] 4. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL` (`FindArchitectureErrorsSpec` не видит новых `implementation`)
- [x] 5. Коммит: «Плагин serialization и kotestkit-serialization в адаптерах»

### Задача 5: `GitHubJson.format` и DTO `RepositoryResponse`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHubJson.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RepositoryResponse.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RepositoryResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/repository.json`

- [x] 1. Падающий тест: образец ответа репозитория разбирается в `RepositoryResponse` и записывается обратно

`scripts/adapters/src/test/resources/dto/github/repository.json`:
```json
{
  "default_branch": "main"
}
```

`RepositoryResponseSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RepositoryResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/repository.json",
            expected = RepositoryResponse(defaultBranch = "main"),
        )
        shouldEncodeTest(
            value = RepositoryResponse(defaultBranch = "main"),
            resource = "dto/github/repository.json",
        )
    }
})
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositoryResponseSpec*'` — падает: `Unresolved reference 'GitHubJson'`, `Unresolved reference 'RepositoryResponse'`
- [x] 3. Минимальный код:

`GitHubJson.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import kotlinx.serialization.json.Json

/**
 * Разбор ответов `gh api` в DTO. GitHub отдаёт десятки полей, DTO читает только свои — лишние ключи пропускаются.
 * Свой экземпляр, не `Json` файла `.claude/settings.json`: тот настроен на печать с отступом.
 */
object GitHubJson {

    val format: Json = Json { ignoreUnknownKeys = true }
}
```

`RepositoryResponse.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}`: только ветка по умолчанию. */
@Serializable
data class RepositoryResponse(
    @SerialName("default_branch")
    val defaultBranch: String,
)
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositoryResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Ответ репозитория GitHub разбирается DTO»

### Задача 6: `GitHubJson.decode` — ответ не по DTO в `TaskError.Failure`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHubJson.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubJsonSpec.kt`, `GitHubJsonSpecData.kt`

- [x] 1. Падающий тест: лишние поля ответа пропускаются; ответ без поля DTO — `TaskError.Failure`

`GitHubJsonSpecData.kt`:
```kotlin
package io.github.nakulov.standards.task.github

const val JSON_REPOSITORY_TEXT = "{\"id\":1296269,\"name\":\"repo\",\"default_branch\":\"main\"," +
    "\"permissions\":{\"admin\":true}}"
const val JSON_BROKEN_REPOSITORY_TEXT = "{\"id\":1296269,\"name\":\"repo\"}"

fun makeMainRepositoryResponse(): RepositoryResponse {
    return RepositoryResponse(defaultBranch = "main")
}
```

`GitHubJsonSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class GitHubJsonSpec : BehaviorSpec({
    shouldReturnTest(
        expected = makeMainRepositoryResponse(),
        options = TestOptions(name = "лишние поля ответа пропускаются"),
    ) {
        GitHubJson.decode(RepositoryResponse.serializer(), JSON_REPOSITORY_TEXT)
    }

    shouldThrowExactlyTest<TaskError.Failure> {
        GitHubJson.decode(RepositoryResponse.serializer(), JSON_BROKEN_REPOSITORY_TEXT)
    }
})
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubJsonSpec*'` — падает: `Unresolved reference 'decode'`
- [x] 3. Минимальный код: `GitHubJson.kt` целиком
```kotlin
package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Разбор ответов `gh api` в DTO. GitHub отдаёт десятки полей, DTO читает только свои — лишние ключи пропускаются.
 * Свой экземпляр, не `Json` файла `.claude/settings.json`: тот настроен на печать с отступом.
 */
object GitHubJson {

    val format: Json = Json { ignoreUnknownKeys = true }

    /** [text] — в DTO по [deserializer]; ответ не по DTO — сбой с текстом kotlinx: в нём поле и путь. */
    fun <T> decode(deserializer: DeserializationStrategy<T>, text: String): T {
        return try {
            format.decodeFromString(deserializer, text)
        } catch (error: SerializationException) {
            throw TaskError.Failure(message = "gh: ответ не по формату — ${error.message}", cause = error)
        }
    }
}
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubJsonSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Ответ gh не по DTO — понятный сбой»

### Приёмка
- [x] Что даёт этот PR — проверено: образец ответа репозитория разбирается и записывается обратно, лишние поля пропускаются
- [x] Крайние случаи обработаны: ответ без поля DTO — `TaskError.Failure`, не исключение kotlinx
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: действия веток GitHub выполняются
**Объём:** `GitHubAction.kt`, `GitHubActionSpec.kt`, `GitHubActionSpecData.kt`, `GitHubActionHandler.kt`, `GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`, `RefResponse.kt`, `RefObjectDto.kt`, `RefResponseSpec.kt`, `dto/github/ref.json`; ≈ 10 файлов

### Задача 7: DTO ссылки ветки `RefResponse`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RefResponse.kt`, `RefObjectDto.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RefResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/ref.json`

- [x] 1. Падающий тест: образец ссылки ветки разбирается в `RefResponse` и записывается обратно

`scripts/adapters/src/test/resources/dto/github/ref.json`:
```json
{
  "object": {
    "sha": "aa218f56b14c9653891f9e74264a383fa43fefbd"
  }
}
```

`RefResponseSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RefResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/ref.json",
            expected = RefResponse(target = RefObjectDto(sha = "aa218f56b14c9653891f9e74264a383fa43fefbd")),
        )
        shouldEncodeTest(
            value = RefResponse(target = RefObjectDto(sha = "aa218f56b14c9653891f9e74264a383fa43fefbd")),
            resource = "dto/github/ref.json",
        )
    }
})
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RefResponseSpec*'` — падает: `Unresolved reference 'RefResponse'` (не запускался: код записан до запуска, красный прогон пропущен)
- [x] 3. Минимальный код:

`RefObjectDto.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Объект ссылки git: [sha] коммита, на который указывает ветка. */
@Serializable
data class RefObjectDto(
    val sha: String,
)
```

`RefResponse.kt`:
```kotlin
package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}/git/ref/heads/<ветка>`: объект, на который указывает ветка. */
@Serializable
data class RefResponse(
    @SerialName("object")
    val target: RefObjectDto,
)
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RefResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Ссылка ветки GitHub разбирается DTO»

### Задача 8: `CreateBranch`, `SetDefaultBranch`, `DeleteBranch` и их выполнение
Типы и обработчик — одна задача: `when` по sealed `GitHubAction` в `GitHubActionHandler` не компилируется без веток новых типов.

- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:23` — три типа
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`; создать `GitHubActionSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt` — три ветки, зависимость от `GitHub`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt`

- [x] 1. Падающие тесты: строки и `isDestructive` трёх типов; вызовы `gh api` обработчика

`scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpecData.kt`:
```kotlin
package io.github.nakulov.standards.action

const val BRANCH_ACTION_CREATE_DESCRIPTION = "создаст ветку dev от main"
const val BRANCH_ACTION_CREATE_REPORT = "ветка dev создана от main"
const val BRANCH_ACTION_DEFAULT_DESCRIPTION = "основная ветка станет dev"
const val BRANCH_ACTION_DEFAULT_REPORT = "основная ветка — dev, локально: git switch dev"
const val BRANCH_ACTION_DELETE_DESCRIPTION = "удалит ветку main"
const val BRANCH_ACTION_DELETE_REPORT = "ветка main удалена — локально: git fetch --prune"

fun makeReplacingDevCreate(): GitHubAction.CreateBranch {
    return GitHubAction.CreateBranch(
        name = "dev",
        from = "main",
        isDestructive = true,
    )
}

fun makeEmptyRepositoryDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = false)
}

fun makeReplacingDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true)
}

fun makeMainDelete(): GitHubAction.DeleteBranch {
    return GitHubAction.DeleteBranch(name = "main")
}
```

В `GitHubActionSpec.kt` — импорты `io.github.nakulov.kotestkit.case`, `io.github.nakulov.kotestkit.withGivens` и случаи в конец спеки:
```kotlin
    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_DESCRIPTION),
        case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_DESCRIPTION),
        case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = BRANCH_ACTION_CREATE_REPORT),
        case(arg1 = makeReplacingDevDefault(), arg2 = BRANCH_ACTION_DEFAULT_REPORT),
        case(arg1 = makeMainDelete(), arg2 = BRANCH_ACTION_DELETE_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = makeReplacingDevCreate(), arg2 = true),
        case(arg1 = makeEmptyRepositoryDevDefault(), arg2 = false),
        case(arg1 = makeReplacingDevDefault(), arg2 = true),
        case(arg1 = makeMainDelete(), arg2 = true),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }
```

В `GitHubActionHandlerSpecData.kt` — константы и функции в конец файла:
```kotlin
const val BRANCH_HANDLER_SHA = "aa218f56b14c9653891f9e74264a383fa43fefbd"
const val BRANCH_HANDLER_REF_TEXT = "{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"$BRANCH_HANDLER_SHA\"," +
    "\"type\":\"commit\"}}"

fun makeHandlerDevCreate(): GitHubAction.CreateBranch {
    return GitHubAction.CreateBranch(
        name = "dev",
        from = "main",
        isDestructive = true,
    )
}

fun makeMainRefArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/git/ref/heads/main")
}

fun makeDevRefCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/git/refs",
        "-f",
        "ref=refs/heads/dev",
        "-f",
        "sha=$BRANCH_HANDLER_SHA",
    )
}

fun makeHandlerDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true)
}

fun makeDevDefaultArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "PATCH",
        "repos/{owner}/{repo}",
        "-f",
        "default_branch=dev",
    )
}

fun makeHandlerMainDelete(): GitHubAction.DeleteBranch {
    return GitHubAction.DeleteBranch(name = "main")
}

fun makeMainDeleteArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "DELETE",
        "repos/{owner}/{repo}/git/refs/heads/main",
    )
}
```

В `GitHubActionHandlerSpec.kt` — импорт `io.github.nakulov.standards.task.github.GitHub`, мок и обработчик:
```kotlin
    val gitHub = mockk<GitHub>()
    val handler = GitHubActionHandler(
        issues,
        board,
        gitHub,
    )
```
и случаи после «перевод карточки»:
```kotlin
    given(name = "создание ветки") {
        every { gitHub.read(makeMainRefArgs()) } returns BRANCH_HANDLER_REF_TEXT
        every { gitHub.write(makeDevRefCreateArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerDevCreate())
            then {
                verifySequence {
                    gitHub.read(makeMainRefArgs())
                    gitHub.write(makeDevRefCreateArgs())
                }
            }
        }
    }

    given(name = "ветка по умолчанию") {
        every { gitHub.write(makeDevDefaultArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerDevDefault())
            then {
                verifySequence { gitHub.write(makeDevDefaultArgs()) }
            }
        }
    }

    given(name = "удаление ветки") {
        every { gitHub.write(makeMainDeleteArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerMainDelete())
            then {
                verifySequence { gitHub.write(makeMainDeleteArgs()) }
            }
        }
    }
```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference 'CreateBranch'`; запустить `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — падает компиляция: `Unresolved reference 'CreateBranch'` и `Too many arguments for 'constructor(issues: Issues, board: Board)'`
- [x] 3. Минимальный код:

`GitHubAction.kt` — после `MoveCard`, внутри sealed-интерфейса:
```kotlin
    /**
     * Создать ветку [name] от ветки [from] на GitHub. При замене основной ветки — удаляющее: `statusOf` смотрит на
     * действие отдельно, и без `--confirm` неудаляющее создание прошло бы, `dev` стала бы основной, шаг сошёлся бы, а
     * старая ветка не удалилась бы никогда.
     */
    data class CreateBranch(
        val name: String,
        val from: String,
        override val isDestructive: Boolean,
    ) : GitHubAction {

        override fun describe(): String {
            return "создаст ветку $name от $from"
        }

        override fun report(): String {
            return "ветка $name создана от $from"
        }
    }

    /**
     * Сделать [name] веткой по умолчанию. При замене основной ветки — удаляющее, по той же причине, что
     * [CreateBranch].
     */
    data class SetDefaultBranch(
        val name: String,
        override val isDestructive: Boolean,
    ) : GitHubAction {

        override fun describe(): String {
            return "основная ветка станет $name"
        }

        override fun report(): String {
            return "основная ветка — $name, локально: git switch $name"
        }
    }

    /** Удалить ветку [name] на GitHub — всегда удаляющее. */
    data class DeleteBranch(
        val name: String,
    ) : GitHubAction {

        override val isDestructive: Boolean = true

        override fun describe(): String {
            return "удалит ветку $name"
        }

        override fun report(): String {
            return "ветка $name удалена — локально: git fetch --prune"
        }
    }
```
KDoc интерфейса: «Действия области GitHub и доски проекта: задачи, PR, карточки, ветки.»

`GitHubActionHandler.kt` целиком:
```kotlin
package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.RefResponse
import jakarta.inject.Inject

private const val API = "api"
private const val METHOD = "--method"
private const val FIELD = "-f"
private const val REPOSITORY = "repos/{owner}/{repo}"
private const val REFS = "$REPOSITORY/git/refs"

/** Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке. */
class GitHubActionHandler
@Inject constructor(
    private val issues: Issues,
    private val board: Board,
    private val gitHub: GitHub,
) {

    fun perform(action: GitHubAction) {
        when (action) {
            is GitHubAction.MoveCard -> moveCard(action)
            is GitHubAction.CreateBranch -> createBranch(action)
            is GitHubAction.SetDefaultBranch -> setDefaultBranch(action)
            is GitHubAction.DeleteBranch -> deleteBranch(action)
        }
    }

    private fun moveCard(action: GitHubAction.MoveCard) {
        val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
        board.move(item, status = action.status.title)
    }

    // sha ветки-источника читает обработчик: решению шага нужно имя ветки, а не её коммит.
    private fun createBranch(action: GitHubAction.CreateBranch) {
        val ref = GitHubJson.decode(
            RefResponse.serializer(),
            gitHub.read(listOf(API, "$REPOSITORY/git/ref/heads/${action.from}")),
        )
        gitHub.write(
            listOf(
                API,
                METHOD,
                "POST",
                REFS,
                FIELD,
                "ref=refs/heads/${action.name}",
                FIELD,
                "sha=${ref.target.sha}",
            ),
        )
    }

    private fun setDefaultBranch(action: GitHubAction.SetDefaultBranch) {
        gitHub.write(
            listOf(
                API,
                METHOD,
                "PATCH",
                REPOSITORY,
                FIELD,
                "default_branch=${action.name}",
            ),
        )
    }

    private fun deleteBranch(action: GitHubAction.DeleteBranch) {
        gitHub.write(
            listOf(
                API,
                METHOD,
                "DELETE",
                "$REFS/heads/${action.name}",
            ),
        )
    }
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*' :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Действия веток GitHub и их выполнение»

### Приёмка
- [x] Что даёт этот PR — проверено: создание, ветка по умолчанию и удаление ветки дают точные вызовы `gh api`
- [x] Крайние случаи обработаны: `DeleteBranch` всегда удаляющее; `CreateBranch`/`SetDefaultBranch` — по параметру
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: адаптер `GitHub` отличает ожидаемый 404 от сбоя
**Объём:** `GitHub.kt`, `GitHubSpec.kt`, `GitHubSpecData.kt`; ≈ 3 файла

### Задача 9: `GitHub.findOrNull`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:36` — метод после `read`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt`

- [x] 1. Падающий тест: ответ есть — строка; 404 — `null`; иная ошибка — сбой

В `GitHubSpecData.kt` — функция в конец файла:
```kotlin
fun makeHttpNotFound(): ShellResult {
    return ShellResult(code = 1, out = "", err = "gh: Not Found (HTTP 404)\n")
}
```

В `GitHubSpec.kt` — импорты `io.github.nakulov.kotestkit.TestOptions`, `io.github.nakulov.kotestkit.case`, `io.github.nakulov.kotestkit.withGivens` и случаи в конец спеки:
```kotlin
    withGivens(
        nameFn = { case -> "найти: ${case.arg1}" },
        case(arg1 = "есть", arg2 = makeTitleResult(), arg3 = TITLE),
        case(arg1 = "404", arg2 = makeHttpNotFound(), arg3 = null),
    ) { name, result, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { shell.run(command = makeViewCommand()) } returns result
            gitHub.findOrNull(makeViewArgs())
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_FOUND_MESSAGE) {
        every { shell.run(command = makeViewCommand()) } returns makeNotFound()
        gitHub.findOrNull(makeViewArgs())
    }
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает: `Unresolved reference 'findOrNull'`
- [x] 3. Минимальный код: `GitHub.kt` — константа к остальным и метод после `read`
```kotlin
private const val NOT_FOUND = "HTTP 404"
```
```kotlin
    /**
     * Чтение, где «нет» — ответ, а не сбой: 404 → `null`, прочие ошибки — как у [read]. Текст ошибки `gh` на 404
     * разбирается только здесь.
     */
    fun findOrNull(args: List<String>): String? {
        return try {
            read(args)
        } catch (error: TaskError.Failure) {
            if (NOT_FOUND !in error.message.orEmpty()) throw error
            null
        }
    }
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Ожидаемый 404 от gh — null, а не сбой»

### Приёмка
- [x] Что даёт этот PR — проверено: 404 → `null`
- [x] Крайние случаи обработаны: ошибка без `HTTP 404` (GraphQL «Could not resolve») — сбой с текстом `gh`
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: решение начальной ветки в ядре
**Объём:** `InitialBranchFacts.kt`, `InitialBranchFactsSpec.kt`, `InitialBranchFactsSpecData.kt`; ≈ 3 файла

### Задача 10: `InitialBranchFacts` и `decideInitialBranch`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranchFacts.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/InitialBranchFactsSpec.kt`, `InitialBranchFactsSpecData.kt`

- [x] 1. Падающий тест: шесть строк таблицы «Технических деталей», списки действий целиком (типы, порядок, `isDestructive`), сообщения точным текстом

`InitialBranchFactsSpecData.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction

const val INITIAL_AREA = "ветки"
const val INITIAL_MESSAGE = "Начальная настройка по стандарту"
const val INITIAL_LOCAL_COMMITS = "на сервере коммитов нет, а локально есть — отправьте их сами (ветка dev), " +
    "затем запустите setup"
const val INITIAL_HISTORY = "основная ветка main, по стандарту dev — в ней история, переход делает человек"
const val INITIAL_DEV_EXISTS = "основная ветка main, ветка dev уже есть — какую оставить, решает человек"

fun makeLocalCommitsBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = true)
}

fun makeEmptyRepositoryBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = false)
}

fun makeDevDefaultBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "dev",
        hasHistory = true,
        hasDev = true,
    )
}

fun makeMainHistoryBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = true,
        hasDev = false,
    )
}

fun makeMainWithDevBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = true,
    )
}

fun makeBareMainBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = false,
    )
}

fun makeLocalCommitsResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_LOCAL_COMMITS)
}

fun makeFirstCommitResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = listOf(
            GitAction.CommitFirst(
                branch = "dev",
                message = INITIAL_MESSAGE,
                paths = listOf(
                    ".github",
                    ".gitignore",
                    ".editorconfig",
                    ".claude/settings.json",
                ),
            ),
            GitAction.PushBranch(branch = "dev"),
            GitHubAction.SetDefaultBranch(name = "dev", isDestructive = false),
        ),
        messages = emptyList(),
    )
}

fun makeDevDefaultResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeMainHistoryResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_HISTORY)
}

fun makeMainWithDevResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_DEV_EXISTS)
}

fun makeReplaceMainResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = listOf(
            GitHubAction.CreateBranch(
                name = "dev",
                from = "main",
                isDestructive = true,
            ),
            GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true),
            GitHubAction.DeleteBranch(name = "main"),
        ),
        messages = emptyList(),
    )
}

private fun makeBranchDeviationResult(text: String): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}
```

`InitialBranchFactsSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class InitialBranchFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "ветки: ${case.arg1}" },
        case(
            arg1 = "пусто, локально есть коммиты",
            arg2 = makeLocalCommitsBranchFacts(),
            arg3 = makeLocalCommitsResult(),
        ),
        case(arg1 = "пустой репозиторий", arg2 = makeEmptyRepositoryBranchFacts(), arg3 = makeFirstCommitResult()),
        case(arg1 = "основная dev", arg2 = makeDevDefaultBranchFacts(), arg3 = makeDevDefaultResult()),
        case(arg1 = "main с историей", arg2 = makeMainHistoryBranchFacts(), arg3 = makeMainHistoryResult()),
        case(arg1 = "main, dev уже есть", arg2 = makeMainWithDevBranchFacts(), arg3 = makeMainWithDevResult()),
        case(arg1 = "main с одним коммитом", arg2 = makeBareMainBranchFacts(), arg3 = makeReplaceMainResult()),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideInitialBranch()
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*InitialBranchFactsSpec*'` — падает: `Unresolved reference 'InitialBranchFacts'`
- [x] 3. Минимальный код: `InitialBranchFacts.kt`
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction

private const val AREA = "ветки"
private const val FIRST_COMMIT = "Начальная настройка по стандарту"
private const val LOCAL_COMMITS = "на сервере коммитов нет, а локально есть — отправьте их сами " +
    "(ветка ${InitialBranchFacts.DEV}), затем запустите setup"

// Файлы стандарта к первому коммиту: их записывают шаги setup до начальной ветки.
private val FIRST_COMMIT_PATHS = listOf(
    ".github",
    ".gitignore",
    ".editorconfig",
    FileAction.SETTINGS,
)

/** Факты начальной ветки: [Empty] — на GitHub веток нет, [Present] — есть ветка по умолчанию. */
sealed interface InitialBranchFacts {

    companion object {

        const val DEV = "dev"
    }

    /** Веток на GitHub нет; [hasLocalCommits] — локально коммиты уже есть. */
    data class Empty(
        val hasLocalCommits: Boolean,
    ) : InitialBranchFacts

    /** [defaultBranch] — ветка по умолчанию, [hasHistory] — в ней больше одного коммита, [hasDev] — `dev` есть. */
    data class Present(
        val defaultBranch: String,
        val hasHistory: Boolean,
        val hasDev: Boolean,
    ) : InitialBranchFacts
}

/**
 * Основная ветка — [InitialBranchFacts.DEV]. Пустой репозиторий — первый коммит в `dev` с файлами стандарта: PR делать
 * не во что, а основную ветку на несуществующую ветку GitHub не ставит. Основная ветка с одним коммитом и без `dev`
 * заменяется на `dev` — все три действия удаляющие. Ветку с историей и уже существующую `dev` решает человек.
 */
fun InitialBranchFacts.decideInitialBranch(): StepResult {
    return when (this) {
        is InitialBranchFacts.Empty -> decideEmpty()
        is InitialBranchFacts.Present -> decidePresent()
    }
}

// Порядок — контракт: исполнитель выполняет список по порядку; основная ветка ставится на уже отправленную dev.
private fun InitialBranchFacts.Empty.decideEmpty(): StepResult {
    if (hasLocalCommits) return createDeviation(text = LOCAL_COMMITS)
    return createResult(
        actions = listOf(
            GitAction.CommitFirst(
                branch = InitialBranchFacts.DEV,
                message = FIRST_COMMIT,
                paths = FIRST_COMMIT_PATHS,
            ),
            GitAction.PushBranch(branch = InitialBranchFacts.DEV),
            GitHubAction.SetDefaultBranch(name = InitialBranchFacts.DEV, isDestructive = false),
        ),
    )
}

// Порядок — контракт: ветку по умолчанию GitHub не удаляет — сначала основной становится dev, потом удаляется старая.
private fun InitialBranchFacts.Present.decidePresent(): StepResult {
    return when {
        defaultBranch == InitialBranchFacts.DEV -> createResult(actions = emptyList())

        hasHistory -> createDeviation(
            text = "основная ветка $defaultBranch, по стандарту ${InitialBranchFacts.DEV} — в ней история, " +
                "переход делает человек",
        )

        hasDev -> createDeviation(
            text = "основная ветка $defaultBranch, ветка ${InitialBranchFacts.DEV} уже есть — какую оставить, " +
                "решает человек",
        )

        else -> createResult(
            actions = listOf(
                GitHubAction.CreateBranch(
                    name = InitialBranchFacts.DEV,
                    from = defaultBranch,
                    isDestructive = true,
                ),
                GitHubAction.SetDefaultBranch(name = InitialBranchFacts.DEV, isDestructive = true),
                GitHubAction.DeleteBranch(name = defaultBranch),
            ),
        )
    }
}

private fun InitialBranchFacts.createResult(actions: List<Action>): StepResult {
    return StepResult(
        area = AREA,
        actions = actions,
        messages = emptyList(),
    )
}

private fun InitialBranchFacts.createDeviation(text: String): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*InitialBranchFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (покрытие 100)
- [x] 6. Коммит — тест и код вместе: «Решение начальной ветки в ядре»

### Приёмка
- [x] Что даёт этот PR — проверено: шесть случаев таблицы — списки действий и сообщения точно
- [x] Крайние случаи обработаны: `Empty` с локальными коммитами — отклонение во всех режимах; `dev` уже есть — свой текст
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: шаг начальной ветки работает по схеме ядра
**Объём:** `InitialBranchFactSource.kt`, `FactSource.kt`, `RepositoryBranchFacts.kt`, `RepositoryBranchFactsSpec.kt`, `RepositoryBranchFactsSpecData.kt`, `AdapterFactSource.kt`, `AdapterFactSourceSpec.kt`, `SetupModule.kt`, `scripts/detekt-baseline-main.xml`; ≈ 9 файлов (+ 3 удалённых, не считаются)

### Задача 11: Порт и сборщик `RepositoryBranchFacts`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/InitialBranchFactSource.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFacts.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFactsSpec.kt`, `RepositoryBranchFactsSpecData.kt`

- [x] 1. Падающий тест: пустой с локальными коммитами и без; `main` — история, `dev` есть, `dev` 404; сбой `gh` дальше; ответ не по DTO → `TaskError.Failure`. Моки без заглушек на лишние вызовы: в `Empty` чтение коммитов и `dev` упало бы — это и проверка «в `Empty` коммиты не читаются». Случая «основная `dev`» у сборщика нет: ветки по `dev` в его коде нет, это решение ядра.

`RepositoryBranchFactsSpecData.kt`:
```kotlin
package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.cli.TaskError

const val BRANCH_FACTS_NO_BRANCHES = "[]"
const val BRANCH_FACTS_ONE_BRANCH = "[{\"name\":\"main\",\"commit\":{\"sha\":\"aa21\"},\"protected\":false}]"
const val BRANCH_FACTS_MAIN_REPOSITORY = "{\"id\":1296269,\"name\":\"repo\",\"default_branch\":\"main\"}"
const val BRANCH_FACTS_BROKEN_REPOSITORY = "{\"id\":1296269,\"name\":\"repo\"}"
const val BRANCH_FACTS_ONE_COMMIT = "[{\"sha\":\"aa21\"}]"
const val BRANCH_FACTS_TWO_COMMITS = "[{\"sha\":\"bb32\"},{\"sha\":\"aa21\"}]"
const val BRANCH_FACTS_DEV = "{\"name\":\"dev\",\"commit\":{\"sha\":\"aa21\"},\"protected\":false}"
const val BRANCH_FACTS_FAILURE_MESSAGE = "gh: HTTP 401: Bad credentials (https://api.github.com/repos/owner/repo)"

fun makeBranchesArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/branches?per_page=1")
}

fun makeRepositoryArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}")
}

fun makeMainCommitsArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/commits?sha=main&per_page=2")
}

fun makeDevBranchArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/branches/dev")
}

fun makeBranchFactsFailure(): TaskError.Failure {
    return TaskError.Failure(message = BRANCH_FACTS_FAILURE_MESSAGE)
}

fun makeEmptyWithoutLocalCommits(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = false)
}

fun makeEmptyWithLocalCommits(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = true)
}

fun makeMainHistoryFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = true,
        hasDev = false,
    )
}

fun makeMainWithDevFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = true,
    )
}

fun makeBareMainFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = false,
    )
}
```

`RepositoryBranchFactsSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class RepositoryBranchFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val repository = mockk<GitRepository>()
    val facts = RepositoryBranchFacts(gitHub, repository)

    withGivens(
        nameFn = { case -> "пустой репозиторий, локальные коммиты: ${case.arg1}" },
        case(arg1 = false, arg2 = makeEmptyWithoutLocalCommits()),
        case(arg1 = true, arg2 = makeEmptyWithLocalCommits()),
    ) { hasCommits, expected ->
        shouldReturnTest(expected) {
            every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_NO_BRANCHES
            every { repository.hasCommits() } returns hasCommits
            facts.getInitialBranch()
        }
    }

    withGivens(
        nameFn = { case -> "основная main: ${case.arg1}" },
        case(
            arg1 = "история, dev нет",
            arg2 = BRANCH_FACTS_TWO_COMMITS,
            arg3 = null,
            arg4 = makeMainHistoryFacts(),
        ),
        case(
            arg1 = "один коммит, dev есть",
            arg2 = BRANCH_FACTS_ONE_COMMIT,
            arg3 = BRANCH_FACTS_DEV,
            arg4 = makeMainWithDevFacts(),
        ),
        case(
            arg1 = "один коммит, dev 404",
            arg2 = BRANCH_FACTS_ONE_COMMIT,
            arg3 = null,
            arg4 = makeBareMainFacts(),
        ),
    ) { name, commits, dev, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_ONE_BRANCH
            every { gitHub.read(makeRepositoryArgs()) } returns BRANCH_FACTS_MAIN_REPOSITORY
            every { gitHub.read(makeMainCommitsArgs()) } returns commits
            every { gitHub.findOrNull(makeDevBranchArgs()) } returns dev
            facts.getInitialBranch()
        }
    }

    given(name = "сбой gh") {
        every { gitHub.read(makeBranchesArgs()) } throws makeBranchFactsFailure()
        shouldThrowWithMessageTest<TaskError.Failure>(message = BRANCH_FACTS_FAILURE_MESSAGE) {
            facts.getInitialBranch()
        }
    }

    given(name = "ответ репозитория не по DTO") {
        every { gitHub.read(makeBranchesArgs()) } returns BRANCH_FACTS_ONE_BRANCH
        every { gitHub.read(makeRepositoryArgs()) } returns BRANCH_FACTS_BROKEN_REPOSITORY
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getInitialBranch()
        }
    }
})
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositoryBranchFactsSpec*'` — падает: `Unresolved reference 'RepositoryBranchFacts'`
- [x] 3. Минимальный код:

`InitialBranchFactSource.kt`:
```kotlin
package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.InitialBranchFacts

/** Факты начальной ветки для шага `setup` — только чтение; реализация — `:adapters`. */
interface InitialBranchFactSource {

    /** Ветки репозитория на GitHub; пустой репозиторий — ещё и коммиты локального git. */
    fun getInitialBranch(): InitialBranchFacts
}
```

`RepositoryBranchFacts.kt`:
```kotlin
package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.InitialBranchFactSource
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.RepositoryResponse
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

private const val API = "api"
private const val REPOSITORY = "repos/{owner}/{repo}"

/**
 * Факты начальной ветки: ветки и коммиты GitHub — `gh api` с разбором по DTO, пустой репозиторий — ещё и коммиты
 * локального git. Ошибки `gh` идут дальше без обёртки, как в [GitHubFacts]. Отдельно от [GitHubFacts]: порт GitHub
 * не зависит от локального git.
 */
class RepositoryBranchFacts
@Inject constructor(
    private val gitHub: GitHub,
    private val repository: GitRepository,
) : InitialBranchFactSource {

    override fun getInitialBranch(): InitialBranchFacts {
        if (countItems(path = "$REPOSITORY/branches?per_page=1") == 0) {
            return InitialBranchFacts.Empty(hasLocalCommits = repository.hasCommits())
        }
        val defaultBranch = readDefaultBranch()
        return InitialBranchFacts.Present(
            defaultBranch = defaultBranch,
            // Двух коммитов хватает: история — больше одного.
            hasHistory = countItems(path = "$REPOSITORY/commits?sha=$defaultBranch&per_page=2") > 1,
            hasDev = gitHub.findOrNull(listOf(API, "$REPOSITORY/branches/${InitialBranchFacts.DEV}")) != null,
        )
    }

    private fun readDefaultBranch(): String {
        return GitHubJson.decode(RepositoryResponse.serializer(), gitHub.read(listOf(API, REPOSITORY)))
            .defaultBranch
    }

    // Из списка нужно только число элементов — DTO элемента не заводится.
    private fun countItems(path: String): Int {
        return GitHubJson.decode(ListSerializer(JsonObject.serializer()), gitHub.read(listOf(API, path)))
            .size
    }
}
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositoryBranchFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Сборщик фактов начальной ветки»

### Задача 12: Порт в `FactSource` и `AdapterFactSource`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:8`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:11`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающий тест: `AdapterFactSourceSpec.kt` — мок после `settings`, параметр конструктора и случай в конец спеки
```kotlin
    val initialBranch = mockk<RepositoryBranchFacts> {
        every { getInitialBranch() } returns makeBareMainFacts()
    }
    val source = AdapterFactSource(
        git = git,
        gitHub = gitHub,
        file = file,
        settings = settings,
        initialBranch = initialBranch,
    )
```
```kotlin
    shouldReturnTest(expected = makeBareMainFacts()) {
        source.getInitialBranch()
    }
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — падает: `No parameter with name 'initialBranch' found`
- [x] 3. Минимальный код:

`FactSource.kt`:
```kotlin
interface FactSource :
    GitFactSource,
    GitHubFactSource,
    FileFactSource,
    SettingsFactSource,
    InitialBranchFactSource
```

`AdapterFactSource.kt` — импорт `io.github.nakulov.standards.fact.InitialBranchFactSource` и класс:
```kotlin
class AdapterFactSource
@Inject constructor(
    git: GitFacts,
    gitHub: GitHubFacts,
    file: FileFacts,
    settings: SettingsFacts,
    initialBranch: RepositoryBranchFacts,
) : FactSource,
    GitFactSource by git,
    GitHubFactSource by gitHub,
    FileFactSource by file,
    SettingsFactSource by settings,
    InitialBranchFactSource by initialBranch
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Факты начальной ветки в источнике фактов»

### Задача 13: Шаг в `SetupModule`, удаление `InitialBranch`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:57` — `provideEntries` без `git`, `createInitialBranchEntry()` на месте `Legacy(InitialBranch(…))`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranch.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/InitialBranchSpec.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/InitialBranchSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:8` — запись удалённого `InitialBranch.kt`

Тест: не применим — граф Dagger без логики, спеки `SetupModule` нет; поведение шага проверено спеками задач 10–12, сборка графа — компиляцией `:app`.

- [x] 1. `SetupModule.kt`: убрать импорты `io.github.nakulov.standards.action.FileAction`, `io.github.nakulov.standards.setup.InitialBranch`, `io.github.nakulov.standards.task.git.Git`; добавить `io.github.nakulov.standards.setup.decideInitialBranch`. `provideEntries`:
```kotlin
    @Provides
    fun provideEntries(gitHub: GitHub, launch: Launch): List<@JvmSuppressWildcards SetupEntry> {
        val scratch = launch.getScratchDirectory()
            .toFile()
        val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
        val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
        return listOf(
            createStandardFilesEntry(),
            createPythonConfigEntry(),
            createGitignoreEntry(),
            createPluginSettingsEntry(),
            createInitialBranchEntry(),
            SetupEntry.Legacy(RepositorySettings(gitHub)),
            SetupEntry.Legacy(Rulesets(gitHub, scratch)),
            SetupEntry.Legacy(Labels(gitHub, standard = labels)),
            SetupEntry.Legacy(
                BoardSetup(
                    gitHub,
                    template = board,
                    scratch,
                ),
            ),
            createTaskLinkEntry(),
        )
    }
```
и после `createPluginSettingsEntry()`:
```kotlin
    private fun createInitialBranchEntry(): SetupEntry {
        return SetupEntry.Core(
            step = SetupStep { facts ->
                facts.getInitialBranch()
                    .decideInitialBranch()
            },
        )
    }
```
- [x] 2. Удалить три файла `InitialBranch*` командой `git rm`; в `scripts/detekt-baseline-main.xml` удалить строку 8 — `<ID>BlankLineBetweenWhenConditions:InitialBranch.kt:InitialBranch$when { … }</ID>` (Edit): находка удалённого файла, бейзлайн только уменьшается
- [x] 3. Запустить `./gradlew build` — `BUILD SUCCESSFUL`; упало `Unresolved reference 'InitialBranch'` — найти оставшуюся ссылку `grep -rn InitialBranch scripts/src`
- [x] 4. Коммит: «Шаг начальной ветки на схеме ядра, старый шаг удалён»

### Приёмка
- [x] Что даёт этот PR — проверено: `SetupModule` собирает шаг из фактов и решения ядра, порядок шагов прежний (после «подключение»)
- [x] Крайние случаи обработаны: 404 на `dev`, сбой `gh`, ответ не по DTO
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам (ручные — «После завершения») — ✋ вручную: `task setup` на двух тестовых репозиториях проверяет человек

## Открыто
- Нет.

## После завершения
- Ручная проверка 1: новый пустой репозиторий на GitHub, клон, `task setup` → `[исправлено] ветки: первый коммит в dev: …`, `dev отправлена в origin`, `основная ветка — dev, …`; второй проход — `[ok] ветки`, код 0; на GitHub одна ветка `dev`, она основная. Проверяет и допущение «GitHub отдаёт ветку сразу после пуша»: не отдал — второй проход даст «локально есть коммиты» → отдельная задача.
- Ручная проверка 2: репозиторий с `main` и одним README — `task setup` без `--confirm` → три строки «нужен --confirm», код 1, на GitHub без изменений; `task setup --confirm` → `dev` основная, `main` удалена, код 0.

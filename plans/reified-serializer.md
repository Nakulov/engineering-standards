# Сериализатор через serializer<T>()

**Цель:** анализ detekt в `:adapters` идёт без ошибок компиляции: сгенерированный `X.serializer()` заменён на библиотечный `serializer<T>()`, правило закреплено в банке (KT-CLASS-12) и своим правилом detekt `ReifiedSerializer`.
**Архитектура:** detekt анализирует код без плагина компилятора kotlinx.serialization, поэтому сгенерированный `X.serializer()` не разрешается. `serializer<T>()` — функция библиотеки, анализ её видит, а плагин компилятора при сборке подставляет тот же сгенерированный сериализатор. Сначала переводится код `:adapters` (PR 1–2), потом включается правило: `scripts` собирается с плагином из `includeBuild("gradle-plugin")` (`settings.gradle.kts:3`), и правило, включённое до перевода, уронило бы сборку `:adapters`.
**Стек:** Kotlin, kotlinx.serialization, detekt 2.0 (PSI-правило без анализа типов), Kotest + KotestKit.

---

## Ограничения
- Не трогать: `:core`, `:app` — вызовов `X.serializer()` там нет.
- Не трогать: `gradle-plugin/conventions` кроме `src/main/resources/standards/detekt.yml` — перестройка detekt как плагина компилятора отклонена на груминге.
- Не трогать: сигнатуру `GitHubJson.decode(deserializer, text)` (`scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHubJson.kt:17`) — вне объёма.
- Не трогать: ожидания `GitHubJsonSpec` — меняется только способ получить сериализатор.
- Без `@Suppress` (KT-DOC-7); бейзлайн detekt не пополняется; порог покрытия `:adapters` 98 не снижается (KT-TEST-7).
- Падение сборки на ошибках анализа detekt — вне объёма: в CLI detekt 2.0.0-alpha.6 нет опции.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: перевод 11 файлов `:adapters` main и `GitHubJsonSpec.kt` на `serializer<T>()`; правило банка KT-CLASS-12; своё правило detekt `ReifiedSerializer`, включённое в `standards/detekt.yml`.
- Какую проблему решает, что даёт: `./gradlew :adapters:detektMain` сейчас пишет «There were 135 compiler errors found during analysis» — на этих строках молча не работают правила с анализом типов (`NamedArguments`, `NamedLiteralArgument`). После — анализ полный, а новый `X.serializer()` ловит сборка, в том числе в проектах на `standards.kotlin` (#378).
- Как встраивается: правило — в наборе `standards` (`StandardsProvider`), конфиг — блок в `standards/detekt.yml` рядом с `RequiredSerialName` (KT-CLASS-11).
- Критерии цели:
  - `./gradlew :adapters:detektMain :adapters:detektTest --rerun` — без «compiler errors found during analysis» (было 135 → 0);
  - `ReifiedSerializer` находит `X.serializer()` и не находит `serializer<T>()`, `module.serializer(type)`, `ListSerializer(…)`;
  - спеки `:adapters` зелёные без правки ожиданий, `./gradlew :adapters:check` проходит с порогом 98;
  - в байткоде `BoardKt` — сгенерированный `IssueItemsDto$Companion.serializer`, а не рефлексия `SerializersKt.serializer(KType)`.

## Контекст
- Задействованные файлы:
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:30-32,128` — `ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))`, корень цепочки ошибок
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/Issues.kt:10,24,68,77,86,99`, `PullRequests.kt:44`
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BoardActionHandler.kt:85`, `GitHubActionHandler.kt:98,130`, `RepositorySetupActionHandler.kt:93`
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:68`, `BoardSetupFacts.kt:50-54`, `RepositoryBranchFacts.kt:40,46`, `RepositorySetupFacts.kt:39,42,55,108,162,192`
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFile.kt:77` — `JsonElement.serializer()`
  - `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubJsonSpec.kt:14,18`
  - `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:15-23` — список правил набора
  - `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:10-19` — ожидаемые имена правил
  - `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:87-90` — блоки своих правил
  - `docs/code-style/kotlin/classes.md:258-287` — KT-CLASS-11, после него — KT-CLASS-12
- Паттерны:
  - PSI-правило без анализа типов — `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/NoImplicitIt.kt` (константы `RULE_ID`, `MESSAGE`, `Entity.from`, `Finding`, `report`);
  - спека правила — `NoImplicitItSpec.kt` + `NoImplicitItSpecData.kt`: `withGivens` по коду, `findLintLinesInFile(code, filename = "Sample.kt")` (`FindLintLinesInFile.kt:9`) — строки «строка:столбец сообщение»; код образца только разбирается в PSI, не компилируется.
- Зависимости: `kotlinx.serialization.serializer` — функция библиотеки `kotlinx-serialization-core`, уже в `:adapters` через `libs.kotlinx.serialization.json`; новых зависимостей нет.

## Структура файлов
Отвечает за перевод кода `:adapters` на `serializer<T>()`:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:17,30-32,128` — сериализаторы страниц и ответа; спайк
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/Issues.kt:5,10,24,68,77,86,99` — сериализаторы задач
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/PullRequests.kt:3,44` — сериализатор тела PR
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubJsonSpec.kt:7,14,18` — вызовы спеки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BoardActionHandler.kt:11,85` — запрос опций статуса
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:14,98,130` — ветка и веха
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:16,93` — запрос набора правил
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:17,68` — права репозитория
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt:29,50-54` — страницы досок
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFacts.kt:12-13,40,46` — репозиторий и ветки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:27-28,39,42,55,108,162,192` — настройки, наборы правил, метки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFile.kt:13,77` — запись настроек

Отвечает за правило `ReifiedSerializer`:
- Создать: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/ReifiedSerializer.kt` — находка `X.serializer()`; вход: `ReifiedSerializer(config: Config)`, `visitDotQualifiedExpression(expression: KtDotQualifiedExpression)`
- Создать: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/ReifiedSerializerSpec.kt`, `ReifiedSerializerSpecData.kt` — случаи находок и не-находок
- Изменить: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:19` — регистрация правила
- Изменить: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:15` — имя правила в наборе
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:89` — блок `ReifiedSerializer: # KT-CLASS-12`

Отвечает за правило банка:
- Изменить: `docs/code-style/kotlin/classes.md:287` — KT-CLASS-12 после KT-CLASS-11

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.
- Итог спайка (задача 1): байткод `BoardKt` — `IssueItemsDto$Companion.serializer`, `GraphqlResponse$Companion.serializer`, `ItemNodeDto$Companion.serializer`, без `SerializersKt.serializer`; ошибок анализа с `board/Board.kt` нет; всего ошибок 135 → 113.

## Обзор решения
- Подход и архитектура: из груминга — А: библиотечный `serializer<T>()` вместо сгенерированного `X.serializer()` + правило банка + своё правило detekt (PSI). Чинит причину в исходниках, не зависит от версии detekt, работает в любом проекте.
- Решения:
  - Порядок «код → правило» — **изменено при плане** (на груминге — «банк + правило → код»): правило из `includeBuild` действует на `scripts` сразу, включённое до перевода кода оно уронило бы `:adapters:check`.
  - Обёртки сворачиваются в тип: `ListSerializer(ListSerializer(X.serializer()))` → `serializer<List<List<X>>>()`, `GraphqlResponse.serializer(X.serializer())` → `serializer<GraphqlResponse<X>>()` — одна форма записи, импорт `ListSerializer` уходит.
  - Сообщение правила — с ID впереди, как у остальных своих правил (`NoImplicitIt.kt:13`): «KT-CLASS-12. `X.serializer()` → `serializer<X>()`: …» — **изменено при плане** (на груминге ID был в конце).
  - Правило — PSI, без `RequiresAnalysisApi`: признак виден по тексту вызова, анализ типов сам ломается на этих строках.
- Как вписывается в систему: седьмое своё правило набора `standards`; KT-CLASS-12 — рядом с KT-CLASS-11 (тоже о сериализации).
- Обратная совместимость: не нужна — формат JSON не меняется (тот же сгенерированный сериализатор), проекты на стандарте (#378) получат новые находки при обновлении и чинят по сообщению.
- Запасной: Б — detekt как плагин компилятора — переходим, если спайк (задача 1) не подтвердил: ошибки анализа на строках `serializer<T>()` или в байткоде `BoardKt` рефлексия `SerializersKt.serializer(KType)`.
- Отклонено: Б — detekt как плагин компилятора — перестройка `StandardsKotlinPlugin` (задачи detektMain/detektTest, бейзлайн, ktlint-обёртка) на alpha-версии с непроверенной поддержкой.

## Технические детали
- Структуры данных и изменения: типы свойств не меняются — `serializer<List<GraphqlResponse<IssueItemsDto>>>()` возвращает тот же `KSerializer<List<GraphqlResponse<IssueItemsDto>>>`, что и `ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))`.
- Параметры и форматы: импорт — `import kotlinx.serialization.serializer`, в группе `kotlinx.*` по алфавиту (после `kotlinx.serialization.json.*`, `kotlinx.serialization.builtins.*` и `kotlinx.serialization.SerializationException`).
- Поток обработки правила: `visitDotQualifiedExpression` → селектор — вызов `serializer` без аргументов типа → получатель (или последний сегмент составного получателя) начинается с заглавной → находка на всём выражении `X.serializer(…)`. Вложенный `GraphqlResponse.serializer(IssueItemsDto.serializer())` даёт две находки: сначала внутреннюю (`super` обходит детей до проверки), затем внешнюю.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: код доски, задач, PR и обработчиков действий — на `serializer<T>()`
  - [x] Задача 1: спайк — `Board.kt` на `serializer<T>()`
  - [x] Задача 2: `github/` и `GitHubJsonSpec` на `serializer<T>()`
  - [x] Задача 3: `action/` на `serializer<T>()`
  - [x] Приёмка
- PR 2: остаток `:adapters` — на `serializer<T>()`, анализ detekt без ошибок
  - [ ] Задача 4: `fact/` и `settings/` на `serializer<T>()`
  - [ ] Приёмка
- PR 3: правило KT-CLASS-12 ловит `X.serializer()`
  - [ ] Задача 5: правило `ReifiedSerializer`
  - [ ] Задача 6: KT-CLASS-12 в банке
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- В описании PR 2: «ошибок анализа detekt `:adapters`: 135 → 0».
- Результат спайка (байткод `BoardKt`) — в «Решено в работе» задачи #381.

## PR 1: код доски, задач, PR и обработчиков действий — на `serializer<T>()`
**Объём:** `board/Board.kt`, `github/Issues.kt`, `github/PullRequests.kt`, `GitHubJsonSpec.kt`, `action/BoardActionHandler.kt`, `action/GitHubActionHandler.kt`, `action/RepositorySetupActionHandler.kt` — перевод на `serializer<T>()`; ≈ 7 файлов

### Задача 1: спайк — `Board.kt` на `serializer<T>()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:17,30-32,128` — сериализаторы страниц и ответа

- [x] 1. Тест: не применим — поведение не меняется, его держит `BoardSpec`; новая проверка — спайк (шаги 2 и 4). Записать исходное число ошибок анализа:
  `./gradlew :adapters:detektMain --rerun` — в выводе `There were 135 compiler errors found during analysis`.
- [x] 2. Init-скрипт отладки detekt во временной папке сессии — `<временная папка>/detekt-debug.gradle` (Write):
  ```groovy
  allprojects {
      plugins.withId('dev.detekt') {
          detekt {
              debug = true
          }
      }
  }
  ```
  `./gradlew :adapters:detektMain --rerun --init-script <временная папка>/detekt-debug.gradle` — в выводе есть ошибки с `board/Board.kt` (строки 30–32: `unresolved reference 'serializer'`).
- [x] 3. Код: в `Board.kt` импорт `kotlinx.serialization.builtins.ListSerializer` (строка 17) заменить на `kotlinx.serialization.serializer`:
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  ```
  Строки 30–32:
  ```kotlin
  private val ITEM_PAGES = serializer<List<GraphqlResponse<IssueItemsDto>>>()
  private val PROJECT_PAGES = serializer<List<GraphqlResponse<ProjectsDto>>>()
  private val NODE_PAGES = serializer<List<List<ItemNodeDto>>>()
  ```
  Строка 128:
  ```kotlin
          val repository = GitHubJson.decode(
              serializer<RepositoryNameResponse>(),
  ```
- [x] 4. Спайк — проверить подход:
  - `./gradlew :adapters:test --tests '*BoardSpec*'` — `BUILD SUCCESSFUL`;
  - `javap -c -p -cp scripts/adapters/build/classes/kotlin/main io.github.nakulov.standards.task.board.BoardKt` — в `<clinit>` есть `IssueItemsDto$Companion.serializer`, `GraphqlResponse$Companion.serializer`, `ItemNodeDto$Companion.serializer` и нет `SerializersKt.serializer`;
  - `./gradlew :adapters:detektMain --rerun --init-script <временная папка>/detekt-debug.gradle` — ни одной ошибки анализа с `board/Board.kt`; итоговое число ошибок меньше 135.
  Спайк не подтвердил (есть `SerializersKt.serializer` или ошибки с `Board.kt`) — ⚠️, остановись: возврат к выбору подхода (запасной Б), задачи 2–6 не выполняются. Подтвердил — строку итога (байткод, число ошибок «135 → N») в «Прогресс» и в описание PR.
- [x] 5. `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — `Board.kt`

### Задача 2: `github/` и `GitHubJsonSpec` на `serializer<T>()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/Issues.kt:5,10,24,68,77,86,99` — сериализаторы задач
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/PullRequests.kt:3,44` — сериализатор тела PR
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubJsonSpec.kt:7,14,18` — вызовы спеки

- [x] 1. Тест: не применим — поведение не меняется, его держат `IssuesSpec`, `PullRequestsSpec`, `GitHubJsonSpec` без правки ожиданий.
- [x] 2. Запуск до правки не нужен — падения нет: рефакторинг без новой сигнатуры.
- [x] 3. Код:
  `Issues.kt` — импорт (строка 5):
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  ```
  строка 10:
  ```kotlin
  private val BLOCKER_PAGES = serializer<List<List<BlockerDto>>>()
  ```
  строки 24, 68, 77, 86 — первый аргумент `GitHubJson.decode(`:
  ```kotlin
              serializer<IssueStateResponse>(),
  ```
  ```kotlin
              serializer<IssueIdResponse>(),
  ```
  ```kotlin
              serializer<NodeIdDto>(),
  ```
  ```kotlin
              serializer<IssueBodyResponse>(),
  ```
  строка 99:
  ```kotlin
          val pullRequest = GitHubJson.decode(serializer<PullRequestStateResponse>(), text)
  ```
  `PullRequests.kt` — импорт после строки 3:
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  ```
  строка 44:
  ```kotlin
              serializer<PullRequestBodyResponse>(),
  ```
  `GitHubJsonSpec.kt` — импорт после строки 7:
  ```kotlin
  import io.kotest.core.spec.style.BehaviorSpec
  import kotlinx.serialization.serializer
  ```
  строки 14 и 18:
  ```kotlin
          GitHubJson.decode(serializer<RepositoryResponse>(), JSON_REPOSITORY_TEXT)
  ```
  ```kotlin
          GitHubJson.decode(serializer<RepositoryResponse>(), JSON_BROKEN_REPOSITORY_TEXT)
  ```
- [x] 4. `./gradlew :adapters:test --tests '*IssuesSpec*' --tests '*PullRequestsSpec*' --tests '*GitHubJsonSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — три файла

### Задача 3: `action/` на `serializer<T>()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BoardActionHandler.kt:11,85` — запрос опций статуса
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:14,98,130` — ветка и веха
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:16,93` — запрос набора правил

- [x] 1. Тест: не применим — поведение не меняется, его держат `BoardActionHandlerSpec`, `GitHubActionHandlerSpec`, `RepositorySetupActionHandlerSpec`.
- [x] 2. Запуск до правки не нужен — падения нет: рефакторинг без новой сигнатуры.
- [x] 3. Код — в каждом из трёх файлов после `import jakarta.inject.Inject`:
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  ```
  `BoardActionHandler.kt:85`:
  ```kotlin
              .encodeToString(serializer<StatusOptionsRequest>(), request)
  ```
  `GitHubActionHandler.kt:98`:
  ```kotlin
              serializer<RefResponse>(),
  ```
  `GitHubActionHandler.kt:130`:
  ```kotlin
          val milestone = GitHubJson.decode(serializer<MilestoneResponse>(), gitHub.write(create + fields))
  ```
  `RepositorySetupActionHandler.kt:93`:
  ```kotlin
              .encodeToString(serializer<RulesetRequest>(), toRequest(ruleset))
  ```
- [x] 4. `./gradlew :adapters:test --tests '*BoardActionHandlerSpec*' --tests '*GitHubActionHandlerSpec*' --tests '*RepositorySetupActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — три файла

### Приёмка
- [x] Что даёт этот PR — `grep -rn "\.serializer(" scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action scripts/adapters/src/test` — пусто
- [x] Крайние случаи обработаны — вложенные обёртки (`List<GraphqlResponse<…>>`, `List<List<…>>`) свёрнуты в тип
- [x] Полный набор тестов зелёный — `./gradlew :adapters:check` — `BUILD SUCCESSFUL`, порог 98 держится
- [x] Число ошибок анализа: `./gradlew :adapters:detektMain --rerun` — меньше 135 (остаток — файлы PR 2)

## PR 2: остаток `:adapters` — на `serializer<T>()`, анализ detekt без ошибок
**Объём:** `fact/GitHubFacts.kt`, `fact/BoardSetupFacts.kt`, `fact/RepositoryBranchFacts.kt`, `fact/RepositorySetupFacts.kt`, `settings/PluginSettingsFile.kt` — перевод на `serializer<T>()`; ≈ 5 файлов

### Задача 4: `fact/` и `settings/` на `serializer<T>()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:17,68` — права репозитория
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt:29,50-54` — страницы досок
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositoryBranchFacts.kt:12-13,40,46` — репозиторий и ветки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:27-28,39,42,55,108,162,192` — настройки, наборы правил, метки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFile.kt:13,77` — запись настроек

- [ ] 1. Тест: не применим — поведение не меняется, его держат `GitHubFactsSpec`, `BoardSetupFactsSpec`, `RepositoryBranchFactsSpec`, `RepositorySetupFactsSpec`, `PluginSettingsFileSpec`.
- [ ] 2. Запуск до правки не нужен — падения нет: рефакторинг без новой сигнатуры.
- [ ] 3. Код:
  `GitHubFacts.kt` — импорт после строки 17:
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  ```
  строка 68:
  ```kotlin
          val repository = GitHubJson.decode(serializer<RepositoryPermissionsResponse>(), gitHub.read(ADMIN_ARGS))
  ```
  `BoardSetupFacts.kt` — импорт `kotlinx.serialization.builtins.ListSerializer` (строка 29) заменить:
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.serializer
  import java.io.IOException
  ```
  строки 50–54 (четыре строки свойства `OWNER_BOARDS_PAGES` сворачиваются в одну):
  ```kotlin
  private val REPOSITORY_BOARDS_PAGES = serializer<List<GraphqlResponse<RepositoryBoardsDto>>>()
  private val TEMPLATE_RESPONSE = serializer<GraphqlResponse<OwnerDataDto<TemplateOwnerDto>>>()
  private val OWNER_BOARDS_PAGES = serializer<List<GraphqlResponse<OwnerDataDto<BoardOwnerDto>>>>()
  ```
  `RepositoryBranchFacts.kt` — импорты (строки 12–13):
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.json.JsonObject
  import kotlinx.serialization.serializer
  ```
  строки 40 и 46:
  ```kotlin
          return GitHubJson.decode(serializer<RepositoryResponse>(), gitHub.read(listOf(API, REPOSITORY)))
  ```
  ```kotlin
          return GitHubJson.decode(serializer<List<JsonObject>>(), gitHub.read(listOf(API, path)))
  ```
  `RepositorySetupFacts.kt` — импорты (строки 27–28):
  ```kotlin
  import jakarta.inject.Inject
  import kotlinx.serialization.json.JsonArray
  import kotlinx.serialization.serializer
  import java.io.IOException
  ```
  строки 39 и 42:
  ```kotlin
  private val SUMMARY_PAGES = serializer<List<List<RulesetSummaryDto>>>()
  ```
  ```kotlin
  private val LABEL_PAGES = serializer<List<List<LabelDto>>>()
  ```
  строки 55, 108, 162, 192:
  ```kotlin
          val response = GitHubJson.decode(serializer<RepositorySettingsResponse>(), gitHub.read(listOf(API, REPOSITORY)))
  ```
  ```kotlin
          val response = GitHubJson.decode(serializer<RulesetResponse>(), gitHub.read(listOf(API, "$RULESETS/$id")))
  ```
  ```kotlin
          return GitHubJson.decode(serializer<TotalCountResponse>(), gitHub.read(listOf(API, path)))
  ```
  ```kotlin
          return GitHubJson.decode(serializer<JsonArray>(), gitHub.read(listOf(API, path)))
  ```
  Строка 55 — ровно 120 символов, в пределе `max_line_length = 120` (KT-FMT-11).
  `PluginSettingsFile.kt` — импорт после строки 13:
  ```kotlin
  import kotlinx.serialization.json.JsonPrimitive
  import kotlinx.serialization.serializer
  import java.io.IOException
  ```
  строка 77:
  ```kotlin
          val text = SETTINGS_JSON.encodeToString(serializer<JsonElement>(), settings) + NEW_LINE
  ```
- [ ] 4. `./gradlew :adapters:test --tests '*GitHubFactsSpec*' --tests '*BoardSetupFactsSpec*' --tests '*RepositoryBranchFactsSpec*' --tests '*RepositorySetupFactsSpec*' --tests '*PluginSettingsFileSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — пять файлов

### Приёмка
- [ ] Что даёт этот PR — `grep -rn "\.serializer(" scripts/adapters/src` — пусто
- [ ] Крайние случаи обработаны — `JsonElement`, `JsonObject`, `JsonArray` (ручные сериализаторы библиотеки) через `serializer<T>()`; дженерик `OwnerDataDto<…>` свёрнут в тип
- [ ] Полный набор тестов зелёный — `./gradlew :adapters:check` — `BUILD SUCCESSFUL`, порог 98 держится
- [ ] Анализ без ошибок: `./gradlew :adapters:detektMain :adapters:detektTest --rerun` — в выводе нет «compiler errors found during analysis»; в описании PR — «135 → 0»

## PR 3: правило KT-CLASS-12 ловит `X.serializer()`
**Объём:** `ReifiedSerializer.kt`, `ReifiedSerializerSpec.kt`, `ReifiedSerializerSpecData.kt`, `StandardsProvider.kt`, `StandardsProviderSpecData.kt`, `standards/detekt.yml`, `docs/code-style/kotlin/classes.md`; ≈ 7 файлов

### Задача 5: правило `ReifiedSerializer`
- Создать: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/ReifiedSerializer.kt` — находка `X.serializer()`
- Создать: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/ReifiedSerializerSpec.kt`, `ReifiedSerializerSpecData.kt` — находки и не-находки
- Изменить: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:19` — регистрация
- Изменить: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:15` — имя в наборе
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:89` — блок правила

- [ ] 1. Падающий тест — случаи из «Компонентов» груминга: находки — сгенерированный, вложенный дженерик, `JsonElement`, `String` (builtins), составной получатель; не-находки — `serializer<T>()`, `module.serializer(type)`, `ListSerializer(serializer<T>())`.
  `ReifiedSerializerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.detekt

  const val REIFIED_SERIALIZER_MESSAGE =
      "KT-CLASS-12. `X.serializer()` → `serializer<X>()`: сгенерированный метод не виден анализу detekt."

  const val GENERATED_SERIALIZER_CODE = """
  val items = decode(IssueItemsDto.serializer(), text)
  """

  const val GENERIC_SERIALIZER_CODE = """
  val pages = GraphqlResponse.serializer(IssueItemsDto.serializer())
  """

  const val JSON_ELEMENT_SERIALIZER_CODE = """
  val text = Json.encodeToString(JsonElement.serializer(), settings)
  """

  const val BUILTIN_SERIALIZER_CODE = """
  val names = ListSerializer(String.serializer())
  """

  const val QUALIFIED_SERIALIZER_CODE = """
  val element = kotlinx.serialization.json.JsonElement.serializer()
  """

  const val REIFIED_SERIALIZER_CODE = """
  val items = decode(serializer<IssueItemsDto>(), text)
  """

  const val MODULE_SERIALIZER_CODE = """
  val any = module.serializer(type)
  """

  const val LIST_SERIALIZER_CODE = """
  val names = ListSerializer(serializer<String>())
  """

  fun makeGeneratedSerializerFindings(): List<String> {
      return listOf(
          "2:20 $REIFIED_SERIALIZER_MESSAGE",
      )
  }

  fun makeGenericSerializerFindings(): List<String> {
      return listOf(
          "2:40 $REIFIED_SERIALIZER_MESSAGE",
          "2:13 $REIFIED_SERIALIZER_MESSAGE",
      )
  }

  fun makeJsonElementSerializerFindings(): List<String> {
      return listOf(
          "2:32 $REIFIED_SERIALIZER_MESSAGE",
      )
  }

  fun makeBuiltinSerializerFindings(): List<String> {
      return listOf(
          "2:28 $REIFIED_SERIALIZER_MESSAGE",
      )
  }

  fun makeQualifiedSerializerFindings(): List<String> {
      return listOf(
          "2:15 $REIFIED_SERIALIZER_MESSAGE",
      )
  }
  ```
  `ReifiedSerializerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.detekt

  import dev.detekt.api.Config
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class ReifiedSerializerSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> case.arg2 },
          case(arg1 = makeGeneratedSerializerFindings(), arg2 = GENERATED_SERIALIZER_CODE),
          case(arg1 = makeGenericSerializerFindings(), arg2 = GENERIC_SERIALIZER_CODE),
          case(arg1 = makeJsonElementSerializerFindings(), arg2 = JSON_ELEMENT_SERIALIZER_CODE),
          case(arg1 = makeBuiltinSerializerFindings(), arg2 = BUILTIN_SERIALIZER_CODE),
          case(arg1 = makeQualifiedSerializerFindings(), arg2 = QUALIFIED_SERIALIZER_CODE),
          case(arg1 = emptyList(), arg2 = REIFIED_SERIALIZER_CODE),
          case(arg1 = emptyList(), arg2 = MODULE_SERIALIZER_CODE),
          case(arg1 = emptyList(), arg2 = LIST_SERIALIZER_CODE),
      ) { expected, code ->
          shouldReturnTest(expected) { ReifiedSerializer(Config.empty).findLintLinesInFile(code, filename = "Sample.kt") }
      }
  })
  ```
  `StandardsProviderSpecData.kt` — в `makeStandardsRuleNames()` после `OneClassPerFile`:
  ```kotlin
          RuleName(value = "OneClassPerFile"),
          RuleName(value = "ReifiedSerializer"),
          RuleName(value = "RequiredSerialName"),
  ```
- [ ] 2. `./gradlew -p gradle-plugin :detekt-rules:test --tests '*ReifiedSerializerSpec*' --tests '*StandardsProviderSpec*'` — падает: `Unresolved reference 'ReifiedSerializer'`
- [ ] 3. Минимальный код:
  `ReifiedSerializer.kt`:
  ```kotlin
  package io.github.nakulov.standards.detekt

  import dev.detekt.api.Config
  import dev.detekt.api.Entity
  import dev.detekt.api.Finding
  import dev.detekt.api.Rule
  import org.jetbrains.kotlin.psi.KtCallExpression
  import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
  import org.jetbrains.kotlin.psi.KtExpression

  private const val RULE_ID = "KT-CLASS-12"
  private const val SERIALIZER = "serializer"
  private const val MESSAGE =
      "$RULE_ID. `X.serializer()` → `serializer<X>()`: сгенерированный метод не виден анализу detekt."

  internal class ReifiedSerializer(
      config: Config,
  ) : Rule(
      config,
      description = "$RULE_ID. Сериализатор — `serializer<T>()`, не сгенерированный `X.serializer()`.",
  ) {

      override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
          super.visitDotQualifiedExpression(expression)
          val call = expression.selectorExpression as? KtCallExpression ?: return
          if (!isGeneratedSerializer(call, expression.receiverExpression)) return
          val entity = Entity.from(expression)
          val finding = Finding(entity, MESSAGE)
          report(finding)
      }

      private fun isGeneratedSerializer(call: KtCallExpression, receiver: KtExpression): Boolean {
          val name = call.calleeExpression
              ?.text
          return name == SERIALIZER && call.typeArguments.isEmpty() && isClassName(receiver)
      }

      // Составной получатель (`kotlinx.serialization.json.JsonElement`) — класс по последнему сегменту.
      private fun isClassName(receiver: KtExpression): Boolean {
          val name = (receiver as? KtDotQualifiedExpression)?.selectorExpression ?: receiver
          return name.text
              .first()
              .isUpperCase()
      }
  }
  ```
  `StandardsProvider.kt` — после строки 19:
  ```kotlin
                  { config -> OneClassPerFile(config) },
                  { config -> ReifiedSerializer(config) },
                  { config -> RequiredSerialName(config) },
  ```
  `standards/detekt.yml` — между `OneClassPerFile` и `RequiredSerialName`:
  ```yaml
    OneClassPerFile: # KT-NAME-3
      active: true
    ReifiedSerializer: # KT-CLASS-12
      active: true
    RequiredSerialName: # KT-CLASS-11
      active: true
  ```
- [ ] 4. `./gradlew -p gradle-plugin :detekt-rules:test --tests '*ReifiedSerializerSpec*' --tests '*StandardsProviderSpec*'` — `BUILD SUCCESSFUL`. Столбцы или порядок находок вложенного случая разошлись с ожидаемыми — сверить с кодом образца (столбец — начало получателя, порядок — внутренняя, затем внешняя), правило не подгонять.
- [ ] 5. Проверки языка: `./gradlew -p gradle-plugin :detekt-rules:check` — `BUILD SUCCESSFUL`; правило действует на `scripts`: `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (находок нет — код переведён в PR 1–2)
- [ ] 6. Коммит — тест и код вместе

### Задача 6: KT-CLASS-12 в банке
- Изменить: `docs/code-style/kotlin/classes.md:287` — правило после KT-CLASS-11

- [ ] 1. Тест: не применим — текст банка без логики; спеки содержимого репозитория (`:repo-checks`) прогоняются на шаге 4.
- [ ] 2. Запуск до правки не нужен.
- [ ] 3. Текст — в конец `classes.md`, после блока KT-CLASS-11:
  ````markdown

  ### KT-CLASS-12. Сериализатор — `serializer<T>()`, не сгенерированный `X.serializer()`
  Почему: `X.serializer()` создаёт плагин компилятора kotlinx.serialization, а анализ detekt идёт без него: вызов не разрешается, и на этой строке и дальше по цепочке молча не работают правила, которым нужны типы (`NamedArguments`, `NamedLiteralArgument`). `serializer<T>()` — функция библиотеки: анализ её видит, а при сборке плагин компилятора подставляет тот же сгенерированный сериализатор, без рефлексии.
  Проверка: detekt `ReifiedSerializer` (своё правило)

  Обёртки сворачиваются в тип: `ListSerializer(X.serializer())` → `serializer<List<X>>()`. Правило — и для сериализаторов библиотеки: `serializer<JsonElement>()`, `serializer<String>()`. Исключение — полиморфный корень, которому `serializer<T>()` не даёт нужного правила (`@Contextual`, `@file:UseSerializers`): объект-сериализатор передаётся явно (KT-KIT-12), правило его не ловит.

  ```kotlin
  // Разрешено
  private val ITEM_PAGES = serializer<List<GraphqlResponse<IssueItemsDto>>>()
  val user = json.decodeFromString(serializer<UserDto>(), text)

  // Запрещено — анализ detekt не разрешает сгенерированный метод
  private val ITEM_PAGES = ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))
  val user = json.decodeFromString(UserDto.serializer(), text)
  ```
  ````
- [ ] 4. `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 5. Проверки языка: не применимы — Markdown
- [ ] 6. Коммит — `classes.md`

### Приёмка
- [ ] Что даёт этот PR — `ReifiedSerializerSpec` зелёный: 5 случаев находок, 3 — без
- [ ] Крайние случаи обработаны — вложенный вызов (две находки), составной получатель, `module.serializer(type)` и `serializer<T>()` не ловятся
- [ ] Полный набор тестов зелёный — `./gradlew build` и `./gradlew -p gradle-plugin build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам: `:adapters:detektMain :adapters:detektTest --rerun` без «compiler errors found during analysis»; правило ловит и не ловит по случаям; спеки `:adapters` без правки ожиданий, порог 98; байткод `BoardKt` — из спайка задачи 1
- [ ] Документация: `docs/code-style/kotlin/classes.md` — KT-CLASS-12 (задача 6)

## Открыто
- нет
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: в любом файле `:adapters` временно написать `val probe = RepositoryResponse.serializer()` → `./gradlew :adapters:detektMain` — находка `KT-CLASS-12. \`X.serializer()\` → \`serializer<X>()\`…`; вернуть файл как было.

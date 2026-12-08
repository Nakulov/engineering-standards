# Триггер check для long-веток

**Цель:** `task setup --check` сообщает об отклонении, когда `standards/long` требует `check`, а workflow с `check` не запускается для PR в `long/**`.
**Архитектура:** адаптер читает `.github/workflows/*.yml|yaml` с `dev`, разбирает YAML kaml и отдаёт триггеры PR у workflow с job `check` фактом `RulesetFacts.Available`. Ядро сопоставляет их с образцом long-ветки по правилам фильтров GitHub Actions и решает: ок, заметка или отклонение.
**Стек:** Kotlin, kaml `0.104.0` (новая библиотека `:adapters`), kotlinx.serialization, Kotest + KotestKit `2.2.0`, mockk.

---

## Ограничения
- Не трогать: workflow-файлы проектов — стандарт их не создаёт, `setup` только проверяет.
- Не трогать: банк знаний (`docs/`) — описание триггера CI в банке решено не заводить (груминг #389), хватает подсказки в отклонении.
- YAML — только в `:adapters` и только kaml; `:core` без библиотек (`scripts/ARCHITECTURE.md`, «Правила»).
- Не входит: триггеры `push`, `workflow_dispatch`; шаблоны веток с `!`, `?`, `+`, `[]` не сопоставляются — заметка.
- Объём — один PR ≈ 15 файлов, сверх лимита 10: решение пользователя на этапе 2 плана.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: проверка в шаге «защита» `task setup`: при прогоне `check` на `dev` — запускает ли workflow с `check` его для PR в `long/**`.
- Какую проблему решает, что даёт: PR блока long-плана больше не висит в BLOCKED неожиданно — расхождение «правило требует `check`, workflow его не запускает» видно до первого PR блока.
- Как встраивается: новая ветка в `decideRequiredCheck` (`RulesetFacts.kt`), только при `hasCheckRun`; сбор — в `RepositorySetupFacts.getRulesets()`.
- Критерии цели:
  - workflow с `check` и `on.pull_request.branches: [dev]` → `task setup --check` выдаёт отклонение с подсказкой добавить `long/**` в `on.pull_request.branches`; тест падает до исправления и проходит после;
  - триггер с `long/**`, без фильтра веток или `branches-ignore: [dev]` → сообщения нет;
  - проверить нельзя (workflow с `check` не найден, битый YAML, неподдерживаемый шаблон) → заметка, не отклонение;
  - прогона `check` на `dev` нет → поведение прежнее, workflow не читаются;
  - в проекте пилота `task setup --check` выводит `[ok]` после правки триггера.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt` — эталоны `standards/dev`/`standards/long`, `check` в обоих при `hasCheckRun` (`createStandardRulesets:138`); сообщения `decideRequiredCheck:129`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — сбор `hasCheckRun`, `hasWorkflows` (`getRulesets:72`); содержимое workflow не читается.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt` — `read`, `findOrNull` (404 → `null`, прочие ошибки — `TaskError.Failure`), `encodeUrlPart`.
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MessageKind.kt` — `DEVIATION` роняет код выхода, `NOTE` — нет.
  - `scripts/ARCHITECTURE.md` — таблица модулей и правило зависимостей `:adapters`; таблицу сверяет `FindArchitectureErrorsSpec`.
- Паттерны: факты `setup` — `gh api` + разбор (`RepositorySetupFacts`); массив без DTO — деревом kotlinx (`isLabelUsed:190`); решение — чистые функции-расширения над фактами в `:core`; тесты — `withGivens` + `shouldReturnTest`, mockk-моки `GitHub` в адаптере.
- Зависимости: kaml `com.charleskorn.kaml:kaml:0.104.0` (тянет `kotlinx-serialization-core`, `snakeyaml-engine-kmp`, `okio`); API: `Yaml.default.parseToYamlNode(String)`, `YamlMap.entries`/`get<T>(key)`/`getScalar`, `YamlList.items`, `YamlScalar.content`, `YamlNull`, расширения `yamlMap`/`yamlList`/`yamlScalar` (бросают `IncorrectTypeException`), все ошибки разбора — наследники `YamlException`.

## Структура файлов
Отвечает за зависимость kaml:
- Изменить: `gradle/libs.versions.toml` — версия и библиотека `kaml`.
- Изменить: `scripts/adapters/build.gradle.kts:11` — `implementation(libs.kaml)`.
- Изменить: `scripts/ARCHITECTURE.md:11,23` — `libs.kaml` в таблице `:adapters`, правило: YAML workflow — деревом kaml.

Отвечает за сопоставление шаблона ветки:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BranchGlob.kt` — шаблон фильтра веток GitHub Actions; вход: `BranchGlob(pattern: String)`, `isSupported: Boolean`, `isMatching(branch: String): Boolean`.
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BranchGlobSpec.kt` — таблица шаблонов и веток.

Отвечает за триггер PR:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PullRequestTrigger.kt` — sealed триггер `AnyBranch` / `Branches` / `BranchesIgnore`; в задаче 4 — расширения `canRunFor(branch: String): Boolean`, `hasUnsupportedPattern(): Boolean`.

Отвечает за разбор workflow:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/CheckTriggerParser.kt` — триггеры PR у workflow с job `check`; вход: `CheckTriggerParser.parse(text: String): List<PullRequestTrigger>?`.
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/CheckTriggerParserSpec.kt`, `CheckTriggerParserSpecData.kt` — формы `on`, job по ключу и `name`, битый YAML.

Отвечает за решение шага «защита»:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt:50,90,129,160` — поля `unparsedWorkflows`, `checkTriggers`; `decideRequiredCheck` → список сообщений с веткой триггеров.
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt`, `RulesetFactsSpecData.kt` — случаи триггеров.

Отвечает за сбор фактов workflow:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:72` — чтение папки workflow на `dev`, разбор, поля факта.
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt` — папка с workflow, 404.

Итого ≈ 15 файлов → один PR (исключение из лимита — решение пользователя).

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — А: разбирать YAML workflow библиотекой.
- Подход и архитектура: адаптер (`RepositorySetupFacts`) при `hasCheckRun` читает список `contents/.github/workflows?ref=dev`, тела `.yml`/`.yaml` — сырым текстом, разбирает `CheckTriggerParser` (kaml). Ядро: `checkTriggers.any { canRunFor("long/1-x") }` — нет → `DEVIATION`.
- Решения:
  - `ref=dev` — PR в long берёт workflow из базы, а long ответвлена от `dev`;
  - `pull_request_target` — триггер наравне с `pull_request`: результат тот же — прогон `check` у PR;
  - «проверить нельзя» → `NOTE`: `checkTriggers = null` (папки нет, 404, или ни в одном разобранном файле нет job `check`), битый YAML — файл в `unparsedWorkflows`, неподдерживаемый шаблон;
  - workflow с `check` без PR-триггера (`checkTriggers = []`) → `DEVIATION`;
  - ошибки сети и API (не 404) — `TaskError.Failure`, как у остальных фактов `setup` (`GitHub.findOrNull`, `GitHub.read`).
- Изменено при плане (дополняет решения груминга):
  - job `check` — по имени прогона: `name` job, без него — ключ job (так GitHub называет check run); job `check` с `name: Build` — не `check`;
  - тело файла — заголовком `Accept: application/vnd.github.raw+json`, не base64 из JSON: без декодирования;
  - `checkTriggers = null` и есть битые файлы → только заметки о битых файлах, без «не из GitHub Actions»: причина «не найден» тогда неверна;
  - новые поля `Available` — со значениями по умолчанию (`emptyList()`, `null`): ядро и адаптер меняются разными задачами, сборка зелёная после каждой.
- Как вписывается в систему: новое сообщение шага «защита» `setup`; `DEVIATION` роняет код в `--check` (`MessageKind.kt`).
- Обратная совместимость: не нужна — факт внутренний, сообщения добавляются.
- Запасной: поиск строк без парсера (подход Б) — переходим, если kaml не собирается с kotlinx-serialization `1.12.0` проекта.
- Отклонено: поиск строк без парсера — ложные отклонения или `[ok]` на обычных формах YAML (`on: [push, pull_request]`, кавычки, комментарии); сузить `standards/long` до PR без `check` — PR блоков сливаются без CI.

## Технические детали
- Структуры данных: `PullRequestTrigger` (`:core`, `setup`) — `AnyBranch`, `Branches(patterns)`, `BranchesIgnore(patterns)`. `RulesetFacts.Available` + `unparsedWorkflows: List<String> = emptyList()`, `checkTriggers: List<PullRequestTrigger>? = null`.
- Параметры и форматы: шаблон — `*` без `/`, `**` с `/`; образец long-ветки — `long/1-x`; список — `gh api repos/{owner}/{repo}/contents/.github/workflows?ref=dev`; тело — `gh api -H "Accept: application/vnd.github.raw+json" repos/{owner}/{repo}/contents/.github/workflows/<имя>?ref=dev`.
- Поток обработки: список файлов → `.yml`/`.yaml` → тела → `CheckTriggerParser.parse` (`YamlException` → файл в `unparsedWorkflows`) → `null` (нет `check`) пропускается → плоский `checkTriggers` (`null`, если ни одного) → `:core`: `decideLongTrigger`.
- Сообщения (`RulesetFacts.kt`):
  - `DEVIATION`: `standards/long ждёт check, а workflow с check не запускается для PR в long/** — добавьте long/** в on.pull_request.branches`
  - `NOTE`: `check не из workflow GitHub Actions на dev — запуск для PR в long/** не проверен`
  - `NOTE`: `фильтр веток workflow с check — шаблон с !, ?, + или [] — запуск для PR в long/** не проверен`
  - `NOTE`: `<файл>: YAML не разобран — запуск check для PR в long/** по нему не проверен`

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: `task setup --check` видит, что workflow с `check` не запускается для PR в long-ветку
  - [x] Задача 1: зависимость kaml в `:adapters`
  - [x] Задача 2: сопоставление шаблона ветки
  - [x] Задача 3: разбор триггеров `check` из workflow
  - [ ] Задача 4: решение «защиты» по триггерам
  - [ ] Задача 5: сбор фактов workflow с `dev`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- запуск `task setup --check` в проекте пилота после обновления `task`

## PR 1: `task setup --check` видит, что workflow с `check` не запускается для PR в long-ветку
**Объём:** каталог версий, сборка `:adapters`, `ARCHITECTURE.md`; `BranchGlob`, `PullRequestTrigger`, `RulesetFacts` со спеками в `:core`; `CheckTriggerParser`, `RepositorySetupFacts` со спеками в `:adapters`; ≈ 15 файлов

### Задача 1: зависимость kaml в `:adapters`
- Изменить: `gradle/libs.versions.toml` — `kaml`
- Изменить: `scripts/adapters/build.gradle.kts:11` — `implementation(libs.kaml)`
- Изменить: `scripts/ARCHITECTURE.md:11,23` — строка таблицы и правило

Тест — `FindArchitectureErrorsSpec`: сверяет таблицу со сборкой.

- [x] 1. Падающий тест: зависимость без строки таблицы. В `gradle/libs.versions.toml`, раздел `[versions]`, после `kotlinx-serialization = "1.12.0"`:
  ```toml
  kaml = "0.104.0"
  ```
  раздел `[libraries]`, после `jimfs = …`:
  ```toml
  kaml = { module = "com.charleskorn.kaml:kaml", version.ref = "kaml" }
  ```
  В `scripts/adapters/build.gradle.kts` после `implementation(libs.jakarta.inject)`:
  ```kotlin
      implementation(libs.kaml)
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `:adapters зависит от libs.kaml в сборке, нет в scripts/ARCHITECTURE.md`
- [x] 3. Минимальный код: `scripts/ARCHITECTURE.md`, строка `:adapters`:
  ```markdown
  | `:adapters` | внешний мир: файлы, процессы, git, GitHub, доска, исполнитель, сбор фактов; тестовые реализации — в `testFixtures` | `:core` | `libs.jakarta.inject`, `libs.kotlinx.serialization.json`, `libs.kaml` |
  ```
  правило (строки 23–24):
  ```markdown
  - `:adapters` зависит только от `:core`, `jakarta.inject`, `kotlinx.serialization.json` и `kaml`: JSON-файлы проекта
    разбираются деревом kotlinx, YAML workflow GitHub Actions — деревом kaml; своих парсеров нет.
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`; `./gradlew :adapters:compileKotlin` — `BUILD SUCCESSFUL` (kaml разрешается с kotlinx-serialization `1.12.0`; нет — ⚠️ и запасной подход, вопрос пользователю)
- [x] 5. Запустить `./gradlew :repo-checks:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — каталог, сборка и `ARCHITECTURE.md` вместе

### Задача 2: сопоставление шаблона ветки
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BranchGlob.kt` — шаблон фильтра веток
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BranchGlobSpec.kt` — таблица шаблонов

- [x] 1. Падающий тест: `BranchGlobSpec.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class BranchGlobSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "шаблон ${case.arg1}, ветка ${case.arg2}" },
          case(
              arg1 = "long/**",
              arg2 = "long/1-x",
              arg3 = true,
          ),
          case(
              arg1 = "long/**",
              arg2 = "longer/1-x",
              arg3 = false,
          ),
          case(
              arg1 = "long/*",
              arg2 = "long/1-x",
              arg3 = true,
          ),
          case(
              arg1 = "long/*",
              arg2 = "long/1-x/pr1",
              arg3 = false,
          ),
          case(
              arg1 = "**",
              arg2 = "long/1-x",
              arg3 = true,
          ),
          case(
              arg1 = "*",
              arg2 = "long/1-x",
              arg3 = false,
          ),
          case(
              arg1 = "dev",
              arg2 = "long/1-x",
              arg3 = false,
          ),
          case(
              arg1 = "long/1-*",
              arg2 = "long/1-x",
              arg3 = true,
          ),
          case(
              arg1 = "long.x",
              arg2 = "longax",
              arg3 = false,
          ),
      ) { pattern, branch, expected ->
          shouldReturnTest(expected) {
              BranchGlob(pattern).isMatching(branch)
          }
      }

      withGivens(
          nameFn = { case -> "поддержан: ${case.arg1}" },
          case(arg1 = "long/**", arg2 = true),
          case(arg1 = "!long/**", arg2 = false),
          case(arg1 = "long/?", arg2 = false),
          case(arg1 = "long/+", arg2 = false),
          case(arg1 = "long/[ab]", arg2 = false),
      ) { pattern, expected ->
          shouldReturnTest(expected) {
              BranchGlob(pattern).isSupported
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BranchGlobSpec*'` — падает: `Unresolved reference 'BranchGlob'`
- [x] 3. Минимальный код: `BranchGlob.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  private val UNSUPPORTED = Regex(pattern = "[!?+\\[\\]]")
  private const val ANY_PATH = "**"
  private const val ANY_SEGMENT = "*"

  // Шаблон фильтра веток GitHub Actions: `**` — любые символы, `*` — любые, кроме `/`. `!`, `?`, `+`, `[]` стандарт не
  // сопоставляет: решение по ним было бы догадкой.
  internal class BranchGlob(
      private val pattern: String,
  ) {

      val isSupported: Boolean = !UNSUPPORTED.containsMatchIn(pattern)

      fun isMatching(branch: String): Boolean {
          return toRegex().matches(branch)
      }

      private fun toRegex(): Regex {
          val body = pattern.split(ANY_PATH)
              .joinToString(separator = ".*") { part -> toSegmentRegex(part) }
          return Regex(body)
      }

      // Буквальные куски — через Regex.escape: `.` в имени ветки не значит «любой символ».
      private fun toSegmentRegex(part: String): String {
          return part.split(ANY_SEGMENT)
              .joinToString(separator = "[^/]*") { literal -> Regex.escape(literal) }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchGlobSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: разбор триггеров `check` из workflow
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PullRequestTrigger.kt` — триггер PR
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/CheckTriggerParser.kt` — разбор workflow
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/CheckTriggerParserSpec.kt`, `CheckTriggerParserSpecData.kt` — формы `on`, job, битый YAML

- [x] 1. Падающий тест. Первый случай — `on:` остаётся строковым ключом (YAML 1.2 kaml), с кавычками и комментарием. `CheckTriggerParserSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  const val PARSER_CHECK_JOB = "jobs:\n  check:\n    runs-on: ubuntu-latest\n"
  const val PARSER_QUOTED_BRANCHES = "on:\n  pull_request:\n    branches: [\"dev\", 'long/**'] # блоки long-плана\n" +
      PARSER_CHECK_JOB
  const val PARSER_EVENT = "on: pull_request\n$PARSER_CHECK_JOB"
  const val PARSER_EVENT_LIST = "on: [push, pull_request]\n$PARSER_CHECK_JOB"
  const val PARSER_NO_SETTINGS = "on:\n  pull_request:\n  push:\n    branches: [dev]\n$PARSER_CHECK_JOB"
  const val PARSER_TARGET_IGNORE = "on:\n  pull_request_target:\n    branches-ignore: dev\n$PARSER_CHECK_JOB"
  const val PARSER_BOTH_EVENTS = "on:\n  pull_request:\n    branches: [dev]\n  pull_request_target:\n" +
      "    branches-ignore: [dev]\n$PARSER_CHECK_JOB"
  const val PARSER_PUSH_ONLY = "on: push\n$PARSER_CHECK_JOB"
  const val PARSER_TYPES_ONLY = "on:\n  pull_request:\n    types: [opened]\n$PARSER_CHECK_JOB"
  const val PARSER_WITHOUT_ON = PARSER_CHECK_JOB
  const val PARSER_NAMED_CHECK = "on: pull_request\njobs:\n  build:\n    name: check\n    runs-on: ubuntu-latest\n"
  const val PARSER_RENAMED_CHECK = "on: pull_request\njobs:\n  check:\n    name: Build\n    runs-on: ubuntu-latest\n"
  const val PARSER_WITHOUT_CHECK = "on: pull_request\njobs:\n  build:\n    runs-on: ubuntu-latest\n"
  const val PARSER_WITHOUT_JOBS = "on: pull_request\n"
  const val PARSER_UNCLOSED_LIST = "on: [push\n$PARSER_CHECK_JOB"
  const val PARSER_LIST_ROOT = "- on\n- jobs\n"
  const val PARSER_JOBS_LIST = "on: pull_request\njobs: [check]\n"
  ```
  `CheckTriggerParserSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import com.charleskorn.kaml.YamlException
  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.setup.PullRequestTrigger
  import io.kotest.core.spec.style.BehaviorSpec

  class CheckTriggerParserSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "триггеры: ${case.arg1}" },
          case(
              arg1 = "on: строковым ключом, кавычки, комментарий",
              arg2 = PARSER_QUOTED_BRANCHES,
              arg3 = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/**"))),
          ),
          case(
              arg1 = "событие строкой",
              arg2 = PARSER_EVENT,
              arg3 = listOf(element = PullRequestTrigger.AnyBranch),
          ),
          case(
              arg1 = "события списком",
              arg2 = PARSER_EVENT_LIST,
              arg3 = listOf(element = PullRequestTrigger.AnyBranch),
          ),
          case(
              arg1 = "pull_request без настроек",
              arg2 = PARSER_NO_SETTINGS,
              arg3 = listOf(element = PullRequestTrigger.AnyBranch),
          ),
          case(
              arg1 = "pull_request_target, branches-ignore строкой",
              arg2 = PARSER_TARGET_IGNORE,
              arg3 = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev"))),
          ),
          case(
              arg1 = "pull_request и pull_request_target",
              arg2 = PARSER_BOTH_EVENTS,
              arg3 = listOf(
                  PullRequestTrigger.Branches(patterns = listOf(element = "dev")),
                  PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev")),
              ),
          ),
          case(
              arg1 = "job с name: check",
              arg2 = PARSER_NAMED_CHECK,
              arg3 = listOf(element = PullRequestTrigger.AnyBranch),
          ),
          case(
              arg1 = "check только на push",
              arg2 = PARSER_PUSH_ONLY,
              arg3 = emptyList(),
          ),
          case(
              arg1 = "pull_request с types, без фильтра веток",
              arg2 = PARSER_TYPES_ONLY,
              arg3 = listOf(element = PullRequestTrigger.AnyBranch),
          ),
          case(
              arg1 = "check без ключа on",
              arg2 = PARSER_WITHOUT_ON,
              arg3 = emptyList(),
          ),
      ) { name, text, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              CheckTriggerParser.parse(text)
          }
      }

      withGivens(
          nameFn = { case -> "без check: ${case.arg1}" },
          case(arg1 = "ключ check, name: Build", arg2 = PARSER_RENAMED_CHECK),
          case(arg1 = "job build", arg2 = PARSER_WITHOUT_CHECK),
          case(arg1 = "без jobs", arg2 = PARSER_WITHOUT_JOBS),
      ) { name, text ->
          shouldReturnTest(expected = null, options = TestOptions(name)) {
              CheckTriggerParser.parse(text)
          }
      }

      withGivens(
          nameFn = { case -> "битый workflow: ${case.arg1}" },
          case(arg1 = "незакрытый список", arg2 = PARSER_UNCLOSED_LIST),
          case(arg1 = "корень — список", arg2 = PARSER_LIST_ROOT),
          case(arg1 = "jobs — список", arg2 = PARSER_JOBS_LIST),
      ) { name, text ->
          shouldThrowTest<YamlException>(options = TestOptions(name)) {
              CheckTriggerParser.parse(text)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*CheckTriggerParserSpec*'` — падает: `Unresolved reference 'PullRequestTrigger'`, `Unresolved reference 'CheckTriggerParser'`
- [x] 3. Минимальный код. `PullRequestTrigger.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /**
   * Триггер `pull_request` или `pull_request_target` workflow с проверкой `check`: для PR в какие ветки он запускает
   * прогон. Шаблоны веток — фильтры GitHub Actions.
   */
  sealed interface PullRequestTrigger {

      /** Без фильтра веток — любой PR. */
      data object AnyBranch : PullRequestTrigger

      /** `branches`: PR только в ветки по [patterns]. */
      data class Branches(
          val patterns: List<String>,
      ) : PullRequestTrigger

      /** `branches-ignore`: PR во все ветки, кроме [patterns]. */
      data class BranchesIgnore(
          val patterns: List<String>,
      ) : PullRequestTrigger
  }
  ```
  `CheckTriggerParser.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import com.charleskorn.kaml.Yaml
  import com.charleskorn.kaml.YamlList
  import com.charleskorn.kaml.YamlMap
  import com.charleskorn.kaml.YamlNode
  import com.charleskorn.kaml.YamlNull
  import com.charleskorn.kaml.YamlScalar
  import com.charleskorn.kaml.yamlList
  import com.charleskorn.kaml.yamlMap
  import com.charleskorn.kaml.yamlScalar
  import io.github.nakulov.standards.setup.PullRequestTrigger
  import io.github.nakulov.standards.setup.RulesetFacts

  private const val ON = "on"
  private const val JOBS = "jobs"
  private const val NAME = "name"
  private const val BRANCHES = "branches"
  private const val BRANCHES_IGNORE = "branches-ignore"
  private val PULL_REQUEST_EVENTS = setOf("pull_request", "pull_request_target")

  // Триггеры PR у workflow с job `check`: null — job `check` нет, пустой список — PR её не запускают. Не та форма
  // (корень или jobs — не map, ветки — не строки) — YamlException, как битый YAML: такой файл не проверить.
  internal object CheckTriggerParser {

      fun parse(text: String): List<PullRequestTrigger>? {
          val workflow = Yaml.default
              .parseToYamlNode(text)
              .yamlMap
          if (!hasCheckJob(workflow)) return null
          return findPullRequestTriggers(workflow.get<YamlNode>(ON))
      }

      private fun hasCheckJob(workflow: YamlMap): Boolean {
          val jobs = workflow.get<YamlMap>(JOBS) ?: return false
          return jobs.entries
              .any { (key, job) -> isCheckJob(key.content, job) }
      }

      // Имя прогона — `name` job, без него — ключ job: так GitHub называет check run.
      private fun isCheckJob(key: String, job: YamlNode): Boolean {
          val name = job.yamlMap
              .getScalar(NAME)
              ?.content
          return (name ?: key) == RulesetFacts.REQUIRED_CHECK
      }

      // `on` — событие строкой, списком событий или map событий с настройками.
      private fun findPullRequestTriggers(events: YamlNode?): List<PullRequestTrigger> {
          return when (events) {
              is YamlScalar -> listOfNotNull(toEventTrigger(events.content))

              is YamlList ->
                  events.items
                      .mapNotNull { event -> toEventTrigger(event.yamlScalar.content) }

              is YamlMap ->
                  events.entries
                      .filterKeys { event -> event.content in PULL_REQUEST_EVENTS }
                      .values
                      .map { settings -> toTrigger(settings) }

              else -> emptyList()
          }
      }

      private fun toEventTrigger(event: String): PullRequestTrigger? {
          return if (event in PULL_REQUEST_EVENTS) PullRequestTrigger.AnyBranch else null
      }

      // `pull_request:` без значения — фильтра веток нет.
      private fun toTrigger(settings: YamlNode): PullRequestTrigger {
          if (settings is YamlNull) return PullRequestTrigger.AnyBranch
          val filters = settings.yamlMap
          val branches = filters.get<YamlNode>(BRANCHES)
          val ignored = filters.get<YamlNode>(BRANCHES_IGNORE)
          return when {
              branches != null -> PullRequestTrigger.Branches(patterns = toPatterns(branches))
              ignored != null -> PullRequestTrigger.BranchesIgnore(patterns = toPatterns(ignored))
              else -> PullRequestTrigger.AnyBranch
          }
      }

      // Один шаблон GitHub принимает и строкой, не только списком.
      private fun toPatterns(filter: YamlNode): List<String> {
          return if (filter is YamlScalar) {
              listOf(element = filter.content)
          } else {
              filter.yamlList
                  .items
                  .map { pattern -> pattern.yamlScalar.content }
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*CheckTriggerParserSpec*'` — `BUILD SUCCESSFUL`. Падает первый случай (ключ `on` не строкой) — ⚠️, остановиться: предположение груминга о YAML 1.2 неверно, вопрос пользователю.
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`. `:core:check` здесь не запускается: `PullRequestTrigger` создают только спеки `:adapters`, а Kover считает покрытие по модулям, так что порог `:core` 100 упал бы. Покрытие `PullRequestTrigger` проверяется в задаче 4, шаг 5.
- [x] 6. Коммит — тест и код вместе

### Задача 4: решение «защиты» по триггерам
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PullRequestTrigger.kt` — расширения `canRunFor`, `hasUnsupportedPattern`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt:50,90,129,160` — поля факта, решение
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt`, `RulesetFactsSpecData.kt` — случаи триггеров

- [ ] 1. Падающий тест. `RulesetFactsSpecData.kt` — после `RULESETS_FOREIGN`:
  ```kotlin
  const val RULESETS_NO_LONG_TRIGGER = "standards/long ждёт check, а workflow с check не запускается для PR в long/** — " +
      "добавьте long/** в on.pull_request.branches"
  const val RULESETS_NOT_ACTIONS = "check не из workflow GitHub Actions на dev — запуск для PR в long/** не проверен"
  const val RULESETS_UNSUPPORTED_PATTERN = "фильтр веток workflow с check — шаблон с !, ?, + или [] — запуск для PR в " +
      "long/** не проверен"
  const val RULESETS_BROKEN_WORKFLOW = "broken.yaml: YAML не разобран — запуск check для PR в long/** по нему не проверен"
  ```
  после `makeMissingRunCreateResult`:
  ```kotlin
  fun makeTriggerFacts(triggers: List<PullRequestTrigger>?, unparsedWorkflows: List<String>): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = makeStandardExistingRulesets(),
          foreignNames = emptyList(),
          hasCheckRun = true,
          hasWorkflows = false,
          isDevProtected = false,
          unparsedWorkflows = unparsedWorkflows,
          checkTriggers = triggers,
      )
  }

  fun makeLongTriggerDeviationResult(): StepResult {
      return makeRulesetsResult(
          actions = emptyList(),
          messages = listOf(element = StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_NO_LONG_TRIGGER)),
      )
  }

  fun makeTriggerNoteResult(text: String): StepResult {
      return makeRulesetsResult(
          actions = emptyList(),
          messages = listOf(element = StepMessage(kind = MessageKind.NOTE, text = text)),
      )
  }

  fun makeBrokenDevOnlyResult(): StepResult {
      return makeRulesetsResult(
          actions = emptyList(),
          messages = listOf(
              StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_NO_LONG_TRIGGER),
              StepMessage(kind = MessageKind.NOTE, text = RULESETS_BROKEN_WORKFLOW),
          ),
      )
  }
  ```
  `makeCheckedFacts` — прогон есть, workflow запускает `check` для любого PR, прежние случаи не меняются:
  ```kotlin
  private fun makeCheckedFacts(
      rulesets: List<ExistingRuleset>,
      foreignNames: List<String>,
      isDevProtected: Boolean,
  ): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = rulesets,
          foreignNames = foreignNames,
          hasCheckRun = true,
          hasWorkflows = false,
          isDevProtected = isDevProtected,
          checkTriggers = listOf(element = PullRequestTrigger.AnyBranch),
      )
  }
  ```
  `RulesetFactsSpec.kt` — случаи в конец `withGivens`, после `tags: нет update`:
  ```kotlin
          case(
              arg1 = "long: check только для PR в dev",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeLongTriggerDeviationResult(),
          ),
          case(
              arg1 = "long: branches dev и long/**",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/**"))),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeOkRulesetsResult(),
          ),
          case(
              arg1 = "long: branches-ignore dev",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev"))),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeOkRulesetsResult(),
          ),
          case(
              arg1 = "long: branches-ignore long/**",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "long/**"))),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeLongTriggerDeviationResult(),
          ),
          case(
              arg1 = "long: workflow с check без PR-триггера",
              arg2 = makeTriggerFacts(triggers = emptyList(), unparsedWorkflows = emptyList()),
              arg3 = makeLongTriggerDeviationResult(),
          ),
          case(
              arg1 = "long: второй workflow с check для long/*",
              arg2 = makeTriggerFacts(
                  triggers = listOf(
                      PullRequestTrigger.Branches(patterns = listOf(element = "dev")),
                      PullRequestTrigger.Branches(patterns = listOf(element = "long/*")),
                  ),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeOkRulesetsResult(),
          ),
          case(
              arg1 = "long: check не из GitHub Actions",
              arg2 = makeTriggerFacts(triggers = null, unparsedWorkflows = emptyList()),
              arg3 = makeTriggerNoteResult(text = RULESETS_NOT_ACTIONS),
          ),
          case(
              arg1 = "long: шаблон с ?",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/?"))),
                  unparsedWorkflows = emptyList(),
              ),
              arg3 = makeTriggerNoteResult(text = RULESETS_UNSUPPORTED_PATTERN),
          ),
          case(
              arg1 = "long: битый YAML, check не найден",
              arg2 = makeTriggerFacts(triggers = null, unparsedWorkflows = listOf(element = "broken.yaml")),
              arg3 = makeTriggerNoteResult(text = RULESETS_BROKEN_WORKFLOW),
          ),
          case(
              arg1 = "long: битый YAML, check только для PR в dev",
              arg2 = makeTriggerFacts(
                  triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
                  unparsedWorkflows = listOf(element = "broken.yaml"),
              ),
              arg3 = makeBrokenDevOnlyResult(),
          ),
  ```
  Случаи «прогона check нет» (`ruleset'ов нет, CI нет`, `workflow без прогона`) — прежние: триггеры при `hasCheckRun = false` не смотрятся.
- [ ] 2. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — падает: ошибка компиляции — нет параметра `checkTriggers` / `unparsedWorkflows` у `Available`
- [ ] 3. Минимальный код. `PullRequestTrigger.kt` — после интерфейса:
  ```kotlin
  // Шаблон с `!`, `?`, `+`, `[]` — запуск для ветки не определить: решение по такому триггеру было бы догадкой.
  internal fun PullRequestTrigger.hasUnsupportedPattern(): Boolean {
      return when (this) {
          PullRequestTrigger.AnyBranch -> false
          is PullRequestTrigger.Branches -> hasUnsupported(patterns)
          is PullRequestTrigger.BranchesIgnore -> hasUnsupported(patterns)
      }
  }

  internal fun PullRequestTrigger.canRunFor(branch: String): Boolean {
      return when (this) {
          PullRequestTrigger.AnyBranch -> true
          is PullRequestTrigger.Branches -> patterns.any { pattern -> BranchGlob(pattern).isMatching(branch) }
          is PullRequestTrigger.BranchesIgnore -> patterns.none { pattern -> BranchGlob(pattern).isMatching(branch) }
      }
  }

  private fun hasUnsupported(patterns: List<String>): Boolean {
      return patterns.any { pattern -> !BranchGlob(pattern).isSupported }
  }
  ```
  `RulesetFacts.kt` — константы после `MISSING_RUN_TEXT`:
  ```kotlin
  private const val LONG_PATTERN = "long/**"
  private const val LONG_SAMPLE = "long/1-x"
  private const val NOT_CHECKED_TEXT = "запуск для PR в $LONG_PATTERN не проверен"
  private const val NO_LONG_TRIGGER_TEXT = "$LONG ждёт ${RulesetFacts.REQUIRED_CHECK}, а workflow с " +
      "${RulesetFacts.REQUIRED_CHECK} не запускается для PR в $LONG_PATTERN — добавьте $LONG_PATTERN в " +
      "on.pull_request.branches"
  private const val NOT_ACTIONS_TEXT = "${RulesetFacts.REQUIRED_CHECK} не из workflow GitHub Actions на " +
      "${InitialBranchFacts.DEV} — $NOT_CHECKED_TEXT"
  private const val UNSUPPORTED_PATTERN_TEXT = "фильтр веток workflow с ${RulesetFacts.REQUIRED_CHECK} — шаблон с " +
      "!, ?, + или [] — $NOT_CHECKED_TEXT"
  private const val UNPARSED_TEXT = "YAML не разобран — запуск ${RulesetFacts.REQUIRED_CHECK} для PR в " +
      "$LONG_PATTERN по нему не проверен"
  ```
  `Available` — KDoc и поля:
  ```kotlin
      /**
       * [rulesets] — ruleset'ы стандарта, которые уже есть; [foreignNames] — имена прочих; [hasWorkflows] собирается,
       * только когда [hasCheckRun] ложно; [isDevProtected] — на `dev` классическая защита. [unparsedWorkflows] — файлы
       * workflow на `dev` с неразобранным YAML; [checkTriggers] — триггеры PR у workflow с `check`: `null` — такого
       * workflow нет, пустой — PR его не запускают. Оба собираются, только когда [hasCheckRun] истинно.
       */
      data class Available(
          val rulesets: List<ExistingRuleset>,
          val foreignNames: List<String>,
          val hasCheckRun: Boolean,
          val hasWorkflows: Boolean,
          val isDevProtected: Boolean,
          val unparsedWorkflows: List<String> = emptyList(),
          val checkTriggers: List<PullRequestTrigger>? = null,
      ) : RulesetFacts
  ```
  `decideAvailable` — `messages = decideRequiredCheck() + foreignMessages,` вместо `listOfNotNull(decideRequiredCheck()) + foreignMessages`.
  `decideRequiredCheck` — вместо прежней, и новые функции под ней:
  ```kotlin
  private fun RulesetFacts.Available.decideRequiredCheck(): List<StepMessage> {
      if (hasCheckRun) return decideLongTrigger()
      val message = if (hasWorkflows) {
          StepMessage(kind = MessageKind.DEVIATION, text = MISSING_RUN_TEXT)
      } else {
          StepMessage(kind = MessageKind.WAITING_CI, text = NO_CI_TEXT)
      }
      return listOf(element = message)
  }

  // Эталон long требует check и у PR блока — запустит ли его workflow, видно по триггерам. Битый файл решение не
  // роняет: оно — по остальным, файл — заметкой; «не найден» при битых файлах неверно — только они.
  private fun RulesetFacts.Available.decideLongTrigger(): List<StepMessage> {
      val unparsedMessages = unparsedWorkflows.map { file ->
          StepMessage(kind = MessageKind.NOTE, text = "$file: $UNPARSED_TEXT")
      }
      val triggers = checkTriggers ?: return unparsedMessages.ifEmpty {
          listOf(element = StepMessage(kind = MessageKind.NOTE, text = NOT_ACTIONS_TEXT))
      }
      return listOfNotNull(decideTriggers(triggers)) + unparsedMessages
  }

  // Неподдерживаемый шаблон — не отклонение: по нему long может и запускаться.
  private fun decideTriggers(triggers: List<PullRequestTrigger>): StepMessage? {
      val (unsupported, supported) = triggers.partition { trigger -> trigger.hasUnsupportedPattern() }
      return when {
          supported.any { trigger -> trigger.canRunFor(LONG_SAMPLE) } -> null
          unsupported.isNotEmpty() -> StepMessage(kind = MessageKind.NOTE, text = UNSUPPORTED_PATTERN_TEXT)
          else -> StepMessage(kind = MessageKind.DEVIATION, text = NO_LONG_TRIGGER_TEXT)
      }
  }
  ```
  `createStandardRulesets`, ruleset `LONG` — `include = "refs/heads/$LONG_PATTERN",` вместо `"refs/heads/long/**"` (одно значение — одна константа, KT-CLASS-3).
- [ ] 4. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог `:core` 100: каждая ветка `canRunFor`, `hasUnsupportedPattern`, классы `PullRequestTrigger`, `decideLongTrigger` покрыта случаями шага 1)
- [ ] 6. Коммит — тест и код вместе

### Задача 5: сбор фактов workflow с `dev`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:33,72` — константы, чтение папки и тел, поля факта
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt` — папка с workflow, 404

- [ ] 1. Падающий тест. `RepositorySetupFactsSpecData.kt` — после `SETUP_FACTS_PROTECTION`:
  ```kotlin
  const val SETUP_FACTS_WORKFLOW_LISTING = "[{\"name\":\"ci.yml\",\"type\":\"file\"}," +
      "{\"name\":\"README.md\",\"type\":\"file\"},{\"name\":\"broken.yaml\",\"type\":\"file\"}]"
  const val SETUP_FACTS_CI_WORKFLOW = "on:\n  pull_request:\n    branches: [dev]\n" +
      "jobs:\n  check:\n    runs-on: ubuntu-latest\n"
  const val SETUP_FACTS_BROKEN_WORKFLOW = "on: [push\n"
  ```
  после `makeDevProtectionArgs`:
  ```kotlin
  fun makeWorkflowFolderArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/contents/.github/workflows?ref=dev")
  }

  fun makeCiWorkflowArgs(): List<String> {
      return listOf(
          "api",
          "-H",
          "Accept: application/vnd.github.raw+json",
          "repos/{owner}/{repo}/contents/.github/workflows/ci.yml?ref=dev",
      )
  }

  fun makeBrokenWorkflowArgs(): List<String> {
      return listOf(
          "api",
          "-H",
          "Accept: application/vnd.github.raw+json",
          "repos/{owner}/{repo}/contents/.github/workflows/broken.yaml?ref=dev",
      )
  }
  ```
  после `makeProtectedNoRunRulesetFacts`:
  ```kotlin
  // README.md — не workflow: не читается; broken.yaml — битый YAML, ci.yml — check только для PR в dev.
  fun makeDevWorkflowRulesetFacts(): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = emptyList(),
          foreignNames = emptyList(),
          hasCheckRun = true,
          hasWorkflows = false,
          isDevProtected = false,
          unparsedWorkflows = listOf(element = "broken.yaml"),
          checkTriggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
      )
  }
  ```
  импорт `io.github.nakulov.standards.setup.PullRequestTrigger`.
  `RepositorySetupFactsSpec.kt` — прежний случай с прогоном `check` (строка 58): имя `"ruleset'ы: две страницы, чужой без подробностей, прогон check есть, папки workflow нет"`, после заглушки `makeCheckRunsArgs()`:
  ```kotlin
          every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns null
  ```
  (ожидание `makeTagsAndDevRulesetFacts()` — прежнее: `checkTriggers = null`, `unparsedWorkflows = []` по умолчанию). Новый случай — после него:
  ```kotlin
      given(name = "ruleset'ов нет, прогон check есть — workflow на dev: ci.yml, README.md, битый broken.yaml") {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
          every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
          every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
          every { gitHub.findOrNull(makeWorkflowFolderArgs()) } returns SETUP_FACTS_WORKFLOW_LISTING
          every { gitHub.read(makeCiWorkflowArgs()) } returns SETUP_FACTS_CI_WORKFLOW
          every { gitHub.read(makeBrokenWorkflowArgs()) } returns SETUP_FACTS_BROKEN_WORKFLOW
          every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
          shouldReturnTest(makeDevWorkflowRulesetFacts()) {
              facts.getRulesets()
          }
      }
  ```
  Случаи без прогона `check` (`ruleset'ов нет, ветки dev нет`, `прогона check нет, workflow есть`) — прежние: строгий мок падает на любом чтении папки workflow — это и есть проверка «при `hasCheckRun = false` contents не читаются».
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — падает: новый случай — `expected: Available(… unparsedWorkflows=[broken.yaml], checkTriggers=[Branches(patterns=[dev])])` но `unparsedWorkflows=[], checkTriggers=null`; прежний случай с прогоном — зелёный
- [ ] 3. Минимальный код. `RepositorySetupFacts.kt` — константы после `WORKFLOWS`:
  ```kotlin
  private const val WORKFLOW_FOLDER = "$REPOSITORY/contents/.github/workflows"
  private const val DEV_REF = "ref=${InitialBranchFacts.DEV}"
  private const val HEADER = "-H"
  private const val RAW_ACCEPT = "Accept: application/vnd.github.raw+json"
  private const val FILE_NAME = "name"
  private const val EXTENSION_DELIMITER = "."
  private val WORKFLOW_EXTENSIONS = setOf("yml", "yaml")
  ```
  импорты: `com.charleskorn.kaml.YamlException`, `io.github.nakulov.standards.setup.PullRequestTrigger`, `kotlinx.serialization.json.JsonElement`, `kotlinx.serialization.json.jsonObject`, `kotlinx.serialization.json.jsonPrimitive`.
  `getRulesets` — целиком:
  ```kotlin
      override fun getRulesets(): RulesetFacts {
          val pages = gitHub.readPagesUnlessPlanLimited(RULESETS) ?: return RulesetFacts.Unavailable
          val (standard, foreign) = GitHubJson.decode(SUMMARY_PAGES, pages)
              .flatten()
              .partition { summary -> summary.name in RulesetFacts.STANDARD_NAMES }
          val rulesets = standard.map { summary -> readRuleset(summary.id) }
          val hasCheckRun = hasDevCheckRun()
          val hasWorkflows = !hasCheckRun && countTotal(WORKFLOWS) > 0
          val workflows = if (hasCheckRun) readDevWorkflows() else null
          val parsed = workflows.orEmpty()
              .mapValues { (_, text) -> parseWorkflow(text) }
          val protection = gitHub.findOrNull(listOf(API, "$DEV_BRANCH/protection"))
          return RulesetFacts.Available(
              rulesets = rulesets,
              foreignNames = foreign.map { summary -> summary.name },
              hasCheckRun = hasCheckRun,
              hasWorkflows = hasWorkflows,
              isDevProtected = protection != null,
              unparsedWorkflows = parsed.filterValues { result -> result.isFailure }
                  .keys
                  .toList(),
              checkTriggers = findCheckTriggers(parsed.values),
          )
      }
  ```
  новые приватные функции — после `countTotal`:
  ```kotlin
      // PR в long берёт workflow из базы, а long ответвляется от dev: триггеры читаются с dev. Папки нет (404) — null.
      private fun readDevWorkflows(): Map<String, String>? {
          val listing = gitHub.findOrNull(listOf(API, "$WORKFLOW_FOLDER?$DEV_REF")) ?: return null
          return GitHubJson.decode(JsonArray.serializer(), listing)
              .map { entry -> toFileName(entry) }
              .filter { name -> name.substringAfterLast(EXTENSION_DELIMITER) in WORKFLOW_EXTENSIONS }
              .associateWith { name -> readDevWorkflow(name) }
      }

      // Из записи папки нужно одно имя — дерево без DTO, как в isLabelUsed.
      private fun toFileName(entry: JsonElement): String {
          return entry.jsonObject
              .getValue(FILE_NAME)
              .jsonPrimitive
              .content
      }

      // Тело — сырым текстом: без base64 из JSON-ответа contents.
      private fun readDevWorkflow(name: String): String {
          val args = listOf(
              API,
              HEADER,
              RAW_ACCEPT,
              "$WORKFLOW_FOLDER/${encodeUrlPart(name)}?$DEV_REF",
          )
          return gitHub.read(args)
      }

      // Битый YAML — не сбой setup: файл уходит в unparsedWorkflows, решение — по остальным.
      private fun parseWorkflow(text: String): Result<List<PullRequestTrigger>?> {
          return try {
              Result.success(CheckTriggerParser.parse(text))
          } catch (error: YamlException) {
              Result.failure(error)
          }
      }

      // Ни в одном разобранном workflow нет job check — null: прогон check идёт не из них.
      private fun findCheckTriggers(results: Collection<Result<List<PullRequestTrigger>?>>): List<PullRequestTrigger>? {
          val triggerLists = results.mapNotNull { result -> result.getOrNull() }
          return if (triggerLists.isEmpty()) null else triggerLists.flatten()
      }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (`LargeClass` ≤ 250 строк у `RepositorySetupFacts`: ≈ 240; порог `:adapters` 98)
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Что даёт этот PR — проверено: случай `long: check только для PR в dev` — `DEVIATION` с подсказкой; сбор с `dev` — триггеры и битые файлы в факте
- [ ] Крайние случаи обработаны: `on` строкой, списком, map; `pull_request:` без настроек; `pull_request_target`; `branches`/`branches-ignore` строкой; job по `name`; 404 папки; битый YAML; неподдерживаемый шаблон; нет прогона `check` — workflow не читаются
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам (пилот — «После завершения»)

## Открыто
- нет
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: в проекте пилота #377 после установки новой `task` — `task setup --check`; триггер уже поправлен вручную (`long/**` в `on.pull_request.branches`) → строка «защита» `[ok]`. Обратный случай покрыт тестом `long: check только для PR в dev`.

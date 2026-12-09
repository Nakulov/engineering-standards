# Выпуск по тегу

**Цель:** выпуск стандарта — тег `vX.Y.Z` с заметками, который ставит `task release`; сборки `dev` нумеруются от последнего тега, `task update` сравнивает версии по семантике.
**Архитектура:** номер версии — `ReleaseVersion` в `:core`, им пользуются `update` и `release`. `task release --draft` печатает черновик по истории `origin/dev`, а `task release <версия> --notes-file` проверяет и ставит аннотированный тег. Скилл `/release` составляет заметки по черновику, а workflow `release.yml` публикует версию и создаёт GitHub Release с текстом тега.
**Стек:** Kotlin, Clikt, Dagger 2, Kotest + KotestKit, MockK, kotlinx.serialization, `git`, `gh`, GitHub Actions.

---

## Ограничения
- Не трогать KotestKit: он переходит на общий процесс после #9.
- Не трогать настройку защиты тегов `v*` — это #8.
- `release.yml` — только этого репозитория; вынос общих шагов в `workflow_call` — #9.
- `:core` не читает диск и не знает git: только через порты `FactSource` (`scripts/ARCHITECTURE.md`, «Правила»).
- `@Suppress` — только с согласия пользователя (KT-DOC-7).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется:
  - номер версии `ReleaseVersion`;
  - семантическое сравнение в `task update`;
  - номер сборок `dev` от тега;
  - команда `task release` в двух формах;
  - документ процесса `docs/commands/release.md` и шаблон заметок `docs/commands/release-notes.md`;
  - скилл `/release`;
  - workflow `release.yml`.
- Какую проблему решает: общего процесса выпуска нет. Номера `1.0.<номер запуска>` разные у разных workflow, тегов нет, и проектам не на что закрепиться (#9, #23).
- Как встраивается: два канала. Каждое слияние в `dev` публикует сборку `dev`. Выпуск — тег, который пользователь ставит через `/release`.
- Критерии цели:
  - `task release --draft` печатает прошлый выпуск, номера следующего и коммиты после него с частями;
  - `task release <версия> --notes-file <файл>` отказывает: номер не `X.Y.Z` или не больше прошлого, первый выпуск меньше `1.1.0`, нет заметок или раздела «Что сделать проекту», нет изменений, `check` не зелёный. Иначе ставит аннотированный тег с заметками на последний коммит `origin/dev` и отправляет его;
  - тег `v*` запускает `release.yml`: тег на коммите `dev` → публикация `task` и `standards.kotlin` с `VERSION` из тега → Release с текстом тега;
  - сборки `dev` — `<patch+1 после последнего тега>-dev.<число коммитов>`, до первого тега — `1.1.0-dev.<N>`; одинаковы у обоих `publish-*.yml`;
  - локальная сборка `task` — `0.0.0-SNAPSHOT`;
  - `task update` сравнивает по семантике: выпуск `1.1.0` новее `1.1.0-dev.5`, `1.1.1-dev.10` новее `1.1.1-dev.9`, `1.1.0-dev.3` новее старой `1.0.36`;
  - `docs/commands/release.md` описывает процесс, критерии уровня, договор общего и проектного; `docs/commands/release-notes.md` — шаблон заметок;
  - первый выпуск — `v1.1.0` (изменено при плане: в груминге — `v1.0.0`).

## Контекст
- Задействованные файлы:
  - `scripts/core/.../task/update/UpdateFacts.kt:30` — сравнение по последней части номера;
  - `scripts/app/build.gradle.kts:9-12` — локальная версия `1.0.0`;
  - `.github/workflows/publish-task.yml:36`, `publish-gradle-plugin.yml:31` — `1.0.${{ github.run_number }}`;
  - `gradle-plugin/conventions/build.gradle.kts:9`, `gradle-plugin/detekt-rules/build.gradle.kts:6` — комментарии о версии;
  - `scripts/core/.../fact/GitFactSource.kt`, `GitHubFactSource.kt` — порты фактов;
  - `scripts/adapters/.../fact/GitFacts.kt`, `GitHubFacts.kt` — их реализации;
  - `scripts/core/.../action/GitAction.kt` — действия git, `scripts/adapters/.../action/GitActionHandler.kt` — их выполнение;
  - `scripts/app/.../graph/CliModule.kt` — регистрация команд;
  - `scripts/repo-checks/.../FindWorkflowErrors.kt` — каждый скилл упомянут в `docs/workflow.md`.
- Паттерны:
  - команда: `Request` + `collect…Facts` + `…Facts.decide…` в `:core`, оболочка `…Command` + `runDecision` в `:app` (`GroomedCommand.kt`, `CommitCommand.kt`);
  - git — классы над `GitCommand` (`GitRemote.kt`);
  - GitHub — `GitHub.read` + DTO через `GitHubJson.decode` (`GitHubFacts.kt:69`).
- Зависимости: новых нет.
- Образцы `GitCommits.kt:42` и `GitHubFacts.kt:24` пишут `listOf(…)` из трёх и больше аргументов одной строкой — это нарушает KT-FMT-11. Новый код пишем по банку: каждый аргумент с новой строки.

## Структура файлов
Отвечает за номер версии:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt` — разбор, сравнение, следующие номера; вход: `ReleaseVersion.parse(text): ReleaseVersion?`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpec.kt`, `ReleaseVersionSpecData.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt:19-33` — сравнение через `ReleaseVersion`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpec.kt`, `UpdateFactsSpecData.kt` — случаи сборок `dev` и выпусков
- Изменить: `scripts/app/build.gradle.kts:9-12` — локальная версия `0.0.0-SNAPSHOT`
- Изменить: `docs/commands/update.md:11-13` — как сравниваются версии

Отвечает за номер сборки `dev`:
- Создать: `.github/actions/dev-version/dev-version.sh` — расчёт номера сборки `dev` по тегам; вход: `dev-version.sh [папка]`
- Создать: `.github/actions/dev-version/action.yml` — шаг-обёртка; вход: `outputs.version`
- Изменить: `.github/workflows/publish-task.yml`, `.github/workflows/publish-gradle-plugin.yml` — номер из шага `dev-version`
- Изменить: `gradle-plugin/conventions/build.gradle.kts:9`, `gradle-plugin/detekt-rules/build.gradle.kts:6` — комментарий о версии

Отвечает за историю выпуска:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseCommit.kt` — коммит после выпуска
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt` — история и черновик; вход: `ReleaseHistory.decideDraft(): Decision`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpec.kt`, `ReleaseHistorySpecData.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt` — `getReleaseHistory(): ReleaseHistory`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt` — теги выпуска и лог; вход: `findLastTag(ref): String?`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpec.kt`, `GitTagsSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt` — `getReleaseHistory()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt`

Отвечает за команду `task release`:
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommand.kt` — разбор формы, оболочка решения
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideRelease`
- Создать: `docs/commands/release.md` — документ команды и процесса выпуска
- Изменить: `docs/commands/README.md:21` — строка `task release`

Отвечает за статус проверки `check`:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/CheckState.kt` — итог `check` и отказ по нему
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/CheckStateSpec.kt`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt` — `getCheckState(commit): CheckState`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/CheckRunsResponse.kt`, `CheckRunDto.kt` — ответ `check-runs`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/CheckRunsResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/check_runs.json`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt` — `getCheckState`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt`

Отвечает за тег выпуска:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt` — `PushReleaseTag`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt`
- Изменить: `GitTags.kt`, `GitTagsSpec.kt`, `GitTagsSpecData.kt` — `pushReleaseTag`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt` — ветка `PushReleaseTag`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`

Отвечает за решение выпуска:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseRequest.kt` — аргументы и сбор фактов; вход: `ReleaseRequest.collectReleaseFacts(source): ReleaseFacts`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt` — решение; вход: `ReleaseFacts.decideRelease(request): Decision`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseRequestSpec.kt`, `ReleaseFactsSpec.kt`, `ReleaseFactsSpecData.kt`
- Изменить: `ReleaseCommand.kt`, `ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt`, `docs/commands/release.md` — форма `<версия> --notes-file`

Отвечает за процесс выпуска:
- Создать: `.github/workflows/release.yml` — публикация по тегу и Release
- Создать: `docs/commands/release-notes.md` — шаблон заметок
- Изменить: `docs/commands/release.md` — процесс, уровень версии, договор общего и проектного
- Создать: `skills/release/SKILL.md` — скилл `/release`
- Изменить: `docs/workflow.md` — раздел «Выпуск»

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура — из груминга #38 (журнал `plans/journal/groom-38.md`):
  - одна версия на репозиторий;
  - два канала: `dev` и тег;
  - номер — из тега;
  - заметки — текст аннотированного тега и Release;
  - механику делает `task release`, суждение — скилл `/release`;
  - документы — в `docs/commands/`;
  - `release.yml` — только этого репозитория.
- Решения:
  - `ReleaseVersion` — один класс сравнения для `update` и `release`: правило «сборка `dev` младше выпуска» живёт в одном месте.
  - Первый выпуск — `v1.1.0`, до него сборки `dev` — `1.1.0-dev.<N>`. В GitHub Packages уже лежат `1.0.1`…`1.0.36`, а по семантике `v1.0.0` и `1.0.1-dev.N` младше их (изменено при плане, решение пользователя 2026-12-09).
  - Версия не по формату — младше любой (`ReleaseVersion.OLDEST`): такую установку `update` заменяет опубликованной, а не падает.
  - Прошлый выпуск — наибольший тег `v[0-9]*` в истории ref (`git tag --merged --sort=-v:refname`). То же правило — в `dev-version`: у сборки и у `task release` один прошлый выпуск.
  - Коммиты после тега — из `git log`, без `gh`: слияние squash, заголовок коммита = заголовок PR с `(#N)`.
  - Тег — `git tag --annotate --cleanup=verbatim --file`: иначе git вырежет строки `## …` заметок. Не отправился в `origin` — локальный тег удаляется, иначе повтор увидит его прошлым выпуском.
  - Статус `check` — последний запуск по `GET …/commits/<sha>/check-runs?check_name=check`.
  - Сборки `dev` — шаг `.github/actions/dev-version`: номер один у обоих `publish-*.yml`, а скрипт не дублируется.
  - Команда разбита по 10 файлов на PR: блоки 3, 5, 6 — история, `check` и тег без команды (решение пользователя 2026-12-09: одна задача, ≈ 7 блоков).
- Как вписывается в систему:
  - новые факты — методы существующих портов `GitFactSource` и `GitHubFactSource`;
  - действие — `GitAction`;
  - команда — `@IntoSet` в `CliModule`.
- Обратная совместимость: нужна. Установки `1.0.N` переходят на новую схему через `task update` — после PR 1 в них новый код сравнения, а старый код (до PR 1) берёт число после последней точки, и `1.1.0-dev.412` для него больше `1.0.36`.
- Запасной: заметки через `workflow_dispatch` с параметром — переходим, если аннотированный тег не доходит до `release.yml` с текстом (тег из `checkout` становится лёгким).
- Отклонено (из груминга):
  - своя версия у каждой части — нужна таблица совместимости;
  - публикация только по тегу — правку нельзя проверить без выпуска;
  - каждое слияние — выпуск — решение об уровне в каждом PR;
  - номер в файле — PR на выпуск;
  - `release-notes/<версия>.md` через PR — PR на выпуск;
  - `gh release create` из `task release` — Release до публикации;
  - переиспользуемый workflow в #38 — это вопросы #9;
  - файл «часть → пути» — проектный файл, от которого ушли в #49.
- Отклонено при плане:
  - эпик из пяти подзадач — пользователь выбрал одну задачу;
  - блоки сверх лимита 10 файлов — противоречат правилу PR;
  - отдельный порт `ReleaseHistoryFactSource` — лишние файлы, история — это git.

## Технические детали
- Структуры данных:
  - `ReleaseVersion(major, minor, patch, devNumber: Int? = null)`;
  - `ReleaseCommit(subject, paths)`;
  - `ReleaseHistory(commit, commits, lastTag: String? = null)`;
  - `CheckState { SUCCESS, PENDING, FAILED, MISSING }`;
  - `ReleaseRequest(version, notesPath)`;
  - `ReleaseFacts(history, checkState, notes: String? = null)`;
  - `GitAction.PushReleaseTag(tag, commit, notesFile)`.
- Форматы:
  - выпуск — `X.Y.Z`, тег — `vX.Y.Z`;
  - сборка `dev` — `X.Y.Z-dev.N`;
  - локальная — `0.0.0-SNAPSHOT` (сравнивается как `0.0.0-dev.0`);
  - лог — `git log --format=%x1e%s --name-only`: запись начинается с U+001E, первая строка — заголовок, дальше файлы.
- Черновик — строки stdout:
  ```
  прошлый выпуск: v1.1.0
  следующий: patch 1.1.1, minor 1.2.0, major 2.0.0
  Команда task release (#410) — docs, scripts
  ```
  Выпусков нет — первой строкой `выпусков нет — первый выпуск: 1.1.0`, без строки «следующий».
- Поток выпуска:
  1. `/release` → `task release --draft`.
  2. Скилл заполняет `release-notes.md` в файл временной папки, пользователь правит.
  3. `task release <версия> --notes-file <файл>` проверяет и делает `git tag -a v<версия> <коммит origin/dev>` + `git push origin refs/tags/v<версия>`.
  4. `release.yml`: тег на коммите `dev` → `VERSION` → публикация → `gh release create --notes-file <текст тега>`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: task update сравнивает версии по семантике
  - [x] Задача 1: номер версии `ReleaseVersion`
  - [x] Задача 2: `task update` сравнивает через `ReleaseVersion`
  - [x] Приёмка
- PR 2: сборки dev нумеруются от тега выпуска
  - [x] Задача 3: шаг `dev-version` и публикация с его номером
  - [x] Приёмка
- PR 3: черновик выпуска строится по истории origin/dev
  - [x] Задача 4: черновик в ядре — `ReleaseHistory.decideDraft`
  - [x] Задача 5: теги и лог — `GitTags`
  - [x] Задача 6: факт `getReleaseHistory`
  - [x] Приёмка
- PR 4: команда task release --draft печатает черновик
  - [ ] Задача 7: `ReleaseCommand` с `--draft`
  - [ ] Задача 8: документ `docs/commands/release.md`
  - [ ] Приёмка
- PR 5: статус проверки check читается из GitHub
  - [ ] Задача 9: `CheckState`
  - [ ] Задача 10: ответ `check-runs` и факт `getCheckState`
  - [ ] Приёмка
- PR 6: тег выпуска с заметками уходит в origin
  - [ ] Задача 11: действие `PushReleaseTag`
  - [ ] Задача 12: `GitTags.pushReleaseTag` и обработчик
  - [ ] Приёмка
- PR 7: команда task release <версия> ставит тег выпуска
  - [ ] Задача 13: решение выпуска `decideRelease`
  - [ ] Задача 14: форма `<версия> --notes-file` команды
  - [ ] Задача 15: документ — форма выпуска
  - [ ] Приёмка
- PR 8: выпуск проходит от /release до GitHub Release
  - [ ] Задача 16: шаблон заметок и процесс в `release.md`
  - [ ] Задача 17: workflow `release.yml`
  - [ ] Задача 18: скилл `/release` и раздел в `docs/workflow.md`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- После слияния PR 1 — комментарий в #9 и #23: первый выпуск — `v1.1.0`, а не `v1.0.0` (в груминге); причина — сборки `1.0.1`…`1.0.36` в GitHub Packages; для #9 закрепление `@v1` не меняется.
- Первый выпуск `v1.1.0` через `/release`: Release с заметками, в GitHub Packages — `task` и `standards.kotlin` `1.1.0`.
- После слияния PR 2 — запуск `Публикация task` печатает версию `1.1.0-dev.<N>`; `task update` ставит её поверх `1.0.N`.

## PR 1: task update сравнивает версии по семантике
**Объём:**
- `ReleaseVersion.kt`, `ReleaseVersionSpec.kt`, `ReleaseVersionSpecData.kt` — номер версии;
- `UpdateFacts.kt`, `UpdateFactsSpec.kt`, `UpdateFactsSpecData.kt` — сравнение;
- `scripts/app/build.gradle.kts` — локальная версия;
- `docs/commands/update.md` — описание.

≈ 8 файлов.

### Задача 1: номер версии `ReleaseVersion`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt` — разбор, сравнение, следующие номера
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpec.kt` — разбор, порядок, строки, следующие номера
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpecData.kt`

`toTag`, `parseTag`, `next*`, `FIRST` нужны с PR 3. Они здесь, чтобы ответственность «номер версии» была в одном файле и блоки 3–7 его не правили.

- [x] 1. Падающий тест: разбор, порядок, строки, следующие номера
  ```kotlin
  // ReleaseVersionSpecData.kt
  package io.github.nakulov.standards.task.release

  fun makeReleaseVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 2,
          patch = 3,
      )
  }

  fun makeDevVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 2,
          patch = 4,
          devNumber = 312,
      )
  }

  fun makeLegacyVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 0,
          patch = 36,
      )
  }

  fun makeFirstDevVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 1,
          patch = 0,
          devNumber = 3,
      )
  }

  fun makeNinthDevVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 1,
          patch = 1,
          devNumber = 9,
      )
  }

  fun makeTenthDevVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 1,
          patch = 1,
          devNumber = 10,
      )
  }

  fun makeMinorTenVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 10,
          patch = 0,
      )
  }

  fun makeNextPatchVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 2,
          patch = 4,
      )
  }

  fun makeNextMinorVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 3,
          patch = 0,
      )
  }

  fun makeNextMajorVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 2,
          minor = 0,
          patch = 0,
      )
  }
  ```
  ```kotlin
  // ReleaseVersionSpec.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class ReleaseVersionSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "разбор: ${case.arg1}" },
          case(arg1 = "1.2.3", arg2 = makeReleaseVersion()),
          case(arg1 = "1.2.4-dev.312", arg2 = makeDevVersion()),
          case(arg1 = "0.0.0-SNAPSHOT", arg2 = ReleaseVersion.OLDEST),
          case(arg1 = "1.2", arg2 = null),
          case(arg1 = "1.2.3-rc.1", arg2 = null),
          case(arg1 = "v1.2.3", arg2 = null),
      ) { text, expected ->
          shouldReturnTest(expected) {
              ReleaseVersion.parse(text)
          }
      }

      withGivens(
          nameFn = { case -> "тег: ${case.arg1}" },
          case(arg1 = "v1.2.3", arg2 = makeReleaseVersion()),
          case(arg1 = "1.2.3", arg2 = null),
      ) { tag, expected ->
          shouldReturnTest(expected) {
              ReleaseVersion.parseTag(tag)
          }
      }

      withGivens(
          nameFn = { case -> "${case.arg1} младше ${case.arg2}" },
          case(arg1 = makeLegacyVersion(), arg2 = makeFirstDevVersion()),
          case(arg1 = makeFirstDevVersion(), arg2 = ReleaseVersion.FIRST),
          case(arg1 = makeNinthDevVersion(), arg2 = makeTenthDevVersion()),
          case(arg1 = ReleaseVersion.FIRST, arg2 = makeNinthDevVersion()),
          case(arg1 = makeReleaseVersion(), arg2 = makeMinorTenVersion()),
          case(arg1 = ReleaseVersion.OLDEST, arg2 = makeLegacyVersion()),
      ) { older, newer ->
          shouldReturnTest(expected = true) {
              older < newer
          }
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "равная не младше")) {
          makeReleaseVersion() < makeReleaseVersion()
      }

      withGivens(
          nameFn = { case -> "строка: ${case.arg2}" },
          case(arg1 = makeReleaseVersion(), arg2 = "1.2.3"),
          case(arg1 = makeDevVersion(), arg2 = "1.2.4-dev.312"),
      ) { version, expected ->
          shouldReturnTest(expected) {
              version.toString()
          }
      }

      shouldReturnTest(expected = "v1.2.3", options = TestOptions(name = "тег выпуска")) {
          makeReleaseVersion().toTag()
      }

      shouldReturnTest(expected = makeNextPatchVersion(), options = TestOptions(name = "следующий patch")) {
          makeReleaseVersion().nextPatch()
      }

      shouldReturnTest(expected = makeNextMinorVersion(), options = TestOptions(name = "следующий minor")) {
          makeReleaseVersion().nextMinor()
      }

      shouldReturnTest(expected = makeNextMajorVersion(), options = TestOptions(name = "следующий major")) {
          makeReleaseVersion().nextMajor()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*ReleaseVersionSpec*'` — падает: `Unresolved reference: ReleaseVersion`
- [x] 3. Минимальный код: `ReleaseVersion`
  ```kotlin
  package io.github.nakulov.standards.task.release

  private const val TAG_PREFIX = "v"
  private const val DEV_SUFFIX = "-dev."
  private const val MAJOR_GROUP = 1
  private const val MINOR_GROUP = 2
  private const val PATCH_GROUP = 3
  private const val DEV_GROUP = 4
  private const val SNAPSHOT_GROUP = 5

  // X.Y.Z, затем необязательно -dev.N (группа 4 — N) или -SNAPSHOT (группа 5).
  private val FORMAT = Regex(pattern = "(\\d+)\\.(\\d+)\\.(\\d+)(?:-dev\\.(\\d+)|(-SNAPSHOT))?")

  // У выпуска номера сборки нет — он идёт после любой сборки dev своего X.Y.Z.
  private val ORDER = compareBy<ReleaseVersion> { version -> version.major }
      .thenBy { version -> version.minor }
      .thenBy { version -> version.patch }
      .thenBy { version -> version.devNumber ?: Int.MAX_VALUE }

  /**
   * Номер версии стандарта: выпуск — `X.Y.Z` (тег `vX.Y.Z`), сборка `dev` — `X.Y.Z-dev.N`, локальная сборка —
   * `0.0.0-SNAPSHOT`. Сравнение — по семантике: `1.10.0` новее `1.9.0`, сборка `dev` младше выпуска своего `X.Y.Z`,
   * сборки `dev` между собой — по [devNumber].
   */
  data class ReleaseVersion(
      val major: Int,
      val minor: Int,
      val patch: Int,
      val devNumber: Int? = null,
  ) : Comparable<ReleaseVersion> {

      companion object {

          /** Первый выпуск: старые сборки `1.0.<номер запуска>` в GitHub Packages младше него. */
          val FIRST = ReleaseVersion(
              major = 1,
              minor = 1,
              patch = 0,
          )

          /** Младше любой опубликованной: локальная сборка `0.0.0-SNAPSHOT` и версия не по формату. */
          val OLDEST = ReleaseVersion(
              major = 0,
              minor = 0,
              patch = 0,
              devNumber = 0,
          )

          /** [text] — выпуск, сборка `dev` или локальная сборка; другой формат — `null`. */
          fun parse(text: String): ReleaseVersion? {
              val match = FORMAT.matchEntire(text) ?: return null
              val groups = match.groupValues
              // У локальной сборки номера сборки нет, но она младше выпуска своего X.Y.Z: номер 0.
              val devNumber = if (groups[SNAPSHOT_GROUP].isEmpty()) groups[DEV_GROUP].toIntOrNull() else 0
              return ReleaseVersion(
                  major = groups[MAJOR_GROUP].toInt(),
                  minor = groups[MINOR_GROUP].toInt(),
                  patch = groups[PATCH_GROUP].toInt(),
                  devNumber = devNumber,
              )
          }

          /** Номер из тега выпуска `vX.Y.Z`; тег не по формату — `null`. */
          fun parseTag(tag: String): ReleaseVersion? {
              if (!tag.startsWith(TAG_PREFIX)) return null
              return parse(tag.removePrefix(TAG_PREFIX))
          }
      }

      override fun compareTo(other: ReleaseVersion): Int {
          return ORDER.compare(this, other)
      }

      override fun toString(): String {
          val release = "$major.$minor.$patch"
          return if (devNumber == null) release else "$release$DEV_SUFFIX$devNumber"
      }

      fun toTag(): String {
          return "$TAG_PREFIX$this"
      }

      fun nextPatch(): ReleaseVersion {
          return ReleaseVersion(
              major = major,
              minor = minor,
              patch = patch + 1,
          )
      }

      fun nextMinor(): ReleaseVersion {
          return ReleaseVersion(
              major = major,
              minor = minor + 1,
              patch = 0,
          )
      }

      fun nextMajor(): ReleaseVersion {
          return ReleaseVersion(
              major = major + 1,
              minor = 0,
              patch = 0,
          )
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*ReleaseVersionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: `task update` сравнивает через `ReleaseVersion`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/update/UpdateFacts.kt:15-33` — `toReleaseNumber` → `toReleaseVersion`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpec.kt:34-48` — новые случаи
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/update/UpdateFactsSpecData.kt` — данные случаев
- Изменить: `scripts/app/build.gradle.kts:9-12` — `0.0.0-SNAPSHOT`
- Изменить: `docs/commands/update.md:11` — правило сравнения

- [x] 1. Падающий тест: сборки `dev`, старые `1.0.N`, номер не по формату
  В `UpdateFactsSpecData.kt` заменить `makeLocalBuildFacts` и `makeLocalBuildProceed`, добавить в конец:
  ```kotlin
  fun makeLocalBuildFacts(): UpdateFacts {
      return UpdateFacts(installed = "0.0.0-SNAPSHOT", versions = listOf(element = "1.0.3"))
  }

  fun makeLocalBuildProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(ReleaseAction.InstallRelease(version = "1.0.3", previous = "0.0.0-SNAPSHOT")),
      )
  }

  fun makeDevBeforeReleaseFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.1.0-dev.5", versions = listOf("1.1.0-dev.5", "1.1.0"))
  }

  fun makeDevBeforeReleaseProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(ReleaseAction.InstallRelease(version = "1.1.0", previous = "1.1.0-dev.5")),
      )
  }

  fun makeLegacyInstalledFacts(): UpdateFacts {
      return UpdateFacts(installed = "1.0.36", versions = listOf("1.0.36", "1.1.0-dev.3"))
  }

  fun makeLegacyInstalledProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(ReleaseAction.InstallRelease(version = "1.1.0-dev.3", previous = "1.0.36")),
      )
  }

  fun makeDevNumberFacts(): UpdateFacts {
      return UpdateFacts(
          installed = "1.1.1-dev.9",
          versions = listOf(
              "1.1.1-dev.9",
              "1.1.1-dev.10",
              "1.1.0",
          ),
      )
  }

  fun makeDevNumberProceed(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(ReleaseAction.InstallRelease(version = "1.1.1-dev.10", previous = "1.1.1-dev.9")),
      )
  }

  fun makeUnknownInstalledFacts(): UpdateFacts {
      return UpdateFacts(installed = "local", versions = listOf(element = "1.1.0"))
  }

  fun makeUnknownInstalledProceed(): Decision.Proceed {
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = "1.1.0", previous = "local")))
  }
  ```
  В `UpdateFactsSpec.kt` заменить случай `"локальная сборка 1.0.0"` и добавить новые перед `"установлена последняя"`:
  ```kotlin
          case(
              arg1 = "локальная сборка 0.0.0-SNAPSHOT",
              arg2 = makeLocalBuildFacts(),
              arg3 = makeLocalBuildProceed(),
          ),
          case(
              arg1 = "сборка dev младше выпуска — 1.1.0 новее 1.1.0-dev.5",
              arg2 = makeDevBeforeReleaseFacts(),
              arg3 = makeDevBeforeReleaseProceed(),
          ),
          case(
              arg1 = "старая 1.0.36 младше сборки 1.1.0-dev.3",
              arg2 = makeLegacyInstalledFacts(),
              arg3 = makeLegacyInstalledProceed(),
          ),
          case(
              arg1 = "сборки dev по номеру — 1.1.1-dev.10 новее 1.1.1-dev.9",
              arg2 = makeDevNumberFacts(),
              arg3 = makeDevNumberProceed(),
          ),
          case(
              arg1 = "установлена версия не по формату",
              arg2 = makeUnknownInstalledFacts(),
              arg3 = makeUnknownInstalledProceed(),
          ),
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*UpdateFactsSpec*'` — падает: случаи «1.1.0 новее 1.1.0-dev.5» и «1.1.1-dev.10 новее 1.1.1-dev.9» — по последней части `0 < 5`, `10` против `9` в другой сборке; ожидаемое `InstallRelease`, получено «последняя версия»
- [x] 3. Минимальный код: `UpdateFacts.kt` — заменить строки 15–33
  ```kotlin
  /**
   * Решение `task update`. Версии сравниваются по семантике [ReleaseVersion]: выпуск новее сборок `dev` своего номера.
   * Установлена последняя или новее — заметка без действий; иначе — поставить последнюю.
   */
  fun UpdateFacts.decideUpdate(): Decision {
      val latest = versions.maxBy { version -> toReleaseVersion(version) }
      val current = installed
      if (current != null && toReleaseVersion(current) >= toReleaseVersion(latest)) {
          val latestNote = "task $current — последняя версия"
          return Decision.Proceed(actions = emptyList(), notes = listOf(latestNote))
      }
      return Decision.Proceed(actions = listOf(ReleaseAction.InstallRelease(version = latest, previous = current)))
  }

  // Версия не по формату — младше любой: такую установку task update заменяет опубликованной.
  private fun toReleaseVersion(version: String): ReleaseVersion {
      return ReleaseVersion.parse(version) ?: ReleaseVersion.OLDEST
  }
  ```
  с импортом `io.github.nakulov.standards.task.release.ReleaseVersion`.
  `scripts/app/build.gradle.kts:9-12`:
  ```kotlin
  // Номер версии установки: CI передаёт номер сборки dev или выпуска (-Ptask.version=…); локальная сборка —
  // 0.0.0-SNAPSHOT, младше любой опубликованной: task update ставит поверх неё опубликованную версию.
  version = providers.gradleProperty(/* propertyName = */ "task.version")
      .getOrElse(/* defaultValue = */ "0.0.0-SNAPSHOT")
  ```
  `docs/commands/update.md:11` — заменить строку:
  ```markdown
  - последняя версия — наибольшая по семантике: `1.0.10` новее `1.0.9`; выпуск `1.2.0` новее сборки `dev` `1.2.0-dev.40`, а сборка `1.2.1-dev.41` — новее выпуска `1.2.0`; локальная сборка `0.0.0-SNAPSHOT` и версия не по формату — младше любой;
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*UpdateFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` и `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] `task update` сравнивает по семантике — проверено случаями `UpdateFactsSpec`
- [x] Крайние случаи: локальная сборка, номер не по формату, старая `1.0.36`
- [x] Полный набор тестов зелёный — `./gradlew check`
- [x] Документация: `docs/commands/update.md`

## PR 2: сборки dev нумеруются от тега выпуска
**Объём:**
- `.github/actions/dev-version/dev-version.sh`, `action.yml` — номер сборки;
- `publish-task.yml`, `publish-gradle-plugin.yml` — используют его;
- комментарии о версии в двух `build.gradle.kts` плагина.

≈ 6 файлов. Сливается после PR 1: установки получают код сравнения раньше, чем меняется формат номера.

### Задача 3: шаг `dev-version` и публикация с его номером
- Создать: `.github/actions/dev-version/dev-version.sh` — расчёт номера; вход: `dev-version.sh [папка репозитория]`, stdout — номер
- Создать: `.github/actions/dev-version/action.yml` — шаг-обёртка: номер в `outputs.version`
- Изменить: `.github/workflows/publish-task.yml:1-2, 26, 36` — комментарий, `fetch-depth: 0`, номер из шага
- Изменить: `.github/workflows/publish-gradle-plugin.yml:1-2, 21, 31` — то же
- Изменить: `gradle-plugin/conventions/build.gradle.kts:9`, `gradle-plugin/detekt-rules/build.gradle.kts:6` — комментарий

Тест: не применим — shell и YAML без кода Kotlin; проверки языка не применимы. Проверка — тот же скрипт, запущенный локально на трёх репозиториях (шаги 2–4): без тегов, с тегом `vX.Y.Z`, с тегом не по формату.

- [x] 1. `dev-version.sh`:
  ```bash
  #!/usr/bin/env bash
  # Номер сборки dev: <patch+1 после последнего тега v*>-dev.<число коммитов>; тегов нет — 1.1.0-dev.<число коммитов>
  # (первый выпуск — v1.1.0, ReleaseVersion.FIRST). Прошлый выпуск — наибольший тег v* в истории HEAD, как у task release.
  # Тег не по формату vX.Y.Z — ошибка с подсказкой, как у task release. Папка репозитория — первый аргумент, по умолчанию
  # текущая.
  set -eu
  dir=${1:-.}
  tag=$(git -C "$dir" tag --list --merged HEAD --sort=-v:refname 'v[0-9]*' | head -n 1)
  count=$(git -C "$dir" rev-list --count HEAD)
  if [ -z "$tag" ]; then
    base=1.1.0
  elif [[ "$tag" =~ ^v([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
    base="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.$((BASH_REMATCH[3] + 1))"
  else
    echo "тег $tag не в формате vX.Y.Z — уберите его: git push origin --delete $tag" >&2
    exit 1
  fi
  echo "$base-dev.$count"
  ```
  `action.yml`:
  ```yaml
  # Номер сборки dev — общий для publish-task.yml и publish-gradle-plugin.yml; расчёт — dev-version.sh рядом. Нужен
  # checkout с fetch-depth: 0 — вся история и теги.
  name: Номер сборки dev
  description: Номер сборки dev от последнего тега выпуска

  outputs:
    version:
      description: Номер сборки, например 1.4.1-dev.312
      value: ${{ steps.version.outputs.version }}

  runs:
    using: composite
    steps:
      # Присваивание, а не echo "$(…)": упавший скрипт останавливает шаг (bash -e), номер не пишется пустым.
      - id: version
        shell: bash
        run: |
          version=$(bash "$GITHUB_ACTION_PATH/dev-version.sh")
          echo "version=$version" >> "$GITHUB_OUTPUT"
  ```
  `publish-task.yml` — заголовок, checkout и шаг публикации:
  ```yaml
  # Публикация архива task в GitHub Packages при слиянии в dev — сборка dev: номер <patch+1>-dev.<число коммитов> от
  # последнего тега выпуска (.github/actions/dev-version); task update сравнивает его с установленным. Тесты здесь не
  # запускаются: проверки идут до PR. Выпуск по тегу — release.yml.
  ```
  ```yaml
        - uses: actions/checkout@v4
          with:
            fetch-depth: 0
  ```
  ```yaml
        - id: version
          uses: ./.github/actions/dev-version
        - name: Публикация
          env:
            GPR_USER: ${{ github.actor }}
            GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
            VERSION: ${{ steps.version.outputs.version }}
  ```
  `publish-gradle-plugin.yml` — те же три правки; заголовок:
  ```yaml
  # Публикация плагина standards.kotlin в GitHub Packages при слиянии в dev: jar плагина, маркер и правила detekt.
  # Номер — сборки dev, как у task (.github/actions/dev-version). Тесты здесь не запускаются: проверки идут до PR.
  ```
  `gradle-plugin/conventions/build.gradle.kts:9`:
  ```kotlin
  // Группа — та же, что у detekt-rules: POM плагина ссылается на правила. Версию задаёт CI: -Pversion=<сборка dev или выпуск>.
  ```
  `gradle-plugin/detekt-rules/build.gradle.kts:6`:
  ```kotlin
  // Группа — та же, что у conventions: плагин тянет правила по своему POM. Версию задаёт CI: -Pversion=<сборка dev или выпуск>.
  ```
- [x] 2. Без тегов — этот репозиторий: `bash .github/actions/dev-version/dev-version.sh` — вывод `1.1.0-dev.<число коммитов>`
- [x] 3. С тегом — временный репозиторий `<tmp>/tagged` во временной папке сессии, по одной команде:
  - `git init --quiet <tmp>/tagged`
  - `git -C <tmp>/tagged commit --quiet --allow-empty --message первый`
  - `git -C <tmp>/tagged tag v1.4.0`
  - `bash .github/actions/dev-version/dev-version.sh <tmp>/tagged` — вывод `1.4.1-dev.1`
- [x] 4. Тег не по формату — временный репозиторий `<tmp>/bad`: `git init --quiet <tmp>/bad`, `git -C <tmp>/bad commit --quiet --allow-empty --message первый`, `git -C <tmp>/bad tag v2.0.0-rc.1`, затем `bash .github/actions/dev-version/dev-version.sh <tmp>/bad` — код 1, stderr `тег v2.0.0-rc.1 не в формате vX.Y.Z — уберите его: git push origin --delete v2.0.0-rc.1`
- [x] 5. Запустить `./gradlew -p gradle-plugin build` — `BUILD SUCCESSFUL` (правились комментарии)
- [x] 6. Коммит

### Приёмка
- [x] Номер сборки одинаков у обоих `publish-*.yml` — оба через `dev-version`
- [x] Случаи: тегов нет — `1.1.0-dev.<N>`; тег `v1.4.0` — `1.4.1-dev.<N>`; тег не по формату — ошибка с подсказкой, публикации нет
- [x] Полный набор тестов зелёный — `./gradlew check`

## PR 3: черновик выпуска строится по истории origin/dev
**Объём:**
- `ReleaseCommit.kt`, `ReleaseHistory.kt`, `ReleaseHistorySpec.kt`, `ReleaseHistorySpecData.kt` — черновик в ядре;
- `GitFactSource.kt` — порт;
- `GitTags.kt`, `GitTagsSpec.kt`, `GitTagsSpecData.kt` — git;
- `GitFacts.kt`, `GitFactsSpec.kt` — факт.

≈ 10 файлов.

### Задача 4: черновик в ядре — `ReleaseHistory.decideDraft`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseCommit.kt`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt` — история, черновик, общие отказы для `decideRelease` (PR 7)
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpec.kt`, `ReleaseHistorySpecData.kt`

- [x] 1. Падающий тест: черновик с тегом, первый выпуск, нет изменений, тег не по формату
  ```kotlin
  // ReleaseHistorySpecData.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.action.Decision

  const val HISTORY_COMMIT = "4f2a9c1e"
  const val HISTORY_TAG = "v1.1.0"
  const val HISTORY_BAD_TAG = "v1.x"
  const val HISTORY_FEATURE_NOTE = "Команда task release (#410) — docs, scripts"
  const val HISTORY_FIX_NOTE = "Опечатка в README (#409) — README.md"

  fun makeHistoryCommits(): List<ReleaseCommit> {
      return listOf(
          ReleaseCommit(
              subject = "Команда task release (#410)",
              paths = listOf(
                  "scripts/app/src/main/kotlin/Release.kt",
                  "docs/commands/release.md",
                  "scripts/core/src/main/kotlin/Release.kt",
              ),
          ),
          ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md")),
      )
  }

  fun makeTaggedHistory(): ReleaseHistory {
      return ReleaseHistory(
          commit = HISTORY_COMMIT,
          commits = makeHistoryCommits(),
          lastTag = HISTORY_TAG,
      )
  }

  fun makeFirstHistory(): ReleaseHistory {
      return ReleaseHistory(commit = HISTORY_COMMIT, commits = makeHistoryCommits())
  }

  fun makeEmptyHistory(): ReleaseHistory {
      return ReleaseHistory(
          commit = HISTORY_COMMIT,
          commits = emptyList(),
          lastTag = HISTORY_TAG,
      )
  }

  fun makeBadTagHistory(): ReleaseHistory {
      return ReleaseHistory(
          commit = HISTORY_COMMIT,
          commits = makeHistoryCommits(),
          lastTag = HISTORY_BAD_TAG,
      )
  }

  fun makeTaggedDraft(): Decision.Proceed {
      return Decision.Proceed(
          actions = emptyList(),
          notes = listOf(
              "прошлый выпуск: v1.1.0",
              "следующий: patch 1.1.1, minor 1.2.0, major 2.0.0",
              HISTORY_FEATURE_NOTE,
              HISTORY_FIX_NOTE,
          ),
      )
  }

  fun makeFirstDraft(): Decision.Proceed {
      return Decision.Proceed(
          actions = emptyList(),
          notes = listOf(
              "выпусков нет — первый выпуск: 1.1.0",
              HISTORY_FEATURE_NOTE,
              HISTORY_FIX_NOTE,
          ),
      )
  }

  fun makeNothingNewRefusal(): Decision.Refused {
      return Decision.Refused(text = "в origin/dev нет изменений после v1.1.0 — выпускать нечего")
  }

  fun makeBadTagRefusal(): Decision.Refused {
      return Decision.Refused(text = "тег v1.x не в формате vX.Y.Z — уберите его: git push origin --delete v1.x")
  }
  ```
  ```kotlin
  // ReleaseHistorySpec.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class ReleaseHistorySpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "черновик: ${case.arg1}" },
          case(
              arg1 = "после выпуска v1.1.0",
              arg2 = makeTaggedHistory(),
              arg3 = makeTaggedDraft(),
          ),
          case(
              arg1 = "выпусков не было",
              arg2 = makeFirstHistory(),
              arg3 = makeFirstDraft(),
          ),
          case(
              arg1 = "изменений нет",
              arg2 = makeEmptyHistory(),
              arg3 = makeNothingNewRefusal(),
          ),
          case(
              arg1 = "тег не по формату",
              arg2 = makeBadTagHistory(),
              arg3 = makeBadTagRefusal(),
          ),
      ) { _, history, expected ->
          shouldReturnTest(expected) {
              history.decideDraft()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — падает: `Unresolved reference: ReleaseCommit`
- [x] 3. Минимальный код:
  ```kotlin
  // ReleaseCommit.kt
  package io.github.nakulov.standards.task.release

  /** Коммит `dev` после прошлого выпуска: [subject] — заголовок PR со squash-слияния, [paths] — изменённые файлы. */
  data class ReleaseCommit(
      val subject: String,
      val paths: List<String>,
  )
  ```
  ```kotlin
  // ReleaseHistory.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.action.Decision

  private const val PATH_SEPARATOR = '/'
  private const val PARTS_SEPARATOR = ", "

  /**
   * История выпуска на `origin/dev`: [commit] — последний коммит, [commits] — коммиты после прошлого выпуска от новых
   * к старым, [lastTag] — тег прошлого выпуска, `null` — выпусков не было.
   */
  data class ReleaseHistory(
      val commit: String,
      val commits: List<ReleaseCommit>,
      val lastTag: String? = null,
  )

  /**
   * Черновик выпуска — заметками, без действий: прошлый выпуск, номера следующего по уровням и коммиты с частями
   * репозитория — папками верхнего уровня их файлов. Текст заметок по черновику составляет скилл `/release`. Отказ:
   * изменений после прошлого выпуска нет, тег прошлого выпуска не по формату.
   */
  fun ReleaseHistory.decideDraft(): Decision {
      if (commits.isEmpty()) return createNothingNewRefusal()
      val versionNotes = findVersionNotes() ?: return createBadTagRefusal()
      val commitNotes = commits.map { commit -> toCommitNote(commit) }
      return Decision.Proceed(actions = emptyList(), notes = versionNotes + commitNotes)
  }

  /**
   * Отказ «выпускать нечего» — общий для черновика и выпуска. Изменений нет только после тега: без тега в историю
   * входит вся `origin/dev`, и она не пуста.
   */
  internal fun ReleaseHistory.createNothingNewRefusal(): Decision.Refused {
      return Decision.Refused(text = "в origin/dev нет изменений после $lastTag — выпускать нечего")
  }

  /** Отказ: тег прошлого выпуска не `vX.Y.Z` — номер следующего от него не посчитать. */
  internal fun ReleaseHistory.createBadTagRefusal(): Decision.Refused {
      return Decision.Refused(text = "тег $lastTag не в формате vX.Y.Z — уберите его: git push origin --delete $lastTag")
  }

  // Тега нет — первый выпуск FIRST; тег не по формату — null.
  private fun ReleaseHistory.findVersionNotes(): List<String>? {
      val tag = lastTag ?: return listOf(element = "выпусков нет — первый выпуск: ${ReleaseVersion.FIRST}")
      val last = parseReleaseTag(tag) ?: return null
      return listOf(
          "прошлый выпуск: $tag",
          "следующий: patch ${last.nextPatch()}, minor ${last.nextMinor()}, major ${last.nextMajor()}",
      )
  }

  private fun toCommitNote(commit: ReleaseCommit): String {
      val parts = commit.paths.map { path -> path.substringBefore(PATH_SEPARATOR) }
          .distinct()
          .sorted()
          .joinToString(separator = PARTS_SEPARATOR)
      return "${commit.subject} — $parts"
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 5: теги и лог — `GitTags`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpec.kt`, `GitTagsSpecData.kt`

- [x] 1. Падающий тест: `fetch`, `findLastTag`, `resolveCommit`, `findCommitsSince`
  ```kotlin
  // GitTagsSpecData.kt
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.standards.task.release.ReleaseCommit
  import io.github.nakulov.standards.task.release.ReleaseHistory

  const val TAGS_REF = "origin/dev"
  const val TAGS_LAST = "v1.2.0"
  const val TAGS_COMMIT = "4f2a9c1e"

  // Вывод git log --format=%x1e%s --name-only: запись начинается с U+001E, затем заголовок, пустая строка, файлы.
  const val TAGS_LOG = "\u001eКоманда task release (#410)\n\nscripts/app/Release.kt\ndocs/commands/release.md\n" +
      "\u001eОпечатка в README (#409)\n\nREADME.md"

  fun makeFetchTagsArgs(): List<String> {
      return listOf(
          "fetch",
          "--quiet",
          "--tags",
          "origin",
      )
  }

  fun makeMergedTagsArgs(): List<String> {
      return listOf(
          "tag",
          "--list",
          "--merged",
          TAGS_REF,
          "--sort=-v:refname",
          "v[0-9]*",
      )
  }

  fun makeTagLines(): List<String> {
      return listOf(TAGS_LAST, "v1.1.0")
  }

  fun makeResolveArgs(): List<String> {
      return listOf(
          "rev-parse",
          "--verify",
          "origin/dev^{commit}",
      )
  }

  fun makeRangeLogArgs(): List<String> {
      return listOf(
          "log",
          "--format=%x1e%s",
          "--name-only",
          "v1.2.0..origin/dev",
      )
  }

  fun makeFullLogArgs(): List<String> {
      return listOf(
          "log",
          "--format=%x1e%s",
          "--name-only",
          TAGS_REF,
      )
  }

  fun makeTagCommits(): List<ReleaseCommit> {
      return listOf(
          ReleaseCommit(
              subject = "Команда task release (#410)",
              paths = listOf("scripts/app/Release.kt", "docs/commands/release.md"),
          ),
          ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md")),
      )
  }

  // История из этих же ответов git — и для GitFactsSpec: факты git собирают её через GitTags.
  fun makeTagHistory(): ReleaseHistory {
      return ReleaseHistory(
          commit = TAGS_COMMIT,
          commits = makeTagCommits(),
          lastTag = TAGS_LAST,
      )
  }
  ```
  ```kotlin
  // GitTagsSpec.kt
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitTagsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val tags = GitTags(command)

      given(name = "свежие теги origin") {
          every { command.read(makeFetchTagsArgs()) } returns ""
          `when` {
              tags.fetch()
              then {
                  verifySequence { command.read(makeFetchTagsArgs()) }
              }
          }
      }

      withGivens(
          nameFn = { case -> "теги выпуска в истории: ${case.arg2}" },
          case(arg1 = TAGS_LAST, arg2 = makeTagLines()),
          case(arg1 = null, arg2 = emptyList<String>()),
      ) { expected, lines ->
          every { command.readLines(makeMergedTagsArgs()) } returns lines
          shouldReturnTest(expected) {
              tags.findLastTag(TAGS_REF)
          }
      }

      shouldReturnTest(expected = TAGS_COMMIT, options = TestOptions(name = "коммит ссылки")) {
          every { command.read(makeResolveArgs()) } returns TAGS_COMMIT
          tags.resolveCommit(TAGS_REF)
      }

      withGivens(
          nameFn = { case -> "коммиты после тега: ${case.arg1}" },
          case(arg1 = TAGS_LAST, arg2 = makeRangeLogArgs()),
          case(arg1 = null, arg2 = makeFullLogArgs()),
      ) { tag, args ->
          every { command.read(args) } returns TAGS_LOG
          shouldReturnTest(expected = makeTagCommits()) {
              tags.findCommitsSince(tag, TAGS_REF)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitTagsSpec*'` — падает: `Unresolved reference: GitTags`
- [x] 3. Минимальный код:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.standards.task.release.ReleaseCommit
  import jakarta.inject.Inject

  private const val ORIGIN = "origin"
  private const val RELEASE_TAGS = "v[0-9]*"
  private const val LOG_FORMAT = "--format=%x1e%s"

  // Начало записи git log: git пишет его по %x1e, в заголовке коммита его не бывает.
  private const val RECORD = '\u001e'

  /** Теги выпуска и история после них: прошлый выпуск, последний коммит, коммиты с файлами. */
  class GitTags
  @Inject constructor(
      private val command: GitCommand,
  ) {

      /** Свежие теги и ветки `origin`: выпуск считается по `origin`, а не по локальным ссылкам. */
      fun fetch() {
          command.read(
              args = listOf(
                  "fetch",
                  "--quiet",
                  "--tags",
                  ORIGIN,
              ),
          )
      }

      /** Наибольший по номеру тег выпуска `v*` в истории [ref]; тегов нет — `null`. */
      fun findLastTag(ref: String): String? {
          val args = listOf(
              "tag",
              "--list",
              "--merged",
              ref,
              "--sort=-v:refname",
              RELEASE_TAGS,
          )
          return command.readLines(args)
              .firstOrNull()
      }

      /** Коммит, на который указывает [ref]. */
      fun resolveCommit(ref: String): String {
          return command.read(
              args = listOf(
                  "rev-parse",
                  "--verify",
                  "$ref^{commit}",
              ),
          )
      }

      /** Коммиты [ref] после [tag] — от новых к старым — с изменёнными файлами; [tag] `null` — вся история [ref]. */
      fun findCommitsSince(tag: String?, ref: String): List<ReleaseCommit> {
          val range = if (tag == null) ref else "$tag..$ref"
          val args = listOf(
              "log",
              LOG_FORMAT,
              "--name-only",
              range,
          )
          return command.read(args)
              .split(RECORD)
              .filter { record -> record.isNotBlank() }
              .map { record -> toCommit(record) }
      }

      private fun toCommit(record: String): ReleaseCommit {
          val lines = record.lines()
              .filter { line -> line.isNotBlank() }
          return ReleaseCommit(subject = lines.first(), paths = lines.drop(n = 1))
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitTagsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: факт `getReleaseHistory`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitFactSource.kt:30` — новый метод в конце
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:19-27, 77` — `GitTags` в конструкторе, `getReleaseHistory`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt:42-53` — мок `tags`, случаи

- [x] 1. Падающий тест: в `GitFactsSpec.kt` после `branchBase` добавить мок и параметр конструктора, в конец спеки — два теста
  ```kotlin
      val tags = mockk<GitTags> {
          justRun { fetch() }
      }
      val git = GitFacts(
          repository = repository,
          commits = commits,
          worktree = worktree,
          remote = remote,
          branches = branches,
          branchBase = branchBase,
          tags = tags,
      )
  ```
  ```kotlin
      shouldReturnTest(expected = makeTagHistory(), options = TestOptions(name = "история выпуска на origin/dev")) {
          every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
          every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
          every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
          git.getReleaseHistory()
      }

      given(name = "история выпуска — после свежих тегов") {
          every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
          every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
          every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
          `when` {
              git.getReleaseHistory()
              then {
                  verifySequence {
                      tags.fetch()
                      tags.findLastTag(TAGS_REF)
                      tags.resolveCommit(TAGS_REF)
                      tags.findCommitsSince(TAGS_LAST, TAGS_REF)
                  }
              }
          }
      }
  ```
  Импорты: `io.github.nakulov.standards.task.git.GitTags`, `TAGS_REF`, `TAGS_LAST`, `TAGS_COMMIT`, `makeTagCommits`, `makeTagHistory` из `io.github.nakulov.standards.task.git`.
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — падает: `No parameter with name 'tags' found` / `Unresolved reference: getReleaseHistory`
- [x] 3. Минимальный код:
  `GitFactSource.kt` — в конец интерфейса, импорт `io.github.nakulov.standards.task.release.ReleaseHistory`:
  ```kotlin
      /**
       * История выпуска на свежем `origin/dev` — `git fetch --tags` внутри: прошлый выпуск — наибольший тег `v*`
       * в истории `origin/dev`, последний коммит и коммиты после тега.
       */
      fun getReleaseHistory(): ReleaseHistory
  ```
  `GitFacts.kt` — параметр конструктора после `branchBase` и метод после `getBranchAddedPaths`; импорты `io.github.nakulov.standards.action.BranchAction`, `io.github.nakulov.standards.task.git.GitTags`, `io.github.nakulov.standards.task.release.ReleaseHistory`:
  Конструктор — седьмой параметр даёт `LongParameterList`; подавление согласовано пользователем (7 зависимостей, фасад фактов git), стоит на классе (на конструкторе `AnnotationOnSeparateLine` не даёт оставить `@Inject constructor(` в одной строке), с комментарием выше:
  ```kotlin
  // Семь зависимостей: фасад фактов git собирает все источники, разбивать его по смыслу нельзя.
  @Suppress("LongParameterList")
  class GitFacts
  @Inject constructor(
      ...
      private val branchBase: GitBranchBase,
      private val tags: GitTags,
  ) : GitFactSource {
  ```
  ```kotlin
      override fun getReleaseHistory(): ReleaseHistory {
          tags.fetch()
          val lastTag = tags.findLastTag(BranchAction.DEV_BASE)
          return ReleaseHistory(
              commit = tags.resolveCommit(BranchAction.DEV_BASE),
              commits = tags.findCommitsSince(lastTag, BranchAction.DEV_BASE),
              lastTag = lastTag,
          )
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (`AdapterFactSource` делегирует `GitFactSource` — сборка `:app` проверяет граф Dagger)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Черновик строится по истории — `ReleaseHistorySpec`; история читается из `origin` — `GitTagsSpec`, `GitFactsSpec`
- [x] Крайние случаи: тегов нет, изменений нет, тег не по формату
- [x] Полный набор тестов зелёный — `./gradlew check`

## PR 4: команда task release --draft печатает черновик
**Объём:**
- `ReleaseCommand.kt`, `ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt`, `CliModule.kt` — команда;
- `docs/commands/release.md`, `docs/commands/README.md` — документ.

≈ 6 файлов.

### Задача 7: `ReleaseCommand` с `--draft`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommand.kt`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt:69` — `provideRelease` после `provideUpdate`

- [ ] 1. Падающий тест: черновик печатается, без `--draft` и с лишним аргументом — ошибка Clikt
  ```kotlin
  // ReleaseCommandSpecData.kt
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.task.release.ReleaseCommit
  import io.github.nakulov.standards.task.release.ReleaseHistory

  const val RELEASE_COMMAND_COMMIT = "4f2a9c1e"
  const val RELEASE_COMMAND_LAST = "прошлый выпуск: v1.1.0"
  const val RELEASE_COMMAND_NEXT = "следующий: patch 1.1.1, minor 1.2.0, major 2.0.0"
  const val RELEASE_COMMAND_CHANGE = "Опечатка в README (#409) — README.md"

  fun makeCommandReleaseHistory(): ReleaseHistory {
      return ReleaseHistory(
          commit = RELEASE_COMMAND_COMMIT,
          commits = listOf(ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md"))),
          lastTag = "v1.1.0",
      )
  }

  fun makeDraftArgs(): List<String> {
      return listOf(element = "--draft")
  }

  fun makeNoReleaseArgs(): List<String> {
      return emptyList()
  }

  fun makeDraftWithVersionArgs(): List<String> {
      return listOf("--draft", "1.2.0")
  }
  ```
  ```kotlin
  // ReleaseCommandSpec.kt
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.context
  import com.github.ajalt.clikt.core.obj
  import com.github.ajalt.clikt.core.parse
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldThrowTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceComponent
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class ReleaseCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val directory = makeCommandDirectory()
      val source = mockk<FactSource> {
          every { getReleaseHistory() } returns makeCommandReleaseHistory()
      }
      val executor = mockk<ActionExecutor>()
      val console = mockk<Console> {
          justRun { line(any()) }
      }
      val workspace = mockk<WorkspaceComponent> {
          every { getFactSource() } returns source
          every { getActionExecutor() } returns executor
      }
      val component = mockk<TaskComponent> {
          every { createWorkspace(any()) } returns workspace
      }
      val command = ReleaseCommand(component, console)
      command.context { obj = directory }

      given(name = "черновик") {
          `when` {
              command.parse(makeDraftArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getReleaseHistory()
                      workspace.getActionExecutor()
                      console.line(RELEASE_COMMAND_LAST)
                      console.line(RELEASE_COMMAND_NEXT)
                      console.line(RELEASE_COMMAND_CHANGE)
                  }
              }
          }
      }

      // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
      withGivens(
          nameFn = { case -> "аргументы release: ${case.arg1}" },
          case(arg1 = makeNoReleaseArgs()),
          case(arg1 = makeDraftWithVersionArgs()),
      ) { args ->
          shouldThrowTest<UsageError> {
              command.parse(args)
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*ReleaseCommandSpec*'` — падает: `Unresolved reference: ReleaseCommand`
- [ ] 3. Минимальный код:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.options.flag
  import com.github.ajalt.clikt.parameters.options.option
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.release.decideDraft
  import java.nio.file.Path

  private const val RELEASE_HELP = "--draft — черновик выпуска: прошлый тег, номера следующего, изменения после него"
  private const val NO_FORM = "укажите --draft"

  /**
   * `release --draft`: черновик выпуска по истории `origin/dev`. Без `--draft` или с лишним аргументом — ошибка Clikt
   * (код 2); решение — в ядре, выполнение — [runDecision].
   */
  class ReleaseCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "release") {

      private val directory: Path by requireObject()
      private val isDraft: Boolean by option("--draft", help = "черновик выпуска").flag()

      override fun help(context: Context): String {
          return RELEASE_HELP
      }

      override fun run() {
          if (!isDraft) throw UsageError(message = NO_FORM)
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val decision = workspace.getFactSource()
              .getReleaseHistory()
              .decideDraft()
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }
  }
  ```
  `CliModule.kt` — импорт `io.github.nakulov.standards.task.cli.ReleaseCommand` и после `provideUpdate`:
  ```kotlin
      @Provides
      @IntoSet
      fun provideRelease(component: TaskComponent, console: Console): CoreCliktCommand {
          return ReleaseCommand(component, console)
      }
  ```
- [ ] 4. Запустить `./gradlew :app:test --tests '*ReleaseCommandSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 8: документ `docs/commands/release.md`
- Создать: `docs/commands/release.md`
- Изменить: `docs/commands/README.md:21` — строка после `task update`

Тест: не применим — документ без логики; проверки языка не применимы.

- [ ] 1. `docs/commands/release.md`:
  ````markdown
  # task release

  ```
  task release --draft
  ```

  ## Когда звать
  Перед выпуском — её зовёт скилл `/release`: черновик заметок по изменениям `origin/dev` после прошлого выпуска.

  Что делает:
  - получает свежие теги и ветки `origin` — `git fetch --tags`;
  - прошлый выпуск — наибольший тег `vX.Y.Z` в истории `origin/dev`;
  - печатает прошлый выпуск и номера следующего по уровням, затем коммиты `origin/dev` после него — от новых к старым: заголовок PR со squash-слияния и части репозитория — папки верхнего уровня изменённых файлов;
  - выпусков не было — печатает «выпусков нет — первый выпуск: 1.1.0» и всю историю `origin/dev`;
  - ничего не меняет.

  ```
  прошлый выпуск: v1.1.0
  следующий: patch 1.1.1, minor 1.2.0, major 2.0.0
  Команда task release (#410) — docs, scripts
  Опечатка в README (#409) — README.md
  ```

  ## Что проверяет
  1. Форма — `--draft` без аргументов. Иначе сбой (код 2).
  2. После прошлого выпуска в `origin/dev` есть коммиты. Иначе отказ.
  3. Тег прошлого выпуска — `vX.Y.Z`. Иначе отказ.

  ## Отказы
  Код выхода 1. Текст — как печатает `task`, с подстановкой `<тег>`.

  | Текст | Причина | Что делать |
  |-------|---------|------------|
  | `в origin/dev нет изменений после <тег> — выпускать нечего` | после прошлого выпуска ничего не слито | выпуск не нужен |
  | `тег <тег> не в формате vX.Y.Z — уберите его: git push origin --delete <тег>` | тег `v…` поставлен вручную не по формату | удалить тег в `origin` и локально, повторить |

  ## Сбои
  Код выхода 2.

  | Текст | Причина | Что делать |
  |-------|---------|------------|
  | `укажите --draft` | нет формы команды | `task release --draft` |
  | `git fetch: …` | нет сети или доступа к `origin` | проверить сеть, повторить |
  ````
  `docs/commands/README.md` — после строки `task update`:
  ```markdown
  | `task release` | [release.md](release.md) | выпуск: черновик заметок, тег `vX.Y.Z` |
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL` (банк и ссылки)
- [ ] 3. Коммит

### Приёмка
- [ ] `task release --draft` печатает черновик — `ReleaseCommandSpec`
- [ ] Крайние случаи: без `--draft`, лишний аргумент — код 2
- [ ] Полный набор тестов зелёный — `./gradlew check`
- [ ] Документация: `docs/commands/release.md`, строка в `docs/commands/README.md`

## PR 5: статус проверки check читается из GitHub
**Объём:**
- `CheckState.kt`, `CheckStateSpec.kt` — итог;
- `GitHubFactSource.kt` — порт;
- `CheckRunsResponse.kt`, `CheckRunDto.kt`, `CheckRunsResponseSpec.kt`, `check_runs.json` — ответ GitHub;
- `GitHubFacts.kt`, `GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt` — факт.

≈ 10 файлов.

### Задача 9: `CheckState`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/CheckState.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/CheckStateSpec.kt`

- [ ] 1. Падающий тест: отказ по каждому итогу
  ```kotlin
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.action.Decision
  import io.kotest.core.spec.style.BehaviorSpec

  class CheckStateSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "проверка check: ${case.arg1}" },
          case(arg1 = CheckState.SUCCESS, arg2 = null),
          case(
              arg1 = CheckState.PENDING,
              arg2 = Decision.Refused(
                  text = "проверка check на последнем коммите origin/dev ещё идёт — дождитесь и повторите",
              ),
          ),
          case(
              arg1 = CheckState.FAILED,
              arg2 = Decision.Refused(text = "проверка check на последнем коммите origin/dev не прошла — почините dev"),
          ),
          case(
              arg1 = CheckState.MISSING,
              arg2 = Decision.Refused(
                  text = "проверка check на последнем коммите origin/dev не запускалась — запустите workflow " +
                      "«Проверка» на dev",
              ),
          ),
      ) { state, expected ->
          shouldReturnTest(expected) {
              state.findRefusal()
          }
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*CheckStateSpec*'` — падает: `Unresolved reference: CheckState`
- [ ] 3. Минимальный код:
  ```kotlin
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.action.Decision

  private const val SUBJECT = "проверка check на последнем коммите origin/dev"

  /** Итог последнего запуска обязательной проверки `check` на коммите: выпуск — только с [SUCCESS]. */
  enum class CheckState(
      private val problem: String?,
  ) {
      SUCCESS(problem = null),
      PENDING(problem = "ещё идёт — дождитесь и повторите"),
      FAILED(problem = "не прошла — почините dev"),
      MISSING(problem = "не запускалась — запустите workflow «Проверка» на dev"),
      ;

      /** Отказ выпуска при этом итоге; [SUCCESS] — `null`. */
      fun findRefusal(): Decision.Refused? {
          val text = problem ?: return null
          return Decision.Refused(text = "$SUBJECT $text")
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*CheckStateSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 10: ответ `check-runs` и факт `getCheckState`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/CheckRunsResponse.kt`, `CheckRunDto.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/CheckRunsResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/check_runs.json`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:17` — метод в конце
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:71` — `getCheckState` после `getEnvironment`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt`

- [ ] 1. Падающий тест: формат ответа и итог по ответу
  `check_runs.json`:
  ```json
  {
    "total_count": 1,
    "check_runs": [
      {
        "id": 101,
        "name": "check",
        "status": "completed",
        "conclusion": "success"
      }
    ]
  }
  ```
  ```kotlin
  // CheckRunsResponseSpec.kt
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class CheckRunsResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/check_runs.json",
              expected = CheckRunsResponse(
                  checkRuns = listOf(element = CheckRunDto(status = "completed", conclusion = "success")),
              ),
          )
      }
  })
  ```
  `GitHubFactsSpecData.kt` — в конец:
  ```kotlin
  const val CHECK_COMMIT = "4f2a9c1e"
  const val CHECK_RUNS_SUCCESS = "{\"check_runs\": [{\"status\": \"completed\", \"conclusion\": \"success\"}]}"
  const val CHECK_RUNS_FAILURE = "{\"check_runs\": [{\"status\": \"completed\", \"conclusion\": \"failure\"}]}"
  const val CHECK_RUNS_PENDING = "{\"check_runs\": [{\"status\": \"in_progress\", \"conclusion\": null}]}"
  const val CHECK_RUNS_EMPTY = "{\"check_runs\": []}"

  fun makeCheckRunsArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/commits/4f2a9c1e/check-runs?check_name=check")
  }
  ```
  `GitHubFactsSpec.kt` — в конец спеки, импорт `io.github.nakulov.standards.task.release.CheckState`:
  ```kotlin
      withGivens(
          nameFn = { case -> "проверка check: ${case.arg1}" },
          case(arg1 = CheckState.SUCCESS, arg2 = CHECK_RUNS_SUCCESS),
          case(arg1 = CheckState.FAILED, arg2 = CHECK_RUNS_FAILURE),
          case(arg1 = CheckState.PENDING, arg2 = CHECK_RUNS_PENDING),
          case(arg1 = CheckState.MISSING, arg2 = CHECK_RUNS_EMPTY),
      ) { expected, json ->
          every { gitHub.read(makeCheckRunsArgs()) } returns json
          shouldReturnTest(expected) {
              facts.getCheckState(CHECK_COMMIT)
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*CheckRunsResponseSpec*' --tests '*GitHubFactsSpec*'` — падает: `Unresolved reference: CheckRunsResponse`
- [ ] 3. Минимальный код:
  ```kotlin
  // CheckRunDto.kt
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Запуск проверки: [status] — `queued`, `in_progress`, `completed`; [conclusion] — итог, до завершения — `null`. */
  @Serializable
  data class CheckRunDto(
      @SerialName("status")
      val status: String,
      @SerialName("conclusion")
      val conclusion: String? = null,
  )
  ```
  ```kotlin
  // CheckRunsResponse.kt
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `GET repos/{owner}/{repo}/commits/{ref}/check-runs`: последние запуски проверок коммита. */
  @Serializable
  data class CheckRunsResponse(
      @SerialName("check_runs")
      val checkRuns: List<CheckRunDto>,
  )
  ```
  `GitHubFactSource.kt` — импорт `io.github.nakulov.standards.task.release.CheckState`, в конец:
  ```kotlin
      /** Итог последнего запуска обязательной проверки `check` на коммите [commit]. */
      fun getCheckState(commit: String): CheckState
  ```
  `GitHubFacts.kt` — константы к остальным, метод после `getEnvironment`; импорты `CheckState`, `CheckRunsResponse`:
  ```kotlin
  private const val CHECK = "check"
  private const val COMPLETED = "completed"
  private const val SUCCESS = "success"
  ```
  ```kotlin
      // GitHub по умолчанию отдаёт только последний запуск каждой проверки (filter=latest).
      override fun getCheckState(commit: String): CheckState {
          val path = "$REPOSITORY/commits/$commit/check-runs?check_name=$CHECK"
          val response = GitHubJson.decode(serializer<CheckRunsResponse>(), gitHub.read(listOf(API, path)))
          val run = response.checkRuns.firstOrNull()
          return when {
              run == null -> CheckState.MISSING
              run.status != COMPLETED -> CheckState.PENDING
              run.conclusion == SUCCESS -> CheckState.SUCCESS
              else -> CheckState.FAILED
          }
      }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*CheckRunsResponseSpec*' --tests '*GitHubFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Итог `check` читается по коммиту — `GitHubFactsSpec`
- [ ] Крайние случаи: проверки нет, идёт, упала
- [ ] Полный набор тестов зелёный — `./gradlew check`

## PR 6: тег выпуска с заметками уходит в origin
**Объём:**
- `GitAction.kt`, `GitActionSpec.kt`, `GitActionSpecData.kt` — действие;
- `GitTags.kt`, `GitTagsSpec.kt`, `GitTagsSpecData.kt` — git;
- `GitActionHandler.kt`, `GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt` — выполнение.

≈ 9 файлов.

### Задача 11: действие `PushReleaseTag`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitAction.kt:106` — новый тип в конце
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitActionSpec.kt`, `GitActionSpecData.kt`

- [ ] 1. Падающий тест: в `GitActionSpecData.kt` — в конец:
  ```kotlin
  const val GIT_ACTION_TAG_DESCRIPTION = "поставить тег v1.2.0 на 4f2a9c1e и отправить в origin"
  const val GIT_ACTION_TAG_REPORT = "тег v1.2.0 отправлен — публикацию и Release делает workflow «Выпуск»"

  fun makeReleaseTagPush(): GitAction.PushReleaseTag {
      return GitAction.PushReleaseTag(
          tag = "v1.2.0",
          commit = "4f2a9c1e",
          notesFile = "/work/notes.md",
      )
  }
  ```
  В `GitActionSpec.kt` — по случаю в каждый из трёх `withGivens`:
  ```kotlin
          case(arg1 = makeReleaseTagPush(), arg2 = GIT_ACTION_TAG_DESCRIPTION),
  ```
  ```kotlin
          case(arg1 = makeReleaseTagPush(), arg2 = GIT_ACTION_TAG_REPORT),
  ```
  ```kotlin
          case(arg1 = makeReleaseTagPush(), arg2 = false),
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — падает: `Unresolved reference: PushReleaseTag`
- [ ] 3. Минимальный код: `GitAction.kt` — после `ArchivePlans`
  ```kotlin
      /**
       * Тег выпуска [tag] на коммит [commit] — аннотированный, текст — заметки из [notesFile] как есть — и отправка в
       * `origin`: тег запускает workflow выпуска.
       */
      data class PushReleaseTag(
          val tag: String,
          val commit: String,
          val notesFile: String,
      ) : GitAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "поставить тег $tag на $commit и отправить в origin"
          }

          override fun report(): String {
              return "тег $tag отправлен — публикацию и Release делает workflow «Выпуск»"
          }
      }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*GitActionSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`. `:adapters` до задачи 12 не собирается: в `when` `GitActionHandler.kt` нет ветки нового типа. Поэтому задачи 11 и 12 — один коммит после задачи 12
- [ ] 6. Коммит — вместе с задачей 12

### Задача 12: `GitTags.pushReleaseTag` и обработчик
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt` — `pushReleaseTag`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpec.kt`, `GitTagsSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitActionHandler.kt:12-36` — `GitTags` в конструкторе, ветка
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitActionHandlerSpec.kt`, `GitActionHandlerSpecData.kt`

- [ ] 1. Падающий тест:
  `GitTagsSpecData.kt` — в конец:
  ```kotlin
  const val TAGS_NEW = "v1.3.0"
  const val TAGS_NOTES_FILE = "/work/notes.md"
  const val TAGS_PUSH_FAILURE = "git push: ! [remote rejected] v1.3.0 -> v1.3.0 (permission denied)"

  fun makeAnnotateArgs(): List<String> {
      return listOf(
          "tag",
          "--annotate",
          "--cleanup=verbatim",
          "--file",
          TAGS_NOTES_FILE,
          TAGS_NEW,
          TAGS_COMMIT,
      )
  }

  fun makePushTagArgs(): List<String> {
      return listOf(
          "push",
          "--quiet",
          "origin",
          "refs/tags/v1.3.0",
      )
  }

  fun makeDeleteTagArgs(): List<String> {
      return listOf(
          "tag",
          "--delete",
          TAGS_NEW,
      )
  }
  ```
  `GitTagsSpec.kt` — в конец спеки; импорты `io.github.nakulov.kotestkit.shouldThrowWithMessageTest`, `io.github.nakulov.standards.task.cli.TaskError`:
  ```kotlin
      given(name = "тег выпуска отправлен") {
          every { command.read(makeAnnotateArgs()) } returns ""
          every { command.read(makePushTagArgs()) } returns ""
          `when` {
              tags.pushReleaseTag(
                  TAGS_NEW,
                  TAGS_COMMIT,
                  TAGS_NOTES_FILE,
              )
              then {
                  verifySequence {
                      command.read(makeAnnotateArgs())
                      command.read(makePushTagArgs())
                  }
              }
          }
      }

      // Удаление проверяет строгий мок: вызов без заглушки delete упал бы MockKException, а не сбоем git push.
      given(name = "тег выпуска не отправлен") {
          every { command.read(makeAnnotateArgs()) } returns ""
          every { command.read(makePushTagArgs()) } throws TaskError.Failure(message = TAGS_PUSH_FAILURE)
          every { command.read(makeDeleteTagArgs()) } returns ""
          shouldThrowWithMessageTest<TaskError.Failure>(message = TAGS_PUSH_FAILURE) {
              tags.pushReleaseTag(
                  TAGS_NEW,
                  TAGS_COMMIT,
                  TAGS_NOTES_FILE,
              )
          }
      }
  ```
  `GitActionHandlerSpecData.kt` — в конец:
  ```kotlin
  const val GIT_HANDLER_TAG = "v1.2.0"
  const val GIT_HANDLER_TAG_COMMIT = "4f2a9c1e"
  const val GIT_HANDLER_NOTES_FILE = "/work/notes.md"

  fun makeGitHandlerReleaseTag(): GitAction.PushReleaseTag {
      return GitAction.PushReleaseTag(
          tag = GIT_HANDLER_TAG,
          commit = GIT_HANDLER_TAG_COMMIT,
          notesFile = GIT_HANDLER_NOTES_FILE,
      )
  }
  ```
  `GitActionHandlerSpec.kt` — мок, параметр конструктора, случай; импорт `io.github.nakulov.standards.task.git.GitTags`:
  ```kotlin
      val tags = mockk<GitTags>()
      val handler = GitActionHandler(
          commits = commits,
          remote = remote,
          savePlan = savePlan,
          archivePlans = archivePlans,
          tags = tags,
      )
  ```
  ```kotlin
      given(name = "тег выпуска") {
          justRun {
              tags.pushReleaseTag(
                  GIT_HANDLER_TAG,
                  GIT_HANDLER_TAG_COMMIT,
                  GIT_HANDLER_NOTES_FILE,
              )
          }
          `when` {
              handler.perform(makeGitHandlerReleaseTag())
              then {
                  verifySequence {
                      tags.pushReleaseTag(
                          GIT_HANDLER_TAG,
                          GIT_HANDLER_TAG_COMMIT,
                          GIT_HANDLER_NOTES_FILE,
                      )
                  }
              }
          }
      }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*GitTagsSpec*' --tests '*GitActionHandlerSpec*'` — падает: `Unresolved reference: pushReleaseTag`
- [ ] 3. Минимальный код:
  `GitTags.kt` — метод после `findCommitsSince`, импорт `io.github.nakulov.standards.task.cli.TaskError`:
  ```kotlin
      /**
       * Аннотированный тег [tag] на [commit] с текстом [notesFile] — в `origin`. Текст как есть (`--cleanup=verbatim`):
       * по умолчанию git вырезает строки с `#`, а это заголовки разделов заметок. Не отправился — локальный тег
       * удаляется: иначе повтор команды увидит его прошлым выпуском.
       */
      fun pushReleaseTag(
          tag: String,
          commit: String,
          notesFile: String,
      ) {
          val annotate = listOf(
              "tag",
              "--annotate",
              "--cleanup=verbatim",
              "--file",
              notesFile,
              tag,
              commit,
          )
          command.read(annotate)
          try {
              command.read(
                  args = listOf(
                      "push",
                      "--quiet",
                      ORIGIN,
                      "refs/tags/$tag",
                  ),
              )
          } catch (error: TaskError.Failure) {
              command.read(
                  args = listOf(
                      "tag",
                      "--delete",
                      tag,
                  ),
              )
              throw error
          }
      }
  ```
  `GitActionHandler.kt` — параметр конструктора и ветка; импорт `io.github.nakulov.standards.task.git.GitTags`; KDoc класса дополнить «тег выпуска — в [GitTags]»:
  ```kotlin
      private val archivePlans: ArchivePlansHandler,
      private val tags: GitTags,
  ) {
  ```
  ```kotlin
              is GitAction.ArchivePlans -> archivePlans.perform(action)

              is GitAction.PushReleaseTag -> tags.pushReleaseTag(
                  action.tag,
                  action.commit,
                  action.notesFile,
              )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*GitTagsSpec*' --tests '*GitActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — задачи 11 и 12 вместе: тесты и код

### Приёмка
- [ ] Тег ставится аннотированным с текстом как есть и отправляется — `GitTagsSpec`
- [ ] Крайний случай: отправка упала — локальный тег удалён, сбой с текстом `git push`
- [ ] Полный набор тестов зелёный — `./gradlew check`

## PR 7: команда task release <версия> ставит тег выпуска
**Объём:**
- `ReleaseRequest.kt`, `ReleaseFacts.kt`, `ReleaseRequestSpec.kt`, `ReleaseFactsSpec.kt`, `ReleaseFactsSpecData.kt` — решение;
- `ReleaseCommand.kt`, `ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt` — форма команды;
- `docs/commands/release.md` — документ.

≈ 9 файлов.

### Задача 13: решение выпуска `decideRelease`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseRequest.kt`, `ReleaseFacts.kt`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseRequestSpec.kt`, `ReleaseFactsSpec.kt`, `ReleaseFactsSpecData.kt`

`ReleaseRequestSpec` берёт данные из `ReleaseFactsSpecData` — запрос и факты одного выпуска, как `GroomedRequestSpec` из `GroomedFactsSpecData`.

- [ ] 1. Падающий тест:
  ```kotlin
  // ReleaseFactsSpecData.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction

  const val RELEASE_COMMIT = "4f2a9c1e"
  const val RELEASE_LAST_TAG = "v1.1.0"
  const val RELEASE_VERSION = "1.2.0"
  const val RELEASE_NOTES_PATH = "/work/notes.md"
  const val RELEASE_NOTES = "## Что сделать проекту\n\nНичего\n\n## Новое\n\n- Команда task release (#410)\n"
  const val RELEASE_NOTES_HINT = "составьте заметки: скилл /release или шаблон docs/commands/release-notes.md"

  fun makeReleaseRequest(): ReleaseRequest {
      return ReleaseRequest(version = RELEASE_VERSION, notesPath = RELEASE_NOTES_PATH)
  }

  fun makeShortVersionRequest(): ReleaseRequest {
      return ReleaseRequest(version = "1.2", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeDevVersionRequest(): ReleaseRequest {
      return ReleaseRequest(version = "1.2.0-dev.5", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeLegacyVersionRequest(): ReleaseRequest {
      return ReleaseRequest(version = "1.0.0", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeReleaseHistory(lastTag: String?): ReleaseHistory {
      return ReleaseHistory(
          commit = RELEASE_COMMIT,
          commits = listOf(
              element = ReleaseCommit(subject = "Команда task release (#410)", paths = listOf(element = "scripts/x.kt")),
          ),
          lastTag = lastTag,
      )
  }

  fun makeReadyFacts(): ReleaseFacts {
      return makeFacts(lastTag = RELEASE_LAST_TAG, notes = RELEASE_NOTES)
  }

  fun makeFirstReleaseFacts(): ReleaseFacts {
      return makeFacts(lastTag = null, notes = RELEASE_NOTES)
  }

  fun makeNoNotesFacts(): ReleaseFacts {
      return makeFacts(lastTag = RELEASE_LAST_TAG, notes = null)
  }

  fun makeNoSectionFacts(): ReleaseFacts {
      return makeFacts(lastTag = RELEASE_LAST_TAG, notes = "## Новое\n\n- Команда task release (#410)\n")
  }

  fun makeSameVersionFacts(): ReleaseFacts {
      return makeFacts(lastTag = "v1.2.0", notes = RELEASE_NOTES)
  }

  fun makeBadTagFacts(): ReleaseFacts {
      return makeFacts(lastTag = "v1.x", notes = RELEASE_NOTES)
  }

  fun makeNothingNewFacts(): ReleaseFacts {
      return ReleaseFacts(
          history = ReleaseHistory(
              commit = RELEASE_COMMIT,
              commits = emptyList(),
              lastTag = RELEASE_LAST_TAG,
          ),
          checkState = CheckState.SUCCESS,
          notes = RELEASE_NOTES,
      )
  }

  fun makeFailedCheckFacts(): ReleaseFacts {
      return ReleaseFacts(
          history = makeReleaseHistory(lastTag = RELEASE_LAST_TAG),
          checkState = CheckState.FAILED,
          notes = RELEASE_NOTES,
      )
  }

  fun makeReleaseTagProceed(): Decision.Proceed {
      val tag = GitAction.PushReleaseTag(
          tag = "v1.2.0",
          commit = RELEASE_COMMIT,
          notesFile = RELEASE_NOTES_PATH,
      )
      return Decision.Proceed(actions = listOf(element = tag))
  }

  fun makeNoNotesRefusal(): Decision.Refused {
      return Decision.Refused(text = "нет файла заметок /work/notes.md — $RELEASE_NOTES_HINT")
  }

  fun makeNoSectionRefusal(): Decision.Refused {
      return Decision.Refused(text = "в заметках нет раздела «Что сделать проекту» — $RELEASE_NOTES_HINT")
  }

  fun makeSameVersionRefusal(): Decision.Refused {
      return Decision.Refused(text = "1.2.0 не больше прошлого выпуска v1.2.0 — возьмите 1.2.1, 1.3.0 или 2.0.0")
  }

  fun makeBadTagReleaseRefusal(): Decision.Refused {
      return Decision.Refused(text = "тег v1.x не в формате vX.Y.Z — уберите его: git push origin --delete v1.x")
  }

  fun makeNothingNewReleaseRefusal(): Decision.Refused {
      return Decision.Refused(text = "в origin/dev нет изменений после v1.1.0 — выпускать нечего")
  }

  fun makeFailedCheckRefusal(): Decision.Refused {
      return Decision.Refused(text = "проверка check на последнем коммите origin/dev не прошла — почините dev")
  }

  fun makeShortVersionRefusal(): Decision.Refused {
      return Decision.Refused(text = "1.2 — не номер выпуска: нужен X.Y.Z, например 1.2.0")
  }

  fun makeDevVersionRefusal(): Decision.Refused {
      return Decision.Refused(text = "1.2.0-dev.5 — не номер выпуска: нужен X.Y.Z, например 1.2.0")
  }

  fun makeLegacyVersionRefusal(): Decision.Refused {
      return Decision.Refused(text = "первый выпуск — не меньше 1.1.0: в GitHub Packages уже есть сборки 1.0.<N>")
  }

  private fun makeFacts(lastTag: String?, notes: String?): ReleaseFacts {
      return ReleaseFacts(
          history = makeReleaseHistory(lastTag),
          checkState = CheckState.SUCCESS,
          notes = notes,
      )
  }
  ```
  ```kotlin
  // ReleaseFactsSpec.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class ReleaseFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "выпуск 1.2.0: ${case.arg1}" },
          case(
              arg1 = "после v1.1.0",
              arg2 = makeReadyFacts(),
              arg3 = makeReleaseTagProceed(),
          ),
          case(
              arg1 = "первый выпуск",
              arg2 = makeFirstReleaseFacts(),
              arg3 = makeReleaseTagProceed(),
          ),
          case(
              arg1 = "нет файла заметок",
              arg2 = makeNoNotesFacts(),
              arg3 = makeNoNotesRefusal(),
          ),
          case(
              arg1 = "нет раздела",
              arg2 = makeNoSectionFacts(),
              arg3 = makeNoSectionRefusal(),
          ),
          case(
              arg1 = "прошлый выпуск v1.2.0",
              arg2 = makeSameVersionFacts(),
              arg3 = makeSameVersionRefusal(),
          ),
          case(
              arg1 = "тег не по формату",
              arg2 = makeBadTagFacts(),
              arg3 = makeBadTagReleaseRefusal(),
          ),
          case(
              arg1 = "изменений нет",
              arg2 = makeNothingNewFacts(),
              arg3 = makeNothingNewReleaseRefusal(),
          ),
          case(
              arg1 = "check упал",
              arg2 = makeFailedCheckFacts(),
              arg3 = makeFailedCheckRefusal(),
          ),
      ) { _, facts, expected ->
          shouldReturnTest(expected) {
              facts.decideRelease(makeReleaseRequest())
          }
      }

      withGivens(
          nameFn = { case -> "номер: ${case.arg1.version}" },
          case(arg1 = makeShortVersionRequest(), arg2 = makeShortVersionRefusal()),
          case(arg1 = makeDevVersionRequest(), arg2 = makeDevVersionRefusal()),
      ) { request, expected ->
          shouldReturnTest(expected) {
              makeReadyFacts().decideRelease(request)
          }
      }

      shouldReturnTest(
          expected = makeLegacyVersionRefusal(),
          options = TestOptions(name = "первый выпуск 1.0.0 — младше старых сборок"),
      ) {
          makeFirstReleaseFacts().decideRelease(makeLegacyVersionRequest())
      }
  })
  ```
  ```kotlin
  // ReleaseRequestSpec.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.standards.fact.FactSource
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class ReleaseRequestSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val source = mockk<FactSource> {
          every { getReleaseHistory() } returns makeReleaseHistory(lastTag = RELEASE_LAST_TAG)
          every { getCheckState(RELEASE_COMMIT) } returns CheckState.SUCCESS
          every { findFileText(RELEASE_NOTES_PATH) } returns RELEASE_NOTES
      }

      shouldReturnTest(expected = makeReadyFacts()) {
          makeReleaseRequest().collectReleaseFacts(source)
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*' --tests '*ReleaseRequestSpec*'` — падает: `Unresolved reference: ReleaseRequest`
- [ ] 3. Минимальный код:
  ```kotlin
  // ReleaseRequest.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.fact.FactSource

  /** Аргументы `task release <версия> --notes-file <файл>`: [notesPath] — файл заметок, абсолютный путь. */
  data class ReleaseRequest(
      val version: String,
      val notesPath: String,
  )

  /** Факты решения [decideRelease]: история `origin/dev`, `check` её последнего коммита, текст заметок. */
  fun ReleaseRequest.collectReleaseFacts(source: FactSource): ReleaseFacts {
      val history = source.getReleaseHistory()
      return ReleaseFacts(
          history = history,
          checkState = source.getCheckState(history.commit),
          notes = source.findFileText(notesPath),
      )
  }
  ```
  ```kotlin
  // ReleaseFacts.kt
  package io.github.nakulov.standards.task.release

  import io.github.nakulov.standards.action.Decision
  import io.github.nakulov.standards.action.GitAction
  import io.github.nakulov.standards.rules.Rules

  private const val ACTIONS_SECTION = "## Что сделать проекту"
  private const val NOTES_HINT = "составьте заметки: скилл /release или шаблон docs/commands/release-notes.md"

  /**
   * Факты `task release`: [history] — история выпуска на `origin/dev`, [checkState] — проверка `check` на её
   * последнем коммите, [notes] — текст файла заметок, `null` — файла нет.
   */
  data class ReleaseFacts(
      val history: ReleaseHistory,
      val checkState: CheckState,
      val notes: String? = null,
  )

  /**
   * Решение `task release`: тег выпуска на последний коммит `origin/dev` с заметками. Отказ: номер не `X.Y.Z`, нет файла
   * заметок или раздела «Что сделать проекту», номер не больше прошлого выпуска (первый — не меньше
   * [ReleaseVersion.FIRST]), тег прошлого выпуска не по формату, изменений нет, `check` не зелёный.
   */
  fun ReleaseFacts.decideRelease(request: ReleaseRequest): Decision {
      val version = parseReleaseVersion(request.version)
          ?.takeIf { parsed -> parsed.devNumber == null }
          ?: return Decision.Refused(text = "${request.version} — не номер выпуска: нужен X.Y.Z, например 1.2.0")
      val refusal = Rules.findFirstRefusal(
          { findNotesRefusal(request) },
          { findOldVersionRefusal(version) },
          { findNothingNewRefusal() },
          { checkState.findRefusal() },
      )
      if (refusal != null) return refusal
      val tag = GitAction.PushReleaseTag(
          tag = version.toTag(),
          commit = history.commit,
          notesFile = request.notesPath,
      )
      return Decision.Proceed(actions = listOf(element = tag))
  }

  private fun ReleaseFacts.findNotesRefusal(request: ReleaseRequest): Decision.Refused? {
      val text = notes ?: return Decision.Refused(text = "нет файла заметок ${request.notesPath} — $NOTES_HINT")
      if (ACTIONS_SECTION in text) return null
      return Decision.Refused(text = "в заметках нет раздела «Что сделать проекту» — $NOTES_HINT")
  }

  private fun ReleaseFacts.findOldVersionRefusal(version: ReleaseVersion): Decision.Refused? {
      val tag = history.lastTag ?: return findFirstVersionRefusal(version)
      val last = parseReleaseTag(tag) ?: return history.createBadTagRefusal()
      if (version > last) return null
      val next = "${last.nextPatch()}, ${last.nextMinor()} или ${last.nextMajor()}"
      return Decision.Refused(text = "$version не больше прошлого выпуска $tag — возьмите $next")
  }

  // Первый выпуск выше старых сборок 1.0.<номер запуска>: иначе task update счёл бы их новее.
  private fun findFirstVersionRefusal(version: ReleaseVersion): Decision.Refused? {
      if (version >= ReleaseVersion.FIRST) return null
      val text = "первый выпуск — не меньше ${ReleaseVersion.FIRST}: в GitHub Packages уже есть сборки 1.0.<N>"
      return Decision.Refused(text = text)
  }

  private fun ReleaseFacts.findNothingNewRefusal(): Decision.Refused? {
      if (history.commits.isNotEmpty()) return null
      return history.createNothingNewRefusal()
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*' --tests '*ReleaseRequestSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 14: форма `<версия> --notes-file` команды
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommand.kt` — аргумент, опция, выбор формы
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommandSpec.kt`, `ReleaseCommandSpecData.kt`

- [ ] 1. Падающий тест:
  `ReleaseCommandSpecData.kt` — в конец; импорт `io.github.nakulov.standards.action.GitAction`:
  ```kotlin
  const val RELEASE_COMMAND_NOTES_PATH = "/work/notes.md"
  const val RELEASE_COMMAND_NOTES = "## Что сделать проекту\n\nНичего\n"
  const val RELEASE_COMMAND_REPORT = "тег v1.2.0 отправлен — публикацию и Release делает workflow «Выпуск»"

  fun makeReleaseArgs(): List<String> {
      return listOf(
          "1.2.0",
          "--notes-file",
          "notes.md",
      )
  }

  fun makeVersionOnlyArgs(): List<String> {
      return listOf(element = "1.2.0")
  }

  fun makeNotesOnlyArgs(): List<String> {
      return listOf("--notes-file", "notes.md")
  }

  fun makeCommandReleaseTag(): GitAction.PushReleaseTag {
      return GitAction.PushReleaseTag(
          tag = "v1.2.0",
          commit = RELEASE_COMMAND_COMMIT,
          notesFile = RELEASE_COMMAND_NOTES_PATH,
      )
  }
  ```
  `ReleaseCommandSpec.kt` — заглушки в моках `source` и `executor`, тест выпуска, случаи формы; импорты `io.github.nakulov.standards.task.release.CheckState`:
  ```kotlin
      val source = mockk<FactSource> {
          every { getReleaseHistory() } returns makeCommandReleaseHistory()
          every { getCheckState(RELEASE_COMMAND_COMMIT) } returns CheckState.SUCCESS
          every { findFileText(RELEASE_COMMAND_NOTES_PATH) } returns RELEASE_COMMAND_NOTES
      }
      val executor = mockk<ActionExecutor> {
          every { perform(makeCommandReleaseTag()) } returns null
      }
  ```
  ```kotlin
      given(name = "выпуск") {
          `when` {
              command.parse(makeReleaseArgs())
              then {
                  verifySequence {
                      component.createWorkspace(any())
                      workspace.getFactSource()
                      source.getReleaseHistory()
                      source.getCheckState(RELEASE_COMMAND_COMMIT)
                      source.findFileText(RELEASE_COMMAND_NOTES_PATH)
                      workspace.getActionExecutor()
                      executor.perform(makeCommandReleaseTag())
                      console.line(RELEASE_COMMAND_REPORT)
                  }
              }
          }
      }
  ```
  В `withGivens` аргументов — два случая:
  ```kotlin
          case(arg1 = makeVersionOnlyArgs()),
          case(arg1 = makeNotesOnlyArgs()),
  ```
- [ ] 2. Запустить `./gradlew :app:test --tests '*ReleaseCommandSpec*'` — падает: случай «выпуск» — `UsageError: Got unexpected extra argument (1.2.0)`
- [ ] 3. Минимальный код: `ReleaseCommand.kt` целиком
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.github.ajalt.clikt.core.Context
  import com.github.ajalt.clikt.core.CoreCliktCommand
  import com.github.ajalt.clikt.core.UsageError
  import com.github.ajalt.clikt.core.requireObject
  import com.github.ajalt.clikt.parameters.arguments.argument
  import com.github.ajalt.clikt.parameters.arguments.optional
  import com.github.ajalt.clikt.parameters.options.flag
  import com.github.ajalt.clikt.parameters.options.option
  import io.github.nakulov.standards.task.graph.TaskComponent
  import io.github.nakulov.standards.task.graph.WorkspaceModule
  import io.github.nakulov.standards.task.release.ReleaseRequest
  import io.github.nakulov.standards.task.release.collectReleaseFacts
  import io.github.nakulov.standards.task.release.decideDraft
  import io.github.nakulov.standards.task.release.decideRelease
  import java.nio.file.Path

  private const val RELEASE_HELP = "--draft | <версия> --notes-file <файл> — черновик выпуска или тег vX.Y.Z с заметками"
  private const val DRAFT_WITH_RELEASE = "--draft — без номера версии и --notes-file"
  private const val NO_FORM = "укажите --draft или <версия> --notes-file <файл>"

  /**
   * `release --draft`: черновик выпуска по истории `origin/dev`; `release <версия> --notes-file <файл>`: тег выпуска с
   * заметками. Файл заметок — от папки `-C`. Смешанная или неполная форма — ошибка Clikt (код 2); решение — в ядре,
   * выполнение — [runDecision].
   */
  class ReleaseCommand(
      private val component: TaskComponent,
      private val console: Console,
  ) : CoreCliktCommand(name = "release") {

      private val directory: Path by requireObject()
      private val isDraft: Boolean by option("--draft", help = "черновик выпуска").flag()
      private val version: String? by argument(name = "<версия>").optional()
      private val notesFile: String? by option(
          "--notes-file",
          metavar = "<файл>",
          help = "заметки выпуска",
      )

      override fun help(context: Context): String {
          return RELEASE_HELP
      }

      override fun run() {
          val request = createRequest()
          val workspace = component.createWorkspace(WorkspaceModule(directory))
          val source = workspace.getFactSource()
          val decision = if (request == null) {
              source.getReleaseHistory()
                  .decideDraft()
          } else {
              request.collectReleaseFacts(source)
                  .decideRelease(request)
          }
          runDecision(
              decision,
              workspace.getActionExecutor(),
              console,
          )
      }

      // Запрос выпуска; форма --draft — null. Смешанная или неполная форма — ошибка Clikt.
      private fun createRequest(): ReleaseRequest? {
          val number = version
          val notes = notesFile
          if (isDraft) {
              if (number != null || notes != null) throw UsageError(message = DRAFT_WITH_RELEASE)
              return null
          }
          if (number == null || notes == null) throw UsageError(message = NO_FORM)
          val notesPath = directory.resolve(notes)
              .toString()
          return ReleaseRequest(version = number, notesPath = notesPath)
      }
  }
  ```
- [ ] 4. Запустить `./gradlew :app:test --tests '*ReleaseCommandSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 15: документ — форма выпуска
- Изменить: `docs/commands/release.md` — строка использования, «Когда звать», «Что проверяет», «Отказы», «Сбои»

Тест: не применим — документ без логики; проверки языка не применимы.

- [ ] 1. Правки `docs/commands/release.md`:
  Блок использования:
  ````markdown
  ```
  task release --draft
  task release <версия> --notes-file <файл>
  ```
  ````
  В «Когда звать» — после списка черновика:
  ```markdown
  `task release <версия> --notes-file <файл>` — выпуск: её зовёт скилл `/release`, когда заметки готовы. Файл — от папки `-C`.

  Что делает:
  - те же факты, что у черновика: свежие теги, прошлый выпуск, последний коммит `origin/dev`;
  - ставит на последний коммит `origin/dev` аннотированный тег `v<версия>`, текст — файл заметок как есть: строки `## …` не вырезаются;
  - отправляет тег в `origin`: он запускает workflow «Выпуск». Не отправился — локальный тег удаляется, повтор команды безопасен;
  - печатает «тег v<версия> отправлен — публикацию и Release делает workflow «Выпуск»».
  ```
  «Что проверяет» — заменить список:
  ```markdown
  1. Форма — `--draft` без аргументов или `<версия> --notes-file <файл>`. Иначе сбой (код 2).
  2. Выпуск: номер — `X.Y.Z`. Иначе отказ.
  3. Выпуск: файл заметок есть, в нём раздел `## Что сделать проекту`. Иначе отказ.
  4. Тег прошлого выпуска — `vX.Y.Z`. Иначе отказ.
  5. Выпуск: номер больше прошлого выпуска; первый выпуск — не меньше `1.1.0`. Иначе отказ.
  6. После прошлого выпуска в `origin/dev` есть коммиты. Иначе отказ.
  7. Выпуск: последний запуск проверки `check` на последнем коммите `origin/dev` прошёл. Иначе отказ.
  ```
  «Отказы» — строки в таблицу:
  ```markdown
  | `<версия> — не номер выпуска: нужен X.Y.Z, например 1.2.0` | номер с суффиксом или неполный | номер по критериям уровня |
  | `нет файла заметок <файл> — составьте заметки: скилл /release или шаблон docs/commands/release-notes.md` | путь неверный | путь от папки `-C` |
  | `в заметках нет раздела «Что сделать проекту» — составьте заметки: …` | заметки не по шаблону | раздел обязателен, пусто — «Ничего» |
  | `<версия> не больше прошлого выпуска <тег> — возьмите <patch>, <minor> или <major>` | номер уже занят или младше | номер по уровню |
  | `первый выпуск — не меньше 1.1.0: в GitHub Packages уже есть сборки 1.0.<N>` | первый выпуск младше старых сборок | `1.1.0` или выше |
  | `проверка check на последнем коммите origin/dev ещё идёт — дождитесь и повторите` | `check` не закончился | дождаться |
  | `проверка check на последнем коммите origin/dev не прошла — почините dev` | `check` упал | починить `dev` |
  | `проверка check на последнем коммите origin/dev не запускалась — запустите workflow «Проверка» на dev` | запуска нет | запустить «Проверка» вручную |
  ```
  «Сбои» — заменить первую строку таблицы и добавить:
  ```markdown
  | `--draft — без номера версии и --notes-file` | смешаны формы | одна форма |
  | `укажите --draft или <версия> --notes-file <файл>` | форма неполная | полная форма |
  | `git push: …` | нет прав на теги или сети; локальный тег удалён | проверить доступ, повторить |
  | `gh: …` | нет доступа к GitHub API | `gh auth status`, повторить |
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 3. Коммит

### Приёмка
- [ ] `task release <версия> --notes-file` ставит и отправляет тег — `ReleaseCommandSpec`, `ReleaseFactsSpec`
- [ ] Крайние случаи: каждый отказ из «Что проверяет» — случай `ReleaseFactsSpec`; неполная форма — код 2
- [ ] Полный набор тестов зелёный — `./gradlew check`
- [ ] Документация: `docs/commands/release.md`

## PR 8: выпуск проходит от /release до GitHub Release
**Объём:**
- `.github/workflows/release.yml` — публикация по тегу;
- `docs/commands/release-notes.md` — шаблон;
- `docs/commands/release.md` — процесс;
- `skills/release/SKILL.md` — скилл;
- `docs/workflow.md` — раздел.

≈ 5 файлов.

### Задача 16: шаблон заметок и процесс в `release.md`
- Создать: `docs/commands/release-notes.md`
- Изменить: `docs/commands/release.md` — разделы «Процесс выпуска», «Уровень версии», «Общее и проектное» после «Когда звать»

Тест: не применим — документы без логики; проверки языка не применимы.

- [ ] 1. `docs/commands/release-notes.md`:
  ````markdown
  # Шаблон заметок выпуска

  Заметки — текст тега `vX.Y.Z` и GitHub Release. Составляет скилл `/release` по черновику `task release --draft`, пользователь правит. Строки — заголовки PR из черновика как есть, с `(#PR)`; номера задач не пишутся. Пустой раздел удаляется — кроме «Что сделать проекту»: он есть всегда, `task release` без него отказывает.

  ```markdown
  ## Что сделать проекту
  - <что проект правит при обновлении и как> (#PR)
  <!-- правок нет — одна строка «Ничего» -->

  ## Новое
  - <заголовок PR> (#PR)

  ## Исправлено
  - <заголовок PR> (#PR)

  ## Затронуто
  - <часть> — есть изменения
  - <часть> — без изменений
  ```

  - «Что сделать проекту» — изменения уровня major (критерии — [release.md](release.md#уровень-версии)): что сломается без правки и что поправить.
  - «Новое» — minor, «Исправлено» — patch.
  - «Затронуто» — все части проекта: с изменениями и без. Часть — папка верхнего уровня или модуль сборки из черновика, названная по смыслу; состав частей — проектный, его подтверждает пользователь.
  ````
  `docs/commands/release.md` — после «Когда звать»:
  ```markdown
  ## Процесс выпуска

  Два канала:
  - сборка `dev` — каждое слияние в `dev`: номер `<patch+1 после последнего тега>-dev.<число коммитов dev>`, до первого тега — `1.1.0-dev.<N>`; её получают этот репозиторий и пилот через `task update`;
  - выпуск — тег `vX.Y.Z`, когда изменения готовы для всех проектов; первый выпуск — `v1.1.0`, старше старых сборок `1.0.<N>`.

  Локальная сборка — `0.0.0-SNAPSHOT`, младше любой опубликованной.

  Шаги выпуска:
  1. `/release` — скилл зовёт `task release --draft`, составляет заметки по [шаблону](release-notes.md) и предлагает уровень по критериям ниже; ты правишь заметки и подтверждаешь номер.
  2. `task release <версия> --notes-file <файл>` — проверки и тег с заметками в `origin`.
  3. Workflow «Выпуск» (`.github/workflows/release.yml`) по тегу: тег на коммите `dev` → публикация версии → GitHub Release с текстом тега.

  Тег после отправки не исправить без удаления: опечатку в заметках правят в Release, текст тега остаётся прежним.

  ## Уровень версии

  Уровень решает пользователь при выпуске; скилл предлагает по критериям.

  - **major** — проекту при обновлении нужна своя правка: правило detekt по умолчанию валит `check` на существующем коде; команда `task` удалена или переименована; `task setup` меняет ruleset так, что старые PR не сливаются.
  - **minor** — новое без поломок: команда `task`, скилл, раздел банка.
  - **patch** — исправления: опечатка в скилле, ошибка `task`, ссылка.

  ## Общее и проектное

  Договор workflow выпуска — общая часть для всех проектов, проектная — своя у каждого:
  - общая: тег `vX.Y.Z` только на коммите `dev`, номер — из тега, заметки — текст тега, Release — только после успешной публикации; проект их не переопределяет;
  - проектная: получает `VERSION` (номер без `v`), собирает, проверяет и публикует только с ним; номер из своих файлов не читает и не пишет;
  - упала проектная часть — Release нет.

  В `release.yml` этого репозитория шаги отмечены комментариями «Общее» и «Проектное».
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 3. Коммит

### Задача 17: workflow `release.yml`
- Создать: `.github/workflows/release.yml`

Тест: не применим — YAML без кода Kotlin. Проверка — первый выпуск («После завершения»).

- [ ] 1. `.github/workflows/release.yml`:
  ```yaml
  # Выпуск по тегу vX.Y.Z: тег ставит task release, в его тексте — заметки выпуска. Шаги «Общее» — для всех проектов,
  # «Проектное» — свои у каждого; договор — docs/commands/release.md, «Общее и проектное». Тесты не запускаются:
  # task release проверил check на этом коммите.
  name: Выпуск

  on:
    push:
      tags: ["v*"]

  permissions:
    contents: write
    packages: write

  jobs:
    release:
      runs-on: ubuntu-latest
      env:
        TAG: ${{ github.ref_name }}
      steps:
        - uses: actions/checkout@v4
          with:
            fetch-depth: 0
        # Общее: выпуск — только с коммита dev; номер — из тега.
        - name: Тег на коммите dev
          run: |
            git fetch --quiet origin dev
            git merge-base --is-ancestor "$GITHUB_SHA" origin/dev
            echo "VERSION=${TAG#v}" >> "$GITHUB_ENV"
        # Общее: заметки — текст аннотированного тега; checkout мог сделать тег лёгким — забираем заново.
        - name: Заметки из тега
          run: |
            git fetch --quiet --force origin "refs/tags/$TAG:refs/tags/$TAG"
            test "$(git cat-file -t "$TAG")" = tag
            git tag --list --format='%(contents)' "$TAG" > "$RUNNER_TEMP/notes.md"
            test -s "$RUNNER_TEMP/notes.md"
        - uses: actions/setup-java@v4
          with:
            distribution: corretto
            java-version: "21"
        - uses: gradle/actions/setup-gradle@v4
        # Проектное: сборка и публикация только с VERSION.
        - name: Публикация task
          env:
            GPR_USER: ${{ github.actor }}
            GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
          run: >-
            ./gradlew :app:publishTaskPublicationToGitHubPackagesRepository
            -Ptask.version="$VERSION" -Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"
        - name: Публикация standards.kotlin
          env:
            GPR_USER: ${{ github.actor }}
            GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
          run: >-
            ./gradlew -p gradle-plugin publishAllPublicationsToGitHubPackagesRepository
            -Pversion="$VERSION" -Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"
        # Общее: Release — только после успешной публикации.
        - name: Release
          env:
            GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          run: gh release create "$TAG" --verify-tag --title "$TAG" --notes-file "$RUNNER_TEMP/notes.md"
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`
- [ ] 3. Коммит

### Задача 18: скилл `/release` и раздел в `docs/workflow.md`
- Создать: `skills/release/SKILL.md`
- Изменить: `docs/workflow.md:11` — раздел «Выпуск» после «Цикл работы»

Тест: не применим — текст скилла. Проверка формата — `FindWorkflowErrorsSpec` в `:repo-checks`: скилл упомянут в `docs/workflow.md`.

- [ ] 1. `skills/release/SKILL.md`:
  ```markdown
  ---
  name: release
  description: Выпуск стандарта — заметки по изменениям после прошлого выпуска, уровень версии и тег vX.Y.Z. Используй, когда пользователь хочет выпустить версию, подготовить выпуск или заметки выпуска.
  ---

  # Выпуск

  Механику делает `task release`, суждение — ты: заметки, уровень, части. Банк — строка BANK-5 оглавления `<корень плагина>/docs/README.md`: прочитай `docs/commands/release.md` целиком (процесс, уровень версии) и шаблон `docs/commands/release-notes.md`.

  ## Шаги

  1. `task release --draft` — покажи ответ команды. Отказ — передай текст отказа и остановись.
  2. Составь заметки по шаблону в файл временной папки сессии `release-notes-<номер>.md` — не в `plans/` и не в репозиторий:
     - каждая строка черновика — в один раздел: «Что сделать проекту», «Новое» или «Исправлено» по критериям уровня из `release.md`; заголовок PR — как есть, с `(#PR)`;
     - в «Что сделать проекту» — что сломается у проекта без правки и что поправить; правок нет — «Ничего»;
     - «Затронуто» — части проекта по папкам и модулям из черновика: с изменениями и без; назови часть по смыслу (папка `scripts/` — программа `task`);
     - сомневаешься, куда строка, — открой PR: `gh pr view <номер>`.
  3. Предложи уровень и номер: есть строки в «Что сделать проекту» — major; иначе есть «Новое» — minor; иначе — patch. Номер — из строки «следующий» черновика; первый выпуск — его номер из черновика.
  4. Покажи заметки и номер; major — предупреди отдельной строкой: проектам при обновлении нужна правка. Спроси инструментом: «Выпуск <номер> — что дальше?» — «Выпустить» / «Поправить заметки» / «Другой номер». Правки — в файл, затем снова вопрос.
  5. «Выпустить» — `task release <номер> --notes-file <файл>`, покажи ответ команды. Отказ — передай текст и что делать из `release.md`, не обходи проверку.
  6. Итог: тег отправлен; публикацию и Release делает workflow «Выпуск» — ссылка на Release появится в `https://github.com/<владелец>/<репозиторий>/releases` после публикации.

  ## Правила

  - Номер и уровень решает пользователь: ты предлагаешь с причиной.
  - Текст заметок — для людей проектов: что изменилось для них, без внутренних деталей.
  - Тег не исправить без удаления — заметки утверждаются до `task release`.
  ```
  `docs/workflow.md` — после раздела «Цикл работы»:
  ```markdown
  ## Выпуск

  Каждое слияние в `dev` публикует сборку `dev` — её ставит `task update` этому репозиторию и пилоту. Выпуск — когда изменения готовы для всех проектов: `/release` — заметки по изменениям после прошлого выпуска, уровень версии и тег `vX.Y.Z`; публикацию и GitHub Release делает workflow. Ты: правишь заметки и подтверждаешь номер. Подробнее — [docs/commands/release.md](commands/release.md).
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL` (`FindWorkflowErrorsSpec`: `/release` упомянут, скилл есть)
- [ ] 3. Коммит

### Приёмка
- [ ] Выпуск от `/release` до Release описан и собран: скилл, документ, workflow
- [ ] Крайние случаи: тег не на `dev` — workflow падает до публикации; лёгкий тег — падает до публикации; публикация упала — Release нет
- [ ] Полный набор тестов зелёный — `./gradlew check`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам
- [ ] Документация: `docs/commands/release.md`, `docs/commands/release-notes.md`, `docs/workflow.md`

## Открыто
- нет

## После завершения
- После слияния PR 1 — комментарий в #9 и #23: первый выпуск — `v1.1.0` вместо `v1.0.0`; причина — сборки `1.0.1`…`1.0.36` в GitHub Packages.
- Ручная проверка — первый выпуск:
  1. `/release`: черновик — «выпусков нет — первый выпуск: 1.1.0» и вся история; заметки составлены.
  2. «Выпустить»: `task release 1.1.0 --notes-file <файл>` → «тег v1.1.0 отправлен».
  3. Workflow «Выпуск» зелёный.
  4. В GitHub Packages есть `task` `1.1.0` и `standards.kotlin` `1.1.0`.
  5. Release `v1.1.0` с текстом заметок, разделы `##` на месте.
- Сборка `dev` после выпуска: следующее слияние публикует `1.1.1-dev.<N>`, а `task update` ставит её поверх `1.1.0`.

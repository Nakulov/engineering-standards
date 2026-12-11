# Проект выпускает версии по тегу

**Цель:** `task release` работает в любом проекте: первый выпуск считается от `0.0.0`, без `.github/workflows/release.yml` в `origin/dev` команда отказывает, а договор и образец workflow выпуска описаны в документах.
**Архитектура:** договор и образец без общего кода: проект пишет свой `release.yml` по разделу «Общее и проектное» `docs/commands/release.md`, как CI `check` по README «Подключение». Ядро `task release` теряет особый случай `1.1.0` и получает факт `hasWorkflow` в `ReleaseHistory`. Факт собирает адаптер git с последнего коммита `origin/dev`.
**Стек:** Kotlin, модули `:core` / `:adapters` / `:app` (`scripts/ARCHITECTURE.md`), Kotest + KotestKit 2.3.0, mockk, detekt.

---

## Ограничения
- Не трогать: `.github/workflows/release.yml` — источник образца, договору уже соответствует.
- Не трогать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommand.kt` — отказ в код 1 переводит общий `runDecision`.
- Не трогать: репозитории KotestKit и ui-design-system — их перевод на договор идёт отдельными задачами (KotestKit #73, #24).
- Без `@Suppress` (KT-DOC-7); пороги покрытия (`:core` — 100, `:adapters` — 98, `:app` — 82) не снижаются (KT-TEST-7).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: первый выпуск проекта от `0.0.0` вместо порога `1.1.0`; отказ `task release` (черновик и выпуск) без `.github/workflows/release.yml` на последнем коммите `origin/dev`; договор «Общее и проектное» с образцом `release.yml` и списком «против договора»; шаг 6 «Выпуск» в README «Подключение».
- Какую проблему решает, что даёт: сейчас `/release` в проекте без `release.yml` ставит тег, который ничего не выпускает, а новый проект не может выпустить `1.0.0`. После задачи тег без workflow не ставится, а проект знает, какой `release.yml` написать.
- Как встраивается: факт `hasWorkflow` собирает `GitFacts.getReleaseHistory` через `GitTags.hasFile`. Проверку workflow ядро делает первой в черновике и первой после формы номера в выпуске.
- Критерии цели:
  - `task release --draft` без `.github/workflows/release.yml` в `origin/dev` — отказ «в origin/dev нет .github/workflows/release.yml — тегу нечего запускать: образец — README «Подключение», шаг «Выпуск»» (код 1); так же отвечает и `task release <версия> --notes-file <файл>`;
  - без тега черновик печатает «выпусков нет» и `следующий: patch 0.0.1, minor 0.1.0, major 1.0.0`; выпуск `1.0.0` и `0.0.1` ставит тег, `0.0.0` — отказ «выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0»;
  - отказа «первый выпуск — не меньше 1.1.0» и `ReleaseVersion.FIRST` больше нет;
  - в `docs/commands/release.md` раздел «Общее и проектное» содержит точки расширения проекта, список «против договора» и образец `release.yml`; README «Подключение» — шесть шагов, шестой «Выпуск» ссылается на образец;
  - `./gradlew check` — `BUILD SUCCESSFUL`.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt` — история выпуска, черновик, общие отказы;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt` — решение выпуска, `findFirstVersionRefusal:59`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt:27-32` — `FIRST`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt` — git-запросы выпуска;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:85-93` — `getReleaseHistory`;
  - `docs/commands/release.md`, `README.md:44`, `README.md:90-93` — документы.
- Паттерны: общие отказы истории — `internal fun ReleaseHistory.createNothingNewRefusal()` (`ReleaseHistory.kt:34`); проверка в решении выпуска — `private fun ReleaseFacts.findNothingNewRefusal()` (`ReleaseFacts.kt:65`); порядок отказов — `Rules.findFirstRefusal` (`Rules.kt:23`); запрос git со строками — `command.readLines(args)` (`GitTags.kt:42`).
- Зависимости: `GitCommand.readLines` — непустые строки вывода, код не 0 — `TaskError.Failure` (`GitCommand.kt:20-32`). Проверено на груминге: `git ls-tree --name-only <commit> -- <path>` печатает путь, если файл есть, и ничего, если нет; код в обоих случаях 0.

## Структура файлов
Первый выпуск от `0.0.0`:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt:27` — `FIRST` → `NONE` (`0.0.0`, «выпусков нет»)
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpec.kt:37,39`, `ReleaseVersionSpecData.kt` — `FIRST` → `makeFirstReleaseVersion()`, случай «`OLDEST` младше `NONE`»
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt:44` — черновик без тега от `NONE`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpecData.kt:65` — ожидаемый черновик без тега
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt:50-63` — выпуск без тега больше `NONE`, отказ «выпусков нет — возьмите …»
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpec.kt:68`, `ReleaseFactsSpecData.kt:25,83,124` — случаи `1.0.0`, `0.0.1`, `0.0.0` без тега
- Изменить: `docs/commands/release.md:15,37,70,85` — первый выпуск

Отказ черновика без `release.yml`:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt` — `hasFile(commit, path): Boolean`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpec.kt`, `GitTagsSpecData.kt` — есть / нет / сбой git; `hasWorkflow` в `makeTagHistory`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt:12,23` — поле `hasWorkflow`, `WORKFLOW_PATH`, `createNoWorkflowRefusal()`, проверка первой в `decideDraft`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpec.kt`, `ReleaseHistorySpecData.kt` — нет workflow, порядок
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:85` — `hasWorkflow` по коммиту `origin/dev`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt:161-183` — заглушка и порядок `hasFile`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpecData.kt:29` — новое поле конструктора, история через приватный `makeHistory(lastTag, hasWorkflow)`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommandSpecData.kt:12` — новое поле конструктора

Отказ выпуска без `release.yml`, договор и образец:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt:29` — проверка workflow после формы номера
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpec.kt`, `ReleaseFactsSpecData.kt` — нет workflow, порядок
- Изменить: `docs/commands/release.md` — договор, образец, проверки, отказ
- Изменить: `README.md:44,93` — шесть шагов, шаг 6 «Выпуск»
- Изменить: `skills/release/SKILL.md:18` — номер первого выпуска из строки «следующий» черновика
- Изменить: `.github/actions/dev-version/dev-version.sh:3` — комментарий без `ReleaseVersion.FIRST`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — «договор и образец, без общего кода».
- Подход и архитектура: проект пишет свой `release.yml` по договору; `task release` проверяет только наличие файла, а не соответствие договору; первый выпуск — без особого случая, прошлым выпуском считается `0.0.0`.
- Решения:
  - `ReleaseVersion.NONE = 0.0.0` вместо `FIRST`. `OLDEST` (`0.0.0-dev.0`) не подходит: он младше выпуска `0.0.0`, и номер `0.0.0` прошёл бы проверку;
  - `hasWorkflow: Boolean` без значения по умолчанию, перед `lastTag` (KT-CLASS-7). Умолчание `true` спрятало бы забытый адаптер;
  - `WORKFLOW_PATH` — в `companion object` `ReleaseHistory` (KT-CLASS-2): его читают ядро (текст отказа) и адаптер (запрос git);
  - `GitTags.hasFile(commit, path)` — общий запрос; путь передаёт `GitFacts`;
  - факт берётся с хеша `commit` — того же коммита `origin/dev`, на который встанет тег;
  - отказ «нет workflow» — общий `createNoWorkflowRefusal()` по образцу `createNothingNewRefusal`;
  - порядок: черновик — workflow → изменения → формат тега → заметки; выпуск — форма номера → workflow → заметки → номер → изменения → `check`;
  - `findFirstVersionRefusal` уходит, вместо него `findNoReleaseRefusal` — отказ для номера не больше `NONE` с подсказкой номеров от `0.0.0`.
- Как вписывается в систему: `ReleaseCommand` и `runDecision` не меняются, отказ — код 1, как у остальных отказов.
- Обратная совместимость: не нужна — у этого репозитория есть `release.yml` и тег `v1.1.0`, черновик и выпуск здесь работают как раньше.
- Запасной: нет — подход согласован на груминге, его варианты отклонены.
- Отклонено:
  - composite actions `release-start` / `release-finish` — ссылка по версии требует выпуска стандарта и ручного подъёма в каждом проекте; проблему «тег без выпуска» не решает;
  - один переиспользуемый workflow с входами — только Gradle, ui-design-system (Python+Node, `deploy-pages`) не помещается;
  - копия шаблона через `task setup` — шаг-заглушка падает на первом теге, файл получают и проекты без публикаций;
  - порог первого выпуска в настройке проекта — настройка без пользователей;
  - только договор в README — тег без выпуска остаётся;
  - разбор yaml на соответствие договору — договор о поведении шагов, не о тексте;
  - случай «нет workflow → код 1» в `ReleaseCommandSpec` — изменено при плане, согласовано с пользователем на этапе 2: код 1 даёт общий `runDecision`, а случай вывел бы блок PR 2 за лимит в 10 файлов.

## Технические детали
- Структуры данных и изменения: `ReleaseHistory(commit, commits, hasWorkflow, lastTag = null)`; `ReleaseHistory.WORKFLOW_PATH = ".github/workflows/release.yml"`; `ReleaseVersion.NONE = ReleaseVersion(0, 0, 0)`.
- Параметры и форматы:
  - запрос git — `git ls-tree --name-only <commit> -- .github/workflows/release.yml`;
  - отказ — `в origin/dev нет .github/workflows/release.yml — тегу нечего запускать: образец — README «Подключение», шаг «Выпуск»`;
  - черновик без тега — строки `выпусков нет` и `следующий: patch 0.0.1, minor 0.1.0, major 1.0.0`;
  - выпуск `0.0.0` без тега — `выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0`.
- Поток обработки: `GitFacts.getReleaseHistory` — `fetch` → `findLastTag` → `resolveCommit` → `findCommitsSince` → `hasFile(commit, WORKFLOW_PATH)`. Сбой `ls-tree` — `TaskError.Failure` «git ls-tree: …», код 2, как у остальных запросов git.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: первый выпуск проекта считается от 0.0.0
  - [x] Задача 1: `ReleaseVersion.NONE`
  - [x] Задача 2: черновик без тега — номера от `0.0.0`
  - [x] Задача 3: выпуск без тега — номер больше `0.0.0`, `FIRST` удалён
  - [x] Задача 4: `release.md` — первый выпуск
  - [ ] Приёмка
- PR 2: черновик отказывает без release.yml в origin/dev
  - [ ] Задача 5: `GitTags.hasFile`
  - [ ] Задача 6: факт `hasWorkflow` в истории выпуска
  - [ ] Задача 7: черновик отказывает без workflow
  - [ ] Приёмка
- PR 3: выпуск отказывает без release.yml с образцом в документах
  - [ ] Задача 8: отказ выпуска без workflow
  - [ ] Задача 9: договор и образец в `release.md`, шаг 6 в README, номер первого выпуска в `/release`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- после слияния в `dev` и `task update` — `task release --draft` здесь печатает прошлый выпуск, как раньше;
- `task release --draft` в ui-design-system — отказ про `.github/workflows/release.yml`.

## PR 1: первый выпуск проекта считается от 0.0.0
**Объём:** `ReleaseVersion`, `ReleaseHistory`, `ReleaseFacts` и их спеки с данными, `docs/commands/release.md`; ≈ 9 файлов

### Задача 1: `ReleaseVersion.NONE` — прошлый выпуск, когда выпусков нет
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt:34` — добавить `NONE` (`FIRST` пока остаётся: его ещё читают `ReleaseHistory` и `ReleaseFacts`)
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpec.kt:34-46` — `FIRST` → `makeFirstReleaseVersion()`, случай `OLDEST < NONE`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseVersionSpecData.kt` — `makeFirstReleaseVersion()`

- [x] 1. Тест: в `ReleaseVersionSpecData.kt` после `makeFirstDevVersion()` добавить
  ```kotlin
  fun makeFirstReleaseVersion(): ReleaseVersion {
      return ReleaseVersion(
          major = 1,
          minor = 1,
          patch = 0,
      )
  }
  ```
  в `ReleaseVersionSpec.kt` набор «младше» заменить на
  ```kotlin
      withGivens(
          nameFn = { case -> "${case.arg1} младше ${case.arg2}" },
          case(arg1 = makeLegacyVersion(), arg2 = makeFirstDevVersion()),
          case(arg1 = makeFirstDevVersion(), arg2 = makeFirstReleaseVersion()),
          case(arg1 = makeNinthDevVersion(), arg2 = makeTenthDevVersion()),
          case(arg1 = makeFirstReleaseVersion(), arg2 = makeNinthDevVersion()),
          case(arg1 = makeReleaseVersion(), arg2 = makeMinorTenVersion()),
          case(arg1 = ReleaseVersion.OLDEST, arg2 = makeLegacyVersion()),
          case(arg1 = ReleaseVersion.OLDEST, arg2 = ReleaseVersion.NONE),
      ) { older, newer ->
          shouldReturnTest(expected = true) {
              older < newer
          }
      }
  ```
- [x] 2. Минимальный код: в `ReleaseVersion.kt` в `companion object` после `OLDEST`
  ```kotlin
          /** Прошлый выпуск, когда выпусков нет: номера первого выпуска считаются от него. */
          val NONE = ReleaseVersion(
              major = 0,
              minor = 0,
              patch = 0,
          )
  ```
- [x] 3. Запустить `./gradlew :core:test --tests '*ReleaseVersionSpec*'` — `BUILD SUCCESSFUL`
- [x] 4. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 5. Коммит — тест и код вместе

### Задача 2: черновик без тега — номера следующего от `0.0.0`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt:43-51` — `findVersionNotes` от `NONE`, строки — общей `createNextNotes`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpecData.kt:65-74` — `makeFirstDraft`

- [x] 1. Падающий тест: в `ReleaseHistorySpecData.kt` заменить `makeFirstDraft`
  ```kotlin
  fun makeFirstDraft(): Decision.Proceed {
      return Decision.Proceed(
          actions = emptyList(),
          notes = listOf(
              "выпусков нет",
              "следующий: patch 0.0.1, minor 0.1.0, major 1.0.0",
              HISTORY_FEATURE_NOTE,
              HISTORY_FIX_NOTE,
          ),
      )
  }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — падает в случае «черновик: выпусков не было»: `expected:<Proceed(actions=[], notes=[выпусков нет, следующий: patch 0.0.1, …])> but was:<Proceed(actions=[], notes=[выпусков нет — первый выпуск: 1.1.0, …])>`
- [x] 3. Минимальный код: в `ReleaseHistory.kt` заменить `findVersionNotes` с комментарием над ним
  ```kotlin
  // Тега нет — прошлый выпуск NONE; тег не по формату — null.
  private fun ReleaseHistory.findVersionNotes(): List<String>? {
      val tag = lastTag ?: return createNextNotes(heading = "выпусков нет", last = ReleaseVersion.NONE)
      val last = parseReleaseTag(tag) ?: return null
      return createNextNotes(heading = "прошлый выпуск: $tag", last = last)
  }

  private fun createNextNotes(heading: String, last: ReleaseVersion): List<String> {
      return listOf(
          heading,
          "следующий: patch ${last.nextPatch()}, minor ${last.nextMinor()}, major ${last.nextMajor()}",
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: выпуск без тега — номер больше `0.0.0`, `FIRST` удалён
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt:20-63` — KDoc, `findOldVersionRefusal`, `findNoReleaseRefusal` вместо `findFirstVersionRefusal`, общий `createOldVersionRefusal`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseVersion.kt:27-32` — удалить `FIRST`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpec.kt:68-73` — набор «первый выпуск» вместо теста `1.0.0`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpecData.kt` — запросы и ожидания `1.0.0`, `0.0.1`, `0.0.0`

- [x] 1. Падающий тест: в `ReleaseFactsSpecData.kt` удалить `makeLegacyVersionRequest` и `makeLegacyVersionRefusal`; `makeReleaseTagProceed` заменить и добавить функции
  ```kotlin
  fun makeFirstMajorRequest(): ReleaseRequest {
      return ReleaseRequest(version = "1.0.0", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeFirstPatchRequest(): ReleaseRequest {
      return ReleaseRequest(version = "0.0.1", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeZeroVersionRequest(): ReleaseRequest {
      return ReleaseRequest(version = "0.0.0", notesPath = RELEASE_NOTES_PATH)
  }

  fun makeReleaseTagProceed(): Decision.Proceed {
      return makeTagProceed(tag = "v1.2.0")
  }

  fun makeFirstMajorProceed(): Decision.Proceed {
      return makeTagProceed(tag = "v1.0.0")
  }

  fun makeFirstPatchProceed(): Decision.Proceed {
      return makeTagProceed(tag = "v0.0.1")
  }

  fun makeZeroVersionRefusal(): Decision.Refused {
      return Decision.Refused(text = "выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0")
  }

  private fun makeTagProceed(tag: String): Decision.Proceed {
      val action = GitAction.PushReleaseTag(
          tag = tag,
          commit = RELEASE_COMMIT,
          notesFile = RELEASE_NOTES_PATH,
      )
      return Decision.Proceed(actions = listOf(element = action))
  }
  ```
  (`makeTagProceed` — в конце файла, рядом с `makeFacts`). В `ReleaseFactsSpec.kt` последний `shouldReturnTest` (строки 68-73) заменить и убрать ставший лишним импорт `io.github.nakulov.kotestkit.TestOptions`:
  ```kotlin
      withGivens(
          nameFn = { case -> "первый выпуск: ${case.arg1.version}" },
          case(arg1 = makeFirstMajorRequest(), arg2 = makeFirstMajorProceed()),
          case(arg1 = makeFirstPatchRequest(), arg2 = makeFirstPatchProceed()),
          case(arg1 = makeZeroVersionRequest(), arg2 = makeZeroVersionRefusal()),
      ) { request, expected ->
          shouldReturnTest(expected) {
              makeFirstReleaseFacts().decideRelease(request)
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*'` — падают три случая:
  - «первый выпуск: 1.0.0» и «первый выпуск: 0.0.1» — `expected:<Proceed(actions=[PushReleaseTag(tag=v1.0.0, …)])> but was:<Refused(text=первый выпуск — не меньше 1.1.0: …)>`;
  - «первый выпуск: 0.0.0» — `expected:<Refused(text=выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0)> but was:<Refused(text=первый выпуск — не меньше 1.1.0: …)>`.
- [x] 3. Минимальный код: в `ReleaseFacts.kt` KDoc `decideRelease` и функции от `findOldVersionRefusal` до `findFirstVersionRefusal` включительно заменить
  ```kotlin
  /**
   * Решение `task release`: тег выпуска на последний коммит `origin/dev` с заметками. Отказ: номер не `X.Y.Z`, нет файла
   * заметок или раздела «Что сделать проекту», номер не больше прошлого выпуска (выпусков нет — не больше
   * [ReleaseVersion.NONE]), тег прошлого выпуска не по формату, изменений нет, `check` не зелёный.
   */
  ```
  ```kotlin
  private fun ReleaseFacts.findOldVersionRefusal(version: ReleaseVersion): Decision.Refused? {
      val tag = history.lastTag ?: return findNoReleaseRefusal(version)
      val last = parseReleaseTag(tag) ?: return history.createBadTagRefusal()
      if (version > last) return null
      return createOldVersionRefusal(text = "$version не больше прошлого выпуска $tag", last = last)
  }

  // Выпусков нет — прошлым считается NONE: подходит любой X.Y.Z старше 0.0.0.
  private fun findNoReleaseRefusal(version: ReleaseVersion): Decision.Refused? {
      if (version > ReleaseVersion.NONE) return null
      return createOldVersionRefusal(text = "выпусков нет", last = ReleaseVersion.NONE)
  }

  private fun createOldVersionRefusal(text: String, last: ReleaseVersion): Decision.Refused {
      val next = "${last.nextPatch()}, ${last.nextMinor()} или ${last.nextMajor()}"
      return Decision.Refused(text = "$text — возьмите $next")
  }
  ```
  В `ReleaseVersion.kt` удалить `FIRST` вместе с его KDoc (строки 27-32).
- [x] 4. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*'` — `BUILD SUCCESSFUL` (случай «прошлый выпуск v1.2.0» с прежним текстом проверяет общий `createOldVersionRefusal`)
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 4: `release.md` — первый выпуск от `0.0.0`
- Изменить: `docs/commands/release.md:15,37,70,85`

Тест: не применим — текст документа, логики нет; проверки языка тоже не применимы.
- [x] 1. Строку 15 заменить:
  ```markdown
  - выпусков не было — печатает «выпусков нет», номера следующего от `0.0.0` (`следующий: patch 0.0.1, minor 0.1.0, major 1.0.0`) и всю историю `origin/dev`;
  ```
- [x] 2. Строку 37 заменить:
  ```markdown
  - выпуск — тег `vX.Y.Z`, когда изменения готовы для всех проектов; первый выпуск проекта — любой номер старше `0.0.0`. У этого репозитория первый выпуск — `v1.1.0`: старше старых сборок `1.0.<N>`.
  ```
- [x] 3. Строку 70 заменить:
  ```markdown
  5. Выпуск: номер больше прошлого выпуска; выпусков нет — больше `0.0.0`. Иначе отказ.
  ```
- [x] 4. Строку таблицы отказов 85 заменить:
  ```markdown
  | `выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0` | выпусков не было, номер — `0.0.0` | номер по уровню |
  ```
- [x] 5. Проверить `grep -n "1.1.0" docs/commands/release.md` — остались только строки 19 (пример черновика), 36 (сборка `dev` этого репозитория) и 37 (первый выпуск этого репозитория)
- [x] 6. Коммит

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: черновик без тега — от `0.0.0`, `1.0.0` без тега ставит тег, `0.0.0` — отказ
- [ ] Крайние случаи обработаны: `0.0.0` без тега, `0.0.1` без тега, тег не по формату при выпуске (прежний случай)
- [ ] Документация: `docs/commands/release.md` — первый выпуск

## PR 2: черновик отказывает без release.yml в origin/dev
**Объём:** `GitTags`, `GitFacts`, `ReleaseHistory` и их спеки с данными, данные `ReleaseFactsSpecData`, `ReleaseCommandSpecData`; ≈ 10 файлов

### Задача 5: `GitTags.hasFile` — есть ли файл в коммите
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/git/GitTags.kt:70` — `hasFile(commit, path)` после `findCommitsSince`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpec.kt:58` — есть / нет / сбой git
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpecData.kt:72` — аргументы и строки `ls-tree`

- [ ] 1. Тест: в `GitTagsSpecData.kt` после `makeTagCommits()` добавить
  ```kotlin
  const val TAGS_WORKFLOW = ".github/workflows/release.yml"
  const val TAGS_LS_TREE_FAILURE = "git ls-tree: fatal: not a tree object"

  fun makeLsTreeArgs(): List<String> {
      return listOf(
          "ls-tree",
          "--name-only",
          TAGS_COMMIT,
          "--",
          TAGS_WORKFLOW,
      )
  }

  fun makeWorkflowLines(): List<String> {
      return listOf(element = TAGS_WORKFLOW)
  }
  ```
  в `GitTagsSpec.kt` после набора «коммиты после тега»
  ```kotlin
      withGivens(
          nameFn = { case -> "файл в коммите: ${case.arg2}" },
          case(arg1 = true, arg2 = makeWorkflowLines()),
          case(arg1 = false, arg2 = emptyList<String>()),
      ) { expected, lines ->
          every { command.readLines(makeLsTreeArgs()) } returns lines
          shouldReturnTest(expected) {
              tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
          }
      }

      given(name = "файл в коммите: сбой git") {
          every { command.readLines(makeLsTreeArgs()) } throws TaskError.Failure(message = TAGS_LS_TREE_FAILURE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = TAGS_LS_TREE_FAILURE) {
              tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
          }
      }
  ```
- [ ] 2. Минимальный код: в `GitTags.kt` после `findCommitsSince`
  ```kotlin
      /** Есть ли [path] в дереве [commit]: `git ls-tree` печатает путь, если файл есть, и ничего, если нет. */
      fun hasFile(commit: String, path: String): Boolean {
          val args = listOf(
              "ls-tree",
              "--name-only",
              commit,
              "--",
              path,
          )
          return command.readLines(args)
              .isNotEmpty()
      }
  ```
- [ ] 3. Запустить `./gradlew :adapters:test --tests '*GitTagsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 4. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 5. Коммит — тест и код вместе

### Задача 6: факт `hasWorkflow` в истории выпуска
Новый код: тест с полем `hasWorkflow` не компилируется без него. Поле конструктора ломает компиляцию всех мест создания `ReleaseHistory` — они меняются одной задачей, иначе `:adapters` и `:app` не собираются. Поведение черновика и выпуска не меняется: во всех данных `hasWorkflow = true`.
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt:8-16` — KDoc, поле `hasWorkflow`, `WORKFLOW_PATH`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpecData.kt` — `hasWorkflow = true`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpecData.kt:29-37,65` — приватный `makeHistory(lastTag, hasWorkflow)`, `hasWorkflow = true`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitFacts.kt:85-93` — `hasWorkflow`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitFactsSpec.kt:16-20,161-183` — заглушка и порядок `hasFile`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/git/GitTagsSpecData.kt:75-81` — `hasWorkflow = true` в `makeTagHistory`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/ReleaseCommandSpecData.kt:12-18` — `hasWorkflow = true`

- [ ] 1. Тест:
  - `ReleaseHistorySpecData.kt` — в `makeTaggedHistory`, `makeEmptyHistory`, `makeBadTagHistory` аргумент `hasWorkflow = true,` после `commits`; `makeFirstHistory` заменить
    ```kotlin
    fun makeFirstHistory(): ReleaseHistory {
        return ReleaseHistory(
            commit = HISTORY_COMMIT,
            commits = makeHistoryCommits(),
            hasWorkflow = true,
        )
    }
    ```
  - `ReleaseFactsSpecData.kt` — `makeReleaseHistory` заменить, приватный `makeHistory` — в конец файла, рядом с `makeFacts`; в `ReleaseHistory(` внутри `makeNothingNewFacts` аргумент `hasWorkflow = true,` после `commits`
    ```kotlin
    fun makeReleaseHistory(lastTag: String?): ReleaseHistory {
        return makeHistory(lastTag, hasWorkflow = true)
    }
    ```
    ```kotlin
    private fun makeHistory(lastTag: String?, hasWorkflow: Boolean): ReleaseHistory {
        return ReleaseHistory(
            commit = RELEASE_COMMIT,
            commits = listOf(
                element = ReleaseCommit(subject = "Команда task release (#410)", paths = listOf(element = "scripts/x.kt")),
            ),
            hasWorkflow = hasWorkflow,
            lastTag = lastTag,
        )
    }
    ```
  - `GitTagsSpecData.kt` — в `makeTagHistory` аргумент `hasWorkflow = true,` после `commits`.
  - `ReleaseCommandSpecData.kt` — в `makeCommandReleaseHistory` аргумент `hasWorkflow = true,` после `commits`.
  - `GitFactsSpec.kt` — импорт `io.github.nakulov.standards.task.git.TAGS_WORKFLOW`; оба теста истории выпуска заменить
    ```kotlin
        shouldReturnTest(expected = makeTagHistory(), options = TestOptions(name = "история выпуска на origin/dev")) {
            every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
            every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
            every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
            every { tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW) } returns true
            git.getReleaseHistory()
        }

        given(name = "история выпуска — после свежих тегов, workflow — на коммите origin/dev") {
            every { tags.findLastTag(TAGS_REF) } returns TAGS_LAST
            every { tags.resolveCommit(TAGS_REF) } returns TAGS_COMMIT
            every { tags.findCommitsSince(TAGS_LAST, TAGS_REF) } returns makeTagCommits()
            every { tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW) } returns true
            `when` {
                git.getReleaseHistory()
                then {
                    verifySequence {
                        tags.fetch()
                        tags.findLastTag(TAGS_REF)
                        tags.resolveCommit(TAGS_REF)
                        tags.findCommitsSince(TAGS_LAST, TAGS_REF)
                        tags.hasFile(TAGS_COMMIT, TAGS_WORKFLOW)
                    }
                }
            }
        }
    ```
- [ ] 2. Минимальный код:
  - `ReleaseHistory.kt` — KDoc и класс заменить
    ```kotlin
    /**
     * История выпуска на `origin/dev`: [commit] — последний коммит, [commits] — коммиты после прошлого выпуска от новых
     * к старым, [hasWorkflow] — на [commit] есть [WORKFLOW_PATH], [lastTag] — тег прошлого выпуска, `null` — выпусков
     * не было.
     */
    data class ReleaseHistory(
        val commit: String,
        val commits: List<ReleaseCommit>,
        val hasWorkflow: Boolean,
        val lastTag: String? = null,
    ) {

        companion object {

            /** Workflow выпуска проекта: его запускает тег; имя — часть договора «Общее и проектное». */
            const val WORKFLOW_PATH = ".github/workflows/release.yml"
        }
    }
    ```
  - `GitFacts.kt` — `getReleaseHistory` заменить
    ```kotlin
        override fun getReleaseHistory(): ReleaseHistory {
            tags.fetch()
            val lastTag = tags.findLastTag(BranchAction.DEV_BASE)
            val commit = tags.resolveCommit(BranchAction.DEV_BASE)
            return ReleaseHistory(
                commit = commit,
                commits = tags.findCommitsSince(lastTag, BranchAction.DEV_BASE),
                hasWorkflow = tags.hasFile(commit, ReleaseHistory.WORKFLOW_PATH),
                lastTag = lastTag,
            )
        }
    ```
- [ ] 3. Запустить `./gradlew :adapters:test --tests '*GitFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 4. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [ ] 5. Коммит — тест и код вместе

### Задача 7: черновик отказывает без workflow
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseHistory.kt:1-28` — константа подсказки, KDoc и первая проверка `decideDraft`, `createNoWorkflowRefusal()`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpec.kt:21` — случаи «нет release.yml», «нет release.yml и изменений»
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseHistorySpecData.kt` — истории без workflow, ожидаемый отказ

- [ ] 1. Падающий тест:
  - `ReleaseHistorySpecData.kt` — после `HISTORY_FIX_NOTE`
    ```kotlin
    const val HISTORY_NO_WORKFLOW = "в origin/dev нет .github/workflows/release.yml — тегу нечего запускать: " +
        "образец — README «Подключение», шаг «Выпуск»"
    ```
    после `makeBadTagHistory` добавить
    ```kotlin
    fun makeNoWorkflowHistory(): ReleaseHistory {
        return ReleaseHistory(
            commit = HISTORY_COMMIT,
            commits = makeHistoryCommits(),
            hasWorkflow = false,
            lastTag = HISTORY_TAG,
        )
    }

    fun makeNoWorkflowEmptyHistory(): ReleaseHistory {
        return ReleaseHistory(
            commit = HISTORY_COMMIT,
            commits = emptyList(),
            hasWorkflow = false,
            lastTag = HISTORY_TAG,
        )
    }

    fun makeNoWorkflowRefusal(): Decision.Refused {
        return Decision.Refused(text = HISTORY_NO_WORKFLOW)
    }
    ```
  - `ReleaseHistorySpec.kt` — в `withGivens` после случая «изменений нет»
    ```kotlin
            case(
                arg1 = "нет release.yml",
                arg2 = makeNoWorkflowHistory(),
                arg3 = makeNoWorkflowRefusal(),
            ),
            case(
                arg1 = "нет release.yml и изменений",
                arg2 = makeNoWorkflowEmptyHistory(),
                arg3 = makeNoWorkflowRefusal(),
            ),
    ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — падают два случая:
  - «черновик: нет release.yml» — `expected:<Refused(text=в origin/dev нет .github/workflows/release.yml — …)> but was:<Proceed(actions=[], notes=[прошлый выпуск: v1.1.0, …])>`;
  - «черновик: нет release.yml и изменений» — `… but was:<Refused(text=в origin/dev нет изменений после v1.1.0 — выпускать нечего)>`.
- [ ] 3. Минимальный код: в `ReleaseHistory.kt` после `PARTS_SEPARATOR`
    ```kotlin
    private const val NO_WORKFLOW_HINT = "тегу нечего запускать: образец — README «Подключение», шаг «Выпуск»"
    ```
    KDoc и начало `decideDraft` заменить, после `createBadTagRefusal` добавить `createNoWorkflowRefusal`
    ```kotlin
    /**
     * Черновик выпуска — заметками, без действий: прошлый выпуск, номера следующего по уровням и коммиты с частями
     * репозитория — папками верхнего уровня их файлов. Текст заметок по черновику составляет скилл `/release`. Отказ:
     * нет workflow выпуска, изменений после прошлого выпуска нет, тег прошлого выпуска не по формату.
     */
    fun ReleaseHistory.decideDraft(): Decision {
        if (!hasWorkflow) return createNoWorkflowRefusal()
        if (commits.isEmpty()) return createNothingNewRefusal()
        val versionNotes = findVersionNotes() ?: return createBadTagRefusal()
        val commitNotes = commits.map { commit -> toCommitNote(commit) }
        return Decision.Proceed(actions = emptyList(), notes = versionNotes + commitNotes)
    }
    ```
    ```kotlin
    /** Отказ «нет workflow выпуска» — общий для черновика и выпуска: тег без него ничего не опубликует. */
    internal fun createNoWorkflowRefusal(): Decision.Refused {
        return Decision.Refused(text = "в origin/dev нет ${ReleaseHistory.WORKFLOW_PATH} — $NO_WORKFLOW_HINT")
    }
    ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*ReleaseHistorySpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: черновик без `release.yml` — отказ с путём к образцу, раньше проверки изменений
- [ ] Крайние случаи обработаны: нет workflow и нет изменений — отказ про workflow; сбой `ls-tree` — `TaskError.Failure`

## PR 3: выпуск отказывает без release.yml с образцом в документах
**Объём:** `ReleaseFacts`, его спека и данные, `docs/commands/release.md`, `README.md`, `skills/release/SKILL.md`, `.github/actions/dev-version/dev-version.sh`; ≈ 7 файлов

### Задача 8: выпуск отказывает без workflow
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/release/ReleaseFacts.kt:20-35,65` — KDoc, проверка первой в `findFirstRefusal`, `findNoWorkflowRefusal`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpec.kt:46` — случаи «нет release.yml», «нет release.yml и заметок»
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/release/ReleaseFactsSpecData.kt` — факты без workflow

- [ ] 1. Падающий тест: в `ReleaseFactsSpecData.kt` после `makeFailedCheckFacts` добавить, а `makeNoWorkflowReleaseFacts` — в конец файла
  ```kotlin
  fun makeNoWorkflowFacts(): ReleaseFacts {
      return makeNoWorkflowReleaseFacts(notes = RELEASE_NOTES)
  }

  fun makeNoWorkflowNoNotesFacts(): ReleaseFacts {
      return makeNoWorkflowReleaseFacts(notes = null)
  }
  ```
  ```kotlin
  private fun makeNoWorkflowReleaseFacts(notes: String?): ReleaseFacts {
      return ReleaseFacts(
          history = makeHistory(lastTag = RELEASE_LAST_TAG, hasWorkflow = false),
          checkState = CheckState.SUCCESS,
          notes = notes,
      )
  }
  ```
  в `ReleaseFactsSpec.kt` в первом `withGivens` после случая «check упал» (ожидание — `makeNoWorkflowRefusal()` из `ReleaseHistorySpecData.kt` того же пакета)
  ```kotlin
          case(
              arg1 = "нет release.yml",
              arg2 = makeNoWorkflowFacts(),
              arg3 = makeNoWorkflowRefusal(),
          ),
          case(
              arg1 = "нет release.yml и заметок",
              arg2 = makeNoWorkflowNoNotesFacts(),
              arg3 = makeNoWorkflowRefusal(),
          ),
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*'` — падают два случая:
  - «выпуск 1.2.0: нет release.yml» — `expected:<Refused(text=в origin/dev нет .github/workflows/release.yml — …)> but was:<Proceed(actions=[PushReleaseTag(tag=v1.2.0, …)])>`;
  - «выпуск 1.2.0: нет release.yml и заметок» — `… but was:<Refused(text=нет файла заметок /work/notes.md — …)>`.
- [ ] 3. Минимальный код: в `ReleaseFacts.kt` KDoc и `findFirstRefusal` в `decideRelease` заменить, после `findNothingNewRefusal` добавить функцию
  ```kotlin
  /**
   * Решение `task release`: тег выпуска на последний коммит `origin/dev` с заметками. Отказ: номер не `X.Y.Z`, нет
   * workflow выпуска, нет файла заметок или раздела «Что сделать проекту», номер не больше прошлого выпуска (выпусков
   * нет — не больше [ReleaseVersion.NONE]), тег прошлого выпуска не по формату, изменений нет, `check` не зелёный.
   */
  ```
  ```kotlin
      val refusal = Rules.findFirstRefusal(
          { findNoWorkflowRefusal() },
          { findNotesRefusal(request) },
          { findOldVersionRefusal(version) },
          { findNothingNewRefusal() },
          { checkState.findRefusal() },
      )
  ```
  ```kotlin
  private fun ReleaseFacts.findNoWorkflowRefusal(): Decision.Refused? {
      if (history.hasWorkflow) return null
      return createNoWorkflowRefusal()
  }
  ```
- [ ] 4. Запустить `./gradlew :core:test --tests '*ReleaseFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 9: договор и образец в `release.md`, шаг 6 в README, номер первого выпуска в `/release`
- Изменить: `docs/commands/release.md:11-16,56-63,65-73,77-79` — черновик, «Общее и проектное», «Что проверяет», «Отказы»
- Изменить: `README.md:44,93` — шесть шагов, шаг 6 «Выпуск»
- Изменить: `skills/release/SKILL.md:18` — номер первого выпуска из строки «следующий» черновика
- Изменить: `.github/actions/dev-version/dev-version.sh:3` — комментарий без `ReleaseVersion.FIRST`

Тест: не применим — текст документов, логики нет; проверки языка тоже не применимы.
- [ ] 1. `release.md`, «Что делает» черновика — после строки «получает свежие теги и ветки `origin` — `git fetch --tags`;» добавить:
  ```markdown
  - на последнем коммите `origin/dev` нет `.github/workflows/release.yml` — отказ: тегу нечего запускать;
  ```
- [ ] 2. `release.md`, раздел «Общее и проектное» (строки 56-63) заменить целиком. Блок образца — `yaml`; в плане внешняя ограда — `~~~`:
  ~~~markdown
  ## Общее и проектное

  Договор workflow выпуска — общая часть для всех проектов, проектная — своя у каждого:
  - общая: тег `vX.Y.Z` только на коммите `dev`, номер — из тега, заметки — текст тега, Release — только после успешной публикации; проект их не переопределяет;
  - проектная — две точки: окружение сборки (любой стек) и публикация командой или action; публикация получает `VERSION` (номер без `v`) и работает только с ним, номер из своих файлов не читает и не пишет;
  - упала проектная часть — Release нет;
  - файл — `.github/workflows/release.yml`, имя — часть договора: `task release` проверяет, что он есть на последнем коммите `origin/dev`, содержимое не проверяет. `task setup` его не ставит: проект пишет его сам, как CI `check`.

  Против договора:
  - сверка или запись номера в файлах сборки и README — номер только из тега;
  - заметки из файлов (`release-notes/<версия>.md`) — заметки только из текста тега;
  - повторный прогон тестов и проверок перед публикацией — `task release` ставит тег только при зелёном `check` на этом коммите;
  - Release до публикации или после упавшей публикации.

  Образец: шаги «Общее» — как есть, «Проектное» — свои.

  ```yaml
  name: Выпуск

  on:
    push:
      tags: ["v*"]

  permissions:
    contents: write
    # Проектное: права публикации, например packages: write.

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
        # Проектное: окружение сборки — свой стек.
        - uses: actions/setup-java@v4
          with:
            distribution: corretto
            java-version: "21"
        # Проектное: публикация только с VERSION — команда или action.
        - name: Публикация
          run: ./gradlew publish -Pversion="$VERSION"
        # Общее: Release — только после успешной публикации.
        - name: Release
          env:
            GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          run: gh release create "$TAG" --verify-tag --title "$TAG" --notes-file "$RUNNER_TEMP/notes.md"
  ```

  В `release.yml` этого репозитория шаги отмечены так же; «Проектное» там — две публикации Gradle.
  ~~~
- [ ] 3. `release.md`, «Что проверяет» — после пункта 2 «Выпуск: номер — `X.Y.Z`» вставить пункт и перенумеровать прежние 3-7 в 4-8 (порядок — как в коде: форма номера, затем workflow):
  ```markdown
  3. На последнем коммите `origin/dev` есть `.github/workflows/release.yml`; черновик проверяет это первым. Иначе отказ.
  ```
- [ ] 4. `release.md`, «Отказы» — первой строкой таблицы:
  ```markdown
  | `в origin/dev нет .github/workflows/release.yml — тегу нечего запускать: образец — README «Подключение», шаг «Выпуск»` | у проекта нет workflow выпуска или он не слит в `dev` | написать `release.yml` по разделу «Общее и проектное», слить в `dev` |
  ```
- [ ] 5. `README.md:44` заменить:
  ```markdown
  Подключение — шесть шагов по порядку, одинаковых для нового и существующего проекта; шестой — если проект выпускает версии.
  ```
  после шага 5 (строка 93 «показывает `task setup --check`.») — пустая строка и
  ```markdown
  6. **Выпуск.** Если проект выпускает версии: `/release` ставит тег `vX.Y.Z`, а публикует по нему workflow проекта
     `.github/workflows/release.yml`. Его проект пишет сам — по договору и образцу из
     [docs/commands/release.md](docs/commands/release.md#общее-и-проектное); `task setup` его не ставит. Без него в
     `origin/dev` `task release` отказывает: тегу нечего запускать.
  ```
- [ ] 6. `skills/release/SKILL.md:18` — предложение «Номер — из строки «следующий» черновика; первый выпуск — его номер из черновика.» заменить:
  ```markdown
  Номер — из строки «следующий» черновика; выпусков нет — номера в ней от `0.0.0`, уровень — по тем же критериям.
  ```
- [ ] 7. `.github/actions/dev-version/dev-version.sh:3` — `# (первый выпуск — v1.1.0, ReleaseVersion.FIRST).` заменить на `# (первый выпуск этого репозитория — v1.1.0).`, остаток строки — как есть
- [ ] 8. Проверить `grep -rn "пять шагов\|первый выпуск — не меньше\|ReleaseVersion.FIRST\|первый выпуск — его номер" README.md docs skills .github scripts` — пусто
- [ ] 9. Коммит

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: выпуск без `release.yml` — отказ раньше проверки заметок; в документах договор, образец и шаг 6
- [ ] Крайние случаи обработаны: нет workflow и нет заметок — отказ про workflow
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам
- [ ] Документация: `docs/commands/release.md`, `README.md`, `skills/release/SKILL.md` — обновлены задачей 9

## Открыто
- нет

## После завершения
- Ручная проверка: после слияния в `dev` и `task update`:
  - `task release --draft` здесь — `прошлый выпуск: v1.1.0` и коммиты, как раньше;
  - `task release --draft` в ui-design-system — отказ «в origin/dev нет .github/workflows/release.yml — …», код 1.

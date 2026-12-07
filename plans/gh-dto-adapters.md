# Адаптеры task читают gh через DTO

**Цель:** все чтения `gh` в `:adapters` разбираются через `GitHubJson.decode` в `@Serializable` DTO; `--jq`, `split("\t")`, `listRest` и `listGraphql` уходят.
**Архитектура:** `gh` → строка (`read` / `readPages` / `readGraphqlPages`) → `GitHubJson.decode` → DTO в `task/github/` → доменный объект; слои не меняются. Один способ разбора на весь модуль, рядом с уже переведёнными шагами setup.
**Стек:** Kotlin, kotlinx.serialization (`GitHubJson`), Kotest BehaviorSpec + KotestKit (`withJson`, `shouldDecodeTest`), mockk, Gradle `:adapters`.

---

## Ограничения
- Не использовать объект `Json` из #223 (печать с отступом): разбор — только `GitHubJson` (`M/task/github/GitHubJson.kt`).
- Board читает списки GraphQL через `readGraphqlPages` (`M/task/github/ReadGraphqlPages.kt`, из #226), блокеры — через `GitHub.readPages`.
- Board и удаление `listRest` / `listGraphql` — в последних PR (PR 7–10).
- Тексты отказов `Board`, число повторов и паузы `isVisible`, ошибка «нет PR» (`no pull requests found`) не меняются.
- Жёстких «не трогать» нет.

## Обзор
- Что реализуется: чтения `gh` в `Issues`, `PullRequests`, `GitHubFacts`, `GitHubActionHandler` (веха), `Board` переходят на DTO; `GitHub.listRest`, `GitHub.listGraphql` и их тесты удаляются.
- Какую проблему решает: два способа разбора ответов `gh` в адаптерах (`--jq` + `split("\t")` и DTO). Значение с табуляцией или переводом строки ломает первый (тело задачи, имя метки с запятой, имя статуса с `;` или `=`), пустое поле сдвигает колонки.
- Как встраивается: DTO — в `task/github/` рядом с уже существующими (`LabelDto`, `NodeIdDto`, `GraphqlResponse`, `NodesDto`, `StatusFieldDto`); публичные сигнатуры `Issues`, `PullRequests`, `Board`, `GitHubFacts` не меняются.
- Критерии цели:
  - в `scripts/adapters/src/main` нет `"--jq"`, `@tsv`, `split(TAB)`, `listRest`, `listGraphql`, `LINK_JQ`;
  - тело задачи с табуляцией и переводом строки, метка с запятой в имени, вариант статуса с `=` и `;` разбираются без искажений (есть случаи в спеках);
  - ответ не по формату — `TaskError.Failure("gh: ответ не по формату — …")`;
  - `./gradlew :adapters:check` зелёный, покрытие ≥ порога `:adapters` (98, `scripts/ARCHITECTURE.md`).

## Контекст
Сокращения путей: `M/` = `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/`; `T/` = `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/`; `R/` = `scripts/adapters/src/test/resources/`.
- Задействованные файлы:
  - `M/task/github/Issues.kt` — `@tsv` + `split(TAB)` (`:6-8,21-22`), `listRest` блокеров (`:23`), `--jq` у `databaseId`/`nodeId`/`body` (`:62,67,72`), `NUMBER_AND_STATE` (`:86`);
  - `M/task/github/PullRequests.kt` — `LINK_JQ` (`:5-6,44`);
  - `M/task/fact/GitHubFacts.kt` — `--jq .permissions.admin` (`:19,21,65-66`);
  - `M/task/action/GitHubActionHandler.kt` — `--jq .html_url` у вехи (`:20-21,131`);
  - `M/task/board/Board.kt` — `REPO_JQ`, `PROJECTS_JQ`, `ITEMS_JQ`, `listGraphql`, `listRest`, `parseOptions` (`:12-25,44-60,110-124,126-143`);
  - `M/task/github/GitHub.kt` — `listRest` (`:123-137`), `listGraphql` (`:139-161`), `lines` (`:182-185`), KDoc (`:20-24,95-98`).
- Паттерны (образец — `M/task/fact/RepositorySetupFacts.kt:42,93-94` и `M/task/fact/BoardSetupFacts.kt:50,70-84`):
  - константа `private val X_PAGES = ListSerializer(ListSerializer(Dto.serializer()))` для REST-страниц, `ListSerializer(GraphqlResponse.serializer(Dto.serializer()))` для GraphQL-страниц; `GitHubJson.decode(X_PAGES, gitHub.readPages(path)).flatten()`;
  - DTO верхнего уровня — три файла: класс, `<Имя>Spec` с `withJson(json = GitHubJson.format)`, образец `.json` в `R/dto/github/` (образец — `T/task/github/LabelDtoSpec.kt`, `R/dto/github/label.json`);
  - спека адаптера мокает `gitHub.read(args)` / `gitHub.readPages(path)` и отдаёт JSON-строки из `<Имя>SpecData.kt`; `readGraphqlPages` — расширение, мокается через `gitHub.read(args)` с полными аргументами и текстом запроса константой в данных (образец — `T/task/fact/BoardSetupFactsSpecData.kt:22-107`).
- Зависимости: `kotlinx-serialization-json` в `:adapters` уже есть (`scripts/ARCHITECTURE.md`); правки `ARCHITECTURE.md` не нужны.
- Живой `gh` (read-only, 2026-12-07) подтвердил формы:
  - `issue view N --json state,labels` → `{"labels":[{"color","description","id","name"}],"state":"OPEN"}` — `LabelDto` подходит;
  - `issue view N --json id` → `{"id":"I_kw…"}` — подходит `NodeIdDto`;
  - `pr view B --json number,state` → `{"number":359,"state":"MERGED"}`;
  - `repo view --json owner,name` → `{"name":…,"owner":{"id":…,"login":…}}`;
  - `api repos/{owner}/{repo}/issues/N` → `id` — число; `…/dependencies/blocked_by` с `--paginate --slurp` → `[[…]]`, `state` — `open` / `closed`;
  - `api repos/{owner}/{repo}` → `permissions.admin` — булево;
  - GraphQL досок — `[{"data":{…}}]` (с `--slurp`); `ITEMS_QUERY` с `options{id name color description}` GitHub принимает, `description` — `""`.

## Структура файлов
Создать (каждый DTO верхнего уровня — класс, `…Spec`, образец):
- `M/task/github/IssueStateResponse.kt`, `T/task/github/IssueStateResponseSpec.kt`, `R/dto/github/issue_state.json` — состояние и метки задачи
- `M/task/github/BlockerDto.kt`, `T/task/github/BlockerDtoSpec.kt`, `R/dto/github/issue_blocker.json` — блокер задачи
- `M/task/github/IssueIdResponse.kt`, `…Spec.kt`, `R/dto/github/issue_id.json` — числовой id задачи
- `M/task/github/IssueBodyResponse.kt`, `…Spec.kt`, `R/dto/github/issue_body.json` — тело задачи
- `M/task/github/PullRequestStateResponse.kt`, `…Spec.kt`, `R/dto/github/pull_request_state.json` — номер и статус PR
- `M/task/github/PullRequestBodyResponse.kt`, `…Spec.kt`, `R/dto/github/pull_request_body.json` — тело PR
- `M/task/github/RepositoryPermissionsResponse.kt`, `M/task/github/PermissionsDto.kt`, `…Spec.kt`, `R/dto/github/repository_permissions.json` — права на репозиторий
- `M/task/github/MilestoneResponse.kt`, `…Spec.kt`, `R/dto/github/milestone.json` — созданная веха
- `M/task/github/ItemNodeDto.kt`, `…Spec.kt`, `R/dto/github/item_node.json` — элемент доски в REST-списке
- `M/task/github/IssueItemsDto.kt`, `IssueProjectItemsDto.kt`, `BoardItemDto.kt`, `ItemProjectDto.kt`, `ItemStatusDto.kt`, `T/task/github/IssueItemsDtoSpec.kt`, `R/dto/github/issue_board_items.json` — элементы доски задачи
- `M/task/github/ProjectsDto.kt`, `ProjectsRepositoryDto.kt`, `ProjectRefDto.kt`, `ProjectOwnerDto.kt`, `T/task/github/ProjectsDtoSpec.kt`, `R/dto/github/repository_projects.json` — доски репозитория
- `M/task/github/RepositoryNameResponse.kt`, `OwnerLoginDto.kt`, `…Spec.kt`, `R/dto/github/repository_name.json` — владелец и имя репозитория

Изменить:
- `M/task/github/Issues.kt`, `T/task/github/IssuesSpec.kt`, `IssuesSpecData.kt` — PR 1–3
- `M/task/github/PullRequests.kt`, `T/task/github/PullRequestsSpec.kt`, `PullRequestsSpecData.kt` — PR 4
- `M/task/fact/GitHubFacts.kt`, `T/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt` — PR 5
- `M/task/action/GitHubActionHandler.kt`, `T/task/action/GitHubActionHandlerSpecData.kt`, `GitHubActionHandlerSpec.kt` — PR 6
- `M/task/board/Board.kt`, `T/task/board/BoardSpec.kt`, `BoardSpecData.kt` — PR 7–10
- `M/task/github/GitHub.kt`, `T/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — PR 7 (`listRest`) и PR 10 (`listGraphql`)

Образцы расходятся с банком, пишем по банку:
- `M/task/github/Issues.kt:20-22` (`gitHub.read(args = …)`) нарушает KT-FUN-9 (имя аргумента без пользы) → `gitHub.read(listOf(…))`;
- `M/task/github/Issues.kt:21`, `M/task/board/Board.kt:73`, данные спек (`make…Args`) нарушают KT-FMT-11 (три и больше аргумента — по одному на строку) → каждый элемент `listOf` с новой строки;
- `T/task/github/IssuesSpec.kt:17-27,71-79` нарушает KT-KIT-7 (однотипные случаи отдельными тестами) → `withGivens`.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — все чтения `gh` через `GitHubJson.decode` в DTO (единообразно, включая одиночные значения).
- Решения:
  - Одиночные значения (`.id`, `.body`, `.html_url`, `.permissions.admin`) — тоже DTO: два способа разбора не остаются (решение груминга).
  - `LINK_JQ` переносится в Kotlin один в один: `split("\n")`, снять хвостовой `\r`, строка целиком `^(Closes|Part of) #[0-9]+$`, первая или `""`. `String.lines()` не годится: он делит и по одиночному `\r`, jq — нет.
  - Метки задачи — списком из `IssueStateResponse.labels`, а не склейкой через запятую; тип — первая метка с префиксом `type:`.
  - Варианты статуса доски — `StatusFieldDto.options` (готовый DTO); `ITEMS_QUERY` дополняется `color description` у вариантов, иначе `StatusOptionDto` не декодируется. `parseOptions` уходит.
  - Тело задачи: прежний `GitHub.read` обрезал пробелы по краям (`out.trim()`), JSON — нет; `Issues.body` делает `.trim()`, чтобы результат остался прежним для `getIssueBody` и `editBody`. В `PullRequests.link` обрезка не нужна: строка со ссылкой целиком совпадает с регулярным выражением без пробелов.
  - Необязательные поля — значением по умолчанию в DTO (`null` вместо `// ""` из jq); в Kotlin: пустой статус, пустой `fieldId` — как было.
  - `orgs` / `users` выбирается в Kotlin по `__typename`.
  - `listRest` удаляется в PR 7 (последний вызов — `Board.isVisible`), `listGraphql` — в PR 10 (последний вызов — `Board.itemsPath`).
- Как вписывается в систему: см. «Архитектура»; `Issues`/`PullRequests`/`Board`/`GitHubFacts` отдают прежние типы.
- Обратная совместимость: не нужна — внутренний разбор, внешние сигнатуры те же.
- Запасной: нет — подход один.
- Отклонено:
  - оставить одиночные значения на `--jq` — остаётся два способа разбора;
  - оставить `LINK_JQ` исключением — то же;
  - три подзадачи в эпике #107 — решено вести в #219;
  - свои `ItemFieldDto` / `ItemOptionDto` вместо `StatusFieldDto` — +2 файла, PR 8 выходит за лимит 10 файлов, а готовый DTO описывает то же поле.
- Число PR: оценка груминга «8–9 PR», по карте — 10 (≈ 81 файл вместо ≈ 75–80): сумма файлов в оценке, делится по границам лимита 10 файлов и смысла.

## Технические детали
- Структуры: каждое поле DTO — с `@SerialName` (KT-CLASS-11); имена свойств — по смыслу, булевы — `is…` (KT-NAME-7); необязательные — в конце, `= null` (KT-CLASS-7).
- Параметры и форматы: REST-списки — `readPages(path)` → `[[…],[…]]`; GraphQL-списки — `readGraphqlPages(query, variables)` → `[{"data":…},…]`; одиночные — `read(args)` без `--jq`.
- Поток обработки: `gitHub.read…` → `GitHubJson.decode(serializer, text)` → DTO → доменный объект. Сбой разбора — `TaskError.Failure`, ошибки `gh` — как в `GitHub.read`.
- Образцы `.json` — снимки живого `gh` с абстрактными значениями (без реальных id) и крайними случаями: табуляция и перевод строки в `body`, запятая в имени метки, `null`-поля, пустой список.

## Состав работ
**Шаги реализации** (в этой кодовой базе; long-ветка `long/219-gh-dto-adapters`):
- PR 1: Issues.info читает состояние, метки и блокеры через DTO — ≈ 9 файлов
  - [x] Задача 1: IssueStateResponse
  - [x] Задача 2: BlockerDto
  - [x] Задача 3: Issues.info на DTO
  - [x] Приёмка
- PR 2: Issues читает id и тело задачи через DTO — ≈ 9 файлов
  - [x] Задача 4: IssueIdResponse
  - [x] Задача 5: IssueBodyResponse
  - [x] Задача 6: Issues.databaseId, nodeId, body на DTO
  - [x] Приёмка
- PR 3: Issues.pullRequest читает номер и статус PR через DTO — ≈ 6 файлов
  - [x] Задача 7: PullRequestStateResponse
  - [x] Задача 8: Issues.pullRequest на DTO
  - [x] Приёмка
- PR 4: PullRequests.link находит связь с задачей в Kotlin — ≈ 6 файлов
  - [x] Задача 9: PullRequestBodyResponse
  - [x] Задача 10: PullRequests.link на DTO
  - [x] Приёмка
- PR 5: GitHubFacts читает права на репозиторий через DTO — ≈ 7 файлов
  - [x] Задача 11: RepositoryPermissionsResponse
  - [x] Задача 12: GitHubFacts.getEnvironment на DTO
  - [x] Приёмка
- PR 6: Создание вехи читает ссылку через DTO — ≈ 6 файлов
  - [x] Задача 13: MilestoneResponse
  - [x] Задача 14: GitHubActionHandler.createStage на DTO
  - [x] Приёмка
- PR 7: Board проверяет видимость элемента через DTO, `listRest` удалён — ≈ 9 файлов
  - [ ] Задача 15: ItemNodeDto
  - [ ] Задача 16: Board.isVisible на DTO
  - [ ] Задача 17: удалить GitHub.listRest
  - [ ] Приёмка
- PR 8: Board.item читает элементы доски задачи через DTO — ≈ 10 файлов
  - [ ] Задача 18: IssueItemsDto и вложенные
  - [ ] Задача 19: Board.item на DTO
  - [ ] Приёмка
- PR 9: Board находит доску репозитория через DTO — ≈ 9 файлов
  - [ ] Задача 20: ProjectsDto и вложенные
  - [ ] Задача 21: Board.itemsPath читает доски через DTO
  - [ ] Приёмка
- PR 10: Board читает репозиторий через DTO, `listGraphql` удалён — ≈ 10 файлов
  - [ ] Задача 22: RepositoryNameResponse
  - [ ] Задача 23: Board читает репозиторий на DTO, удалить GitHub.listGraphql
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- [ ] Ручная проверка на тестовой задаче: `task new` (читает id и node-id задачи, доски репозитория, видимость элемента) и `task start` (читает состояние, метки, блокеры, статус на доске) — те же результаты и тексты, что до задачи.
- [ ] Тело задачи #219 переписано под результат (журнал груминга: «тело переписать под остаток»).

## PR 1: Issues.info читает состояние, метки и блокеры через DTO
**Объём:** `M/task/github/IssueStateResponse.kt`, `BlockerDto.kt`, их спеки и образцы, `Issues.kt` и его спека с данными; ≈ 9 файлов

### Задача 1: IssueStateResponse — состояние и метки задачи
- Создать: `M/task/github/IssueStateResponse.kt` — ответ `gh issue view --json state,labels`
- Создать: `T/task/github/IssueStateResponseSpec.kt`, `R/dto/github/issue_state.json` — разбор образца

- [x] 1. Падающий тест
  `R/dto/github/issue_state.json`:
  ```json
  {
    "labels": [
      {"color": "FBCA04", "description": null, "id": "LA_1", "name": "area: a,b"},
      {"color": "0E8A16", "description": "Тип: задача", "id": "LA_2", "name": "type:task"}
    ],
    "state": "OPEN"
  }
  ```
  `T/task/github/IssueStateResponseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class IssueStateResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/issue_state.json",
              expected = IssueStateResponse(
                  state = "OPEN",
                  labels = listOf(
                      LabelDto(name = "area: a,b", color = "FBCA04"),
                      LabelDto(
                          name = "type:task",
                          color = "0E8A16",
                          description = "Тип: задача",
                      ),
                  ),
              ),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssueStateResponseSpec*'` — падает: `Unresolved reference: IssueStateResponse`
- [x] 3. Минимальный код `M/task/github/IssueStateResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh issue view --json state,labels`: [state] — `OPEN` или `CLOSED`. */
  @Serializable
  data class IssueStateResponse(
      @SerialName("state")
      val state: String,
      @SerialName("labels")
      val labels: List<LabelDto>,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssueStateResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: BlockerDto — блокер задачи
- Создать: `M/task/github/BlockerDto.kt` — элемент `…/dependencies/blocked_by`
- Создать: `T/task/github/BlockerDtoSpec.kt`, `R/dto/github/issue_blocker.json` — разбор образца

- [x] 1. Падающий тест
  `R/dto/github/issue_blocker.json`:
  ```json
  {"id": 7, "number": 8, "state": "open", "title": "Блокер"}
  ```
  `T/task/github/BlockerDtoSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class BlockerDtoSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/issue_blocker.json",
              expected = BlockerDto(number = 8, state = "open"),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*BlockerDtoSpec*'` — падает: `Unresolved reference: BlockerDto`
- [x] 3. Минимальный код `M/task/github/BlockerDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Блокирующая задача в списке `blocked_by`: [state] — `open` или `closed` (REST пишет строчными). */
  @Serializable
  data class BlockerDto(
      @SerialName("number")
      val number: Int,
      @SerialName("state")
      val state: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*BlockerDtoSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: Issues.info на DTO
- Изменить: `M/task/github/Issues.kt:6,19-36` — состояние и метки из `IssueStateResponse`, блокеры из `readPages`
- Изменить: `T/task/github/IssuesSpec.kt:15-24`, `IssuesSpecData.kt:11-12,16-18` — JSON вместо строк с табуляцией

- [x] 1. Падающий тест
  `T/task/github/IssuesSpecData.kt`: удалить `STATE_JQ`, `BLOCKERS_JQ`; `makeStateArgs()` — без `--jq`; добавить данные:
  ```kotlin
  const val OPEN_STATE_JSON =
      """{"state":"OPEN","labels":[{"name":"area: a,b","color":"FBCA04","description":null},""" +
          """{"name":"type:task","color":"0E8A16","description":"Тип"}]}"""
  const val CLOSED_STATE_JSON = """{"state":"CLOSED","labels":[]}"""
  const val BROKEN_STATE_JSON = """{"state":"OPEN"}"""
  const val BROKEN_STATE_MESSAGE =
      "gh: ответ не по формату — Field 'labels' is required for type with serial name " +
          "'io.github.nakulov.standards.task.github.IssueStateResponse', but it was missing at path: \$"
  const val BLOCKERS_JSON =
      """[[{"number":3,"state":"open"},{"number":5,"state":"closed"}],[{"number":8,"state":"open"}]]"""
  const val NO_BLOCKERS_JSON = "[[]]"

  fun makeStateArgs(): List<String> {
      return listOf(
          "issue",
          "view",
          "13",
          "--json",
          "state,labels",
      )
  }
  ```
  `T/task/github/IssuesSpec.kt`: два однотипных случая `info` — один `withGivens` (KT-KIT-7; образец `IssuesSpec.kt:17-27` нарушает правило, пишем по банку) и третий — ответ не по формату (импорты `io.github.nakulov.kotestkit.withGivens`, `io.github.nakulov.kotestkit.shouldThrowWithMessageTest` — он уже есть в файле):
  ```kotlin
  withGivens(
      nameFn = { case -> "задача: ${case.arg2}" },
      case(arg1 = makeOpenTaskInfo(), arg2 = OPEN_STATE_JSON, arg3 = BLOCKERS_JSON),
      case(arg1 = makeClosedUntypedInfo(), arg2 = CLOSED_STATE_JSON, arg3 = NO_BLOCKERS_JSON),
  ) { expected, state, blockers ->
      shouldReturnTest(expected) {
          every { gitHub.read(makeStateArgs()) } returns state
          every { gitHub.readPages(BLOCKERS_PATH) } returns blockers
          issues.info(number = ISSUE)
      }
  }

  shouldThrowWithMessageTest<TaskError.Failure>(message = BROKEN_STATE_MESSAGE) {
      every { gitHub.read(makeStateArgs()) } returns BROKEN_STATE_JSON
      issues.info(number = ISSUE)
  }
  ```
  Сообщение — префикс «gh: ответ не по формату» (критерий цели) и текст kotlinx; текст зависит от версии библиотеки — при расхождении на шаге 4 взять точную строку из отчёта упавшего теста и записать в `BROKEN_STATE_MESSAGE`; префикс не меняется.
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([issue, view, 13, --json, state,labels, --jq, …])` (код ещё зовёт `read` с `--jq`)
- [x] 3. Минимальный код `M/task/github/Issues.kt`: удалить `STATE_AND_LABELS`; константы и импорт; тело `info`:
  ```kotlin
  import kotlinx.serialization.builtins.ListSerializer

  private const val OPEN = "OPEN"
  private const val BLOCKER_OPEN = "open"
  private const val TYPE_PREFIX = "type:"
  private val BLOCKER_PAGES = ListSerializer(ListSerializer(BlockerDto.serializer()))

  fun info(number: Int): IssueInfo {
      val issue = GitHubJson.decode(
          IssueStateResponse.serializer(),
          gitHub.read(viewArgs(number, fields = "state,labels")),
      )
      val pages = gitHub.readPages(path = "repos/{owner}/{repo}/issues/$number/dependencies/blocked_by")
      val blockers = GitHubJson.decode(BLOCKER_PAGES, pages)
          .flatten()
          .filter { blocker -> blocker.state == BLOCKER_OPEN }
          .map { blocker -> blocker.number }
      val type = issue.labels
          .map { label -> label.name }
          .firstOrNull { name -> name.startsWith(prefix = TYPE_PREFIX) }
      return IssueInfo(
          number = number,
          open = issue.state == OPEN,
          type = type,
          openBlockers = blockers,
      )
  }
  ```
  Там же — общие аргументы `gh issue view` (их используют `info`, `nodeId`, `body`; приватные функции — после публичных):
  ```kotlin
  private fun viewArgs(number: Int, fields: String): List<String> {
      return listOf(
          "issue",
          "view",
          "$number",
          "--json",
          fields,
      )
  }
  ```
  `NUMBER_AND_STATE`, `NO_PR`, `TAB` остаются — их убирает задача 8.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 1
- [x] Что даёт этот PR — проверено: `info` не содержит `--jq` и `split`; метка с запятой в имени не сдвигает тип
- [x] Крайние случаи: пустые метки, пустые блокеры (`[[]]`), две страницы блокеров, закрытый блокер отфильтрован, ответ без `labels` — `Failure`
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 2: Issues читает id и тело задачи через DTO
**Объём:** `M/task/github/IssueIdResponse.kt`, `IssueBodyResponse.kt`, их спеки и образцы, `Issues.kt` и его спека с данными; ≈ 9 файлов

### Задача 4: IssueIdResponse — числовой id задачи
- Создать: `M/task/github/IssueIdResponse.kt` — ответ `gh api repos/{owner}/{repo}/issues/N`
- Создать: `T/task/github/IssueIdResponseSpec.kt`, `R/dto/github/issue_id.json` — разбор образца

- [x] 1. Падающий тест
  `R/dto/github/issue_id.json`:
  ```json
  {"id": 6746433345, "number": 13, "state": "open"}
  ```
  `T/task/github/IssueIdResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class IssueIdResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/issue_id.json",
              expected = IssueIdResponse(id = 6746433345),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssueIdResponseSpec*'` — падает: `Unresolved reference: IssueIdResponse`
- [x] 3. Минимальный код `M/task/github/IssueIdResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh api repos/{owner}/{repo}/issues/N`: [id] — числовой id, не номер задачи; больше `Int`. */
  @Serializable
  data class IssueIdResponse(
      @SerialName("id")
      val id: Long,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssueIdResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 5: IssueBodyResponse — тело задачи
- Создать: `M/task/github/IssueBodyResponse.kt` — ответ `gh issue view --json body`
- Создать: `T/task/github/IssueBodyResponseSpec.kt`, `R/dto/github/issue_body.json` — разбор образца с табуляцией и переводами строки

- [x] 1. Падающий тест
  `R/dto/github/issue_body.json`:
  ```json
  {"body": "## Проблема\nСтрока с табуляцией:\tтут\r\nи перевод строки"}
  ```
  `T/task/github/IssueBodyResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class IssueBodyResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/issue_body.json",
              expected = IssueBodyResponse(body = "## Проблема\nСтрока с табуляцией:\tтут\r\nи перевод строки"),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssueBodyResponseSpec*'` — падает: `Unresolved reference: IssueBodyResponse`
- [x] 3. Минимальный код `M/task/github/IssueBodyResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh issue view --json body`: [body] — текст как есть, с табуляциями и переводами строк. */
  @Serializable
  data class IssueBodyResponse(
      @SerialName("body")
      val body: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssueBodyResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: Issues.databaseId, nodeId, body на DTO
- Изменить: `M/task/github/Issues.kt:60-73` — три чтения без `--jq`
- Изменить: `T/task/github/IssuesSpec.kt:46-57`, `IssuesSpecData.kt:21-27,70-72` — JSON вместо голых значений

- [x] 1. Падающий тест
  `T/task/github/IssuesSpecData.kt`: заменить существующие `makeNodeIdArgs()`, `makeDatabaseIdArgs()`, `makeBodyArgs()` (аргументы без `--jq`) и добавить данные. Тело приходит из JSON без обрезки, а прежний `GitHub.read` делал `trim()` — поведение сохраняем (`.trim()` в `Issues.body`), образец тела — с пустыми строками по краям:
  ```kotlin
  const val ISSUE_ID_JSON = """{"id":9013,"number":13}"""
  const val NODE_ID_JSON = """{"id":"I_kwDOissue13"}"""
  const val TAB_NEWLINE_BODY = "Тело\tс табуляцией\nи строкой"
  const val BODY_JSON = """{"body":"\nТело\tс табуляцией\nи строкой\n\n"}"""

  fun makeNodeIdArgs(): List<String> {
      return listOf(
          "issue",
          "view",
          "13",
          "--json",
          "id",
      )
  }

  fun makeDatabaseIdArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/issues/13")
  }

  fun makeBodyArgs(): List<String> {
      return listOf(
          "issue",
          "view",
          "13",
          "--json",
          "body",
      )
  }
  ```
  `T/task/github/IssuesSpec.kt`: три случая:
  ```kotlin
  shouldReturnTest(expected = "9013") {
      every { gitHub.read(makeDatabaseIdArgs()) } returns ISSUE_ID_JSON
      issues.databaseId(number = ISSUE)
  }

  shouldReturnTest(expected = "I_kwDOissue13") {
      every { gitHub.read(makeNodeIdArgs()) } returns NODE_ID_JSON
      issues.nodeId(number = ISSUE)
  }

  shouldReturnTest(expected = TAB_NEWLINE_BODY) {
      every { gitHub.read(makeBodyArgs()) } returns BODY_JSON
      issues.body(number = ISSUE)
  }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([api, repos/{owner}/{repo}/issues/13, --jq, .id])`
- [x] 3. Минимальный код `M/task/github/Issues.kt` (`nodeId` берёт готовый `NodeIdDto`):
  ```kotlin
  /** Числовой id задачи — для REST-добавления на доску. */
  fun databaseId(number: Int): String {
      val issue = GitHubJson.decode(
          IssueIdResponse.serializer(),
          gitHub.read(listOf("api", "repos/{owner}/{repo}/issues/$number")),
      )
      return issue.id.toString()
  }

  /** Глобальный id задачи — для GraphQL-запросов доски. */
  fun nodeId(number: Int): String {
      val issue = GitHubJson.decode(
          NodeIdDto.serializer(),
          gitHub.read(viewArgs(number, fields = "id")),
      )
      return issue.id
  }

  /** Тело задачи — для частей плана. */
  fun body(number: Int): String {
      val issue = GitHubJson.decode(
          IssueBodyResponse.serializer(),
          gitHub.read(viewArgs(number, fields = "body")),
      )
      return issue.body.trim()
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 2
- [x] Что даёт этот PR — проверено: id, node-id и тело читаются без `--jq`; тело с табуляцией и переводом строки не искажается
- [x] Крайние случаи: `id` больше `Int` (образец); тело с пустыми строками по краям возвращается обрезанным, как раньше (`BODY_JSON`)
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 3: Issues.pullRequest читает номер и статус PR через DTO
**Объём:** `M/task/github/PullRequestStateResponse.kt`, спека и образец, `Issues.kt` и его спека с данными; ≈ 6 файлов

### Задача 7: PullRequestStateResponse — номер и статус PR
- Создать: `M/task/github/PullRequestStateResponse.kt` — ответ `gh pr view --json number,state`
- Создать: `T/task/github/PullRequestStateResponseSpec.kt`, `R/dto/github/pull_request_state.json`

- [x] 1. Падающий тест
  `R/dto/github/pull_request_state.json`:
  ```json
  {"number": 32, "state": "MERGED"}
  ```
  `T/task/github/PullRequestStateResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class PullRequestStateResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/pull_request_state.json",
              expected = PullRequestStateResponse(number = 32, state = "MERGED"),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestStateResponseSpec*'` — падает: `Unresolved reference: PullRequestStateResponse`
- [x] 3. Минимальный код `M/task/github/PullRequestStateResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh pr view --json number,state`: [state] — `OPEN`, `CLOSED` или `MERGED`. */
  @Serializable
  data class PullRequestStateResponse(
      @SerialName("number")
      val number: Int,
      @SerialName("state")
      val state: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestStateResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 8: Issues.pullRequest на DTO
- Изменить: `M/task/github/Issues.kt:7-9,79-94` — убрать `NUMBER_AND_STATE`, `TAB`; чтение через DTO
- Изменить: `T/task/github/IssuesSpec.kt:63-72`, `IssuesSpecData.kt:29-31` — JSON вместо `30\tMERGED`

- [x] 1. Падающий тест
  `T/task/github/IssuesSpecData.kt` (заменить существующую `makePullRequestArgs()`):
  ```kotlin
  const val MERGED_PR_JSON = """{"number":30,"state":"MERGED"}"""
  const val OPEN_PR_JSON = """{"number":31,"state":"OPEN"}"""

  fun makePullRequestArgs(): List<String> {
      return listOf(
          "pr",
          "view",
          "task/13-x",
          "--json",
          "number,state",
      )
  }
  ```
  `T/task/github/IssuesSpec.kt`: два однотипных случая `pullRequest` (`"30\tMERGED"`, `"31\tOPEN"`) — один `withGivens` (KT-KIT-7; образец `IssuesSpec.kt:71-79` нарушает правило, пишем по банку); случаи «нет PR» и «502» не меняются:
  ```kotlin
  withGivens(
      nameFn = { case -> "PR: ${case.arg2}" },
      case(arg1 = PullRequest(number = 30, merged = true), arg2 = MERGED_PR_JSON),
      case(arg1 = PullRequest(number = 31, merged = false), arg2 = OPEN_PR_JSON),
  ) { expected, json ->
      shouldReturnTest(expected) {
          every { gitHub.read(makePullRequestArgs()) } returns json
          issues.pullRequest(BRANCH)
      }
  }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([pr, view, task/13-x, --json, number,state, --jq, …])`
- [x] 3. Минимальный код `M/task/github/Issues.kt` (константы `NUMBER_AND_STATE`, `TAB` удалить; добавить `MERGED`):
  ```kotlin
  private const val MERGED = "MERGED"

  /** Последний PR ветки или `null`, если PR нет. */
  fun pullRequest(branch: String): PullRequest? {
      val text = readPullRequest(branch) ?: return null
      val pullRequest = GitHubJson.decode(PullRequestStateResponse.serializer(), text)
      return PullRequest(number = pullRequest.number, merged = pullRequest.state == MERGED)
  }

  private fun readPullRequest(branch: String): String? {
      val args = listOf(
          "pr",
          "view",
          branch,
          "--json",
          "number,state",
      )
      return try {
          gitHub.read(args)
      } catch (error: TaskError.Failure) {
          if (NO_PR !in error.message.orEmpty()) throw error
          null
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 3
- [x] Что даёт этот PR — проверено: в `Issues.kt` не осталось `--jq`, `TAB`, `split`
- [x] Крайние случаи: «нет PR» → `null`, прочие ошибки `gh` пробрасываются (случаи спеки сохранены)
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 4: PullRequests.link находит связь с задачей в Kotlin
**Объём:** `M/task/github/PullRequestBodyResponse.kt`, спека и образец, `PullRequests.kt` и его спека с данными; ≈ 6 файлов

### Задача 9: PullRequestBodyResponse — тело PR
- Создать: `M/task/github/PullRequestBodyResponse.kt` — ответ `gh pr view --json body`
- Создать: `T/task/github/PullRequestBodyResponseSpec.kt`, `R/dto/github/pull_request_body.json`

- [x] 1. Падающий тест
  `R/dto/github/pull_request_body.json`:
  ```json
  {"body": "Closes #13\n\nОписание\r\nс табуляцией:\tтут"}
  ```
  `T/task/github/PullRequestBodyResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class PullRequestBodyResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/pull_request_body.json",
              expected = PullRequestBodyResponse(body = "Closes #13\n\nОписание\r\nс табуляцией:\tтут"),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestBodyResponseSpec*'` — падает: `Unresolved reference: PullRequestBodyResponse`
- [x] 3. Минимальный код `M/task/github/PullRequestBodyResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh pr view --json body`. */
  @Serializable
  data class PullRequestBodyResponse(
      @SerialName("body")
      val body: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestBodyResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 10: PullRequests.link на DTO
- Изменить: `M/task/github/PullRequests.kt:5-6,39-45` — `LINK_JQ` → регулярное выражение и разбор строк в Kotlin
- Изменить: `T/task/github/PullRequestsSpec.kt:44-47`, `PullRequestsSpecData.kt:4-6,43-45` — случаи по телу PR

- [x] 1. Падающий тест
  `T/task/github/PullRequestsSpecData.kt`: удалить `PR_LINK_JQ`; `makeLinkArgs()` без `--jq`; данные:
  ```kotlin
  const val LINK_FIRST_JSON = """{"body":"Closes #13\n\nОписание"}"""
  const val LINK_AFTER_COMMENT_JSON = """{"body":"<!-- шаблон -->\nPart of #13\nТекст"}"""
  const val LINK_CRLF_JSON = """{"body":"Текст\r\nCloses #13\r\n"}"""
  const val LINK_LONE_CR_JSON = """{"body":"Closes #13\rТекст"}"""
  const val LINK_INLINE_JSON = """{"body":"Смотри Closes #13 здесь"}"""
  const val LINK_NONE_JSON = """{"body":"Без связи"}"""

  fun makeLinkArgs(): List<String> {
      return listOf(
          "pr",
          "view",
          "task/13-x",
          "--json",
          "body",
      )
  }
  ```
  `T/task/github/PullRequestsSpec.kt`: случай `shouldReturnTest(expected = "Part of #13") {…link…}` заменить набором (правила jq: строка целиком, первая подходящая, хвостовой `\r` снимается, одиночный `\r` строку не делит):
  ```kotlin
  withGivens(
      nameFn = { case -> "тело PR: ${case.arg2}" },
      case(arg1 = "Closes #13", arg2 = LINK_FIRST_JSON),
      case(arg1 = "Part of #13", arg2 = LINK_AFTER_COMMENT_JSON),
      case(arg1 = "Closes #13", arg2 = LINK_CRLF_JSON),
      case(arg1 = "", arg2 = LINK_LONE_CR_JSON),
      case(arg1 = "", arg2 = LINK_INLINE_JSON),
      case(arg1 = "", arg2 = LINK_NONE_JSON),
  ) { expected, json ->
      shouldReturnTest(expected) {
          every { gitHub.read(makeLinkArgs()) } returns json
          pullRequests.link(head = "task/13-x")
      }
  }
  ```
  Импорт: `io.github.nakulov.kotestkit.withGivens` (как в `T/task/fact/GitHubFactsSpec.kt`).
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestsSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([pr, view, task/13-x, --json, body, --jq, …])`
- [x] 3. Минимальный код `M/task/github/PullRequests.kt` (удалить `LINK_JQ`):
  ```kotlin
  private val LINK = Regex(pattern = "^(Closes|Part of) #[0-9]+\$")

  /**
   * Связь с задачей из тела PR — строка `Closes #N` или `Part of #N` в любом месте: первой строкой мог быть
   * комментарий шаблона, тело правят и в вебе; нет связи — пустая строка.
   */
  fun link(head: String): String {
      val pullRequest = GitHubJson.decode(
          PullRequestBodyResponse.serializer(),
          gitHub.read(
              listOf(
                  "pr",
                  "view",
                  head,
                  "--json",
                  "body",
              ),
          ),
      )
      return pullRequest.body
          .split("\n")
          .map { line -> line.removeSuffix(suffix = "\r") }
          .firstOrNull { line -> LINK.matches(input = line) }
          .orEmpty()
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 4
- [x] Что даёт этот PR — проверено: ни одного `jq` в `PullRequests.kt`; результат для каждого случая совпадает с прежним jq
- [x] Крайние случаи: CRLF, одиночный `\r`, ссылка в середине предложения, нет ссылки
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 5: GitHubFacts читает права на репозиторий через DTO
**Объём:** `M/task/github/RepositoryPermissionsResponse.kt`, `PermissionsDto.kt`, спека и образец, `GitHubFacts.kt` и его спека с данными; ≈ 7 файлов

### Задача 11: RepositoryPermissionsResponse — права на репозиторий
- Создать: `M/task/github/RepositoryPermissionsResponse.kt`, `M/task/github/PermissionsDto.kt` — права текущего пользователя в ответе `gh api repos/{owner}/{repo}`
- Создать: `T/task/github/RepositoryPermissionsResponseSpec.kt`, `R/dto/github/repository_permissions.json`

- [x] 1. Падающий тест
  `R/dto/github/repository_permissions.json`:
  ```json
  {
    "id": 1296269,
    "name": "repo",
    "permissions": {"admin": true, "maintain": true, "pull": true, "push": true, "triage": true}
  }
  ```
  `T/task/github/RepositoryPermissionsResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class RepositoryPermissionsResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/repository_permissions.json",
              expected = RepositoryPermissionsResponse(permissions = PermissionsDto(isAdmin = true)),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositoryPermissionsResponseSpec*'` — падает: `Unresolved reference: RepositoryPermissionsResponse`
- [x] 3. Минимальный код:
  `M/task/github/PermissionsDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Права пользователя на репозиторий; из них нужен только [isAdmin]. */
  @Serializable
  data class PermissionsDto(
      @SerialName("admin")
      val isAdmin: Boolean,
  )
  ```
  `M/task/github/RepositoryPermissionsResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh api repos/{owner}/{repo}`: права. Без токена GitHub их не присылает — [permissions] `null`. */
  @Serializable
  data class RepositoryPermissionsResponse(
      @SerialName("permissions")
      val permissions: PermissionsDto? = null,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositoryPermissionsResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 12: GitHubFacts.getEnvironment на DTO
- Изменить: `M/task/fact/GitHubFacts.kt:8-21,63-67` — права из DTO
- Изменить: `T/task/fact/GitHubFactsSpec.kt:117-129`, `GitHubFactsSpecData.kt:130-131,142-144` — JSON вместо `true`/`false`

- [x] 1. Падающий тест
  `T/task/fact/GitHubFactsSpecData.kt` (заменить существующие `ADMIN`, `NOT_ADMIN`, `makeAdminArgs()`):
  ```kotlin
  const val ADMIN = """{"permissions":{"admin":true}}"""
  const val NOT_ADMIN = """{"permissions":{"admin":false}}"""
  const val NO_PERMISSIONS = "{}"

  fun makeAdminArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}")
  }
  ```
  `T/task/fact/GitHubFactsSpec.kt:119-122`: к набору добавить случай без прав:
  ```kotlin
  case(arg1 = makeNoScopesEnvironment(), arg2 = NO_SCOPES_HEADERS, arg3 = NO_PERMISSIONS),
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([api, repos/{owner}/{repo}, --jq, .permissions.admin])` (мок настроен на новые аргументы, код зовёт старые с `--jq`)
- [x] 3. Минимальный код `M/task/fact/GitHubFacts.kt` (удалить `ADMIN`; импорты `GitHub.Companion.API`, `GitHub.Companion.REPOSITORY`, `GitHubJson`, `RepositoryPermissionsResponse`):
  ```kotlin
  private val ADMIN_ARGS = listOf(API, REPOSITORY)

  // Оба факта читаются всегда: что важнее — права или admin, решает ядро.
  override fun getEnvironment(): EnvironmentFacts {
      val headers = gitHub.read(USER_ARGS)
      val repository = GitHubJson.decode(RepositoryPermissionsResponse.serializer(), gitHub.read(ADMIN_ARGS))
      return EnvironmentFacts(scopes = parseScopes(headers), isAdmin = repository.permissions?.isAdmin == true)
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 5
- [x] Что даёт этот PR — проверено: в `GitHubFacts.kt` нет `--jq`
- [x] Крайние случаи: `admin: false`, ответ без `permissions` → `isAdmin = false`
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 6: Создание вехи читает ссылку через DTO
**Объём:** `M/task/github/MilestoneResponse.kt`, спека и образец, `GitHubActionHandler.kt` и его спека с данными; ≈ 6 файлов

### Задача 13: MilestoneResponse — созданная веха
- Создать: `M/task/github/MilestoneResponse.kt` — ответ `POST …/milestones`
- Создать: `T/task/github/MilestoneResponseSpec.kt`, `R/dto/github/milestone.json`

- [x] 1. Падающий тест
  `R/dto/github/milestone.json`:
  ```json
  {"number": 1, "title": "Этап 1", "html_url": "https://github.com/o/r/milestone/1"}
  ```
  `T/task/github/MilestoneResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class MilestoneResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/milestone.json",
              expected = MilestoneResponse(url = "https://github.com/o/r/milestone/1"),
          )
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*MilestoneResponseSpec*'` — падает: `Unresolved reference: MilestoneResponse`
- [x] 3. Минимальный код `M/task/github/MilestoneResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ на создание вехи: [url] — страница вехи в вебе. */
  @Serializable
  data class MilestoneResponse(
      @SerialName("html_url")
      val url: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*MilestoneResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 14: GitHubActionHandler.createStage на DTO
- Изменить: `M/task/action/GitHubActionHandler.kt:20-21,116-132` — убрать `JQ`, `HTML_URL`; ссылка из DTO
- Изменить: `T/task/action/GitHubActionHandlerSpecData.kt:142,160-190`, `GitHubActionHandlerSpec.kt:255` — ответ вехи JSON-ом

- [x] 1. Падающий тест
  `T/task/action/GitHubActionHandlerSpecData.kt`: в `makeStageCreateArgs()` и `makeStageCreateWithDueArgs()` удалить две последние строки списка (`"--jq"`, `".html_url"`); добавить:
  ```kotlin
  const val STAGE_HANDLER_RESPONSE = """{"number":1,"html_url":"https://github.com/o/r/milestone/1"}"""
  ```
  `T/task/action/GitHubActionHandlerSpec.kt:255`: `every { gitHub.write(args) } returns STAGE_HANDLER_RESPONSE` (ожидание `result shouldBe STAGE_HANDLER_URL` остаётся).
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).write([api, --method, POST, repos/{owner}/{repo}/milestones, …, --jq, .html_url])`
- [x] 3. Минимальный код `M/task/action/GitHubActionHandler.kt` (импорт `MilestoneResponse`):
  ```kotlin
  private fun createStage(action: GitHubAction.CreateStage): String {
      val due = action.due?.let { date -> listOf(FIELD, "due_on=${date}T00:00:00Z") }
          .orEmpty()
      val fields = listOf(
          FIELD,
          "title=${action.title}",
          FIELD,
          "description=${action.description}",
      ) + due
      val create = listOf(
          API,
          METHOD,
          POST,
          MILESTONES,
      )
      val milestone = GitHubJson.decode(MilestoneResponse.serializer(), gitHub.write(create + fields))
      return milestone.url
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка PR 6
- [x] Что даёт этот PR — проверено: в `GitHubActionHandler.kt` нет `--jq`
- [x] Крайние случаи: веха с датой и без — оба аргумента без `--jq` (случаи спеки)
- [x] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 7: Board проверяет видимость элемента через DTO, `listRest` удалён
**Объём:** `M/task/github/ItemNodeDto.kt`, спека и образец, `Board.kt` и его спека с данными, `GitHub.kt` и его спека с данными; ≈ 9 файлов

### Задача 15: ItemNodeDto — элемент доски в REST-списке
- Создать: `M/task/github/ItemNodeDto.kt` — элемент `…/projectsV2/N/items`, от него нужен `node_id`
- Создать: `T/task/github/ItemNodeDtoSpec.kt`, `R/dto/github/item_node.json`

- [ ] 1. Падающий тест
  `R/dto/github/item_node.json`:
  ```json
  {"id": 4001, "node_id": "PVTI_13", "content_type": "Issue"}
  ```
  `T/task/github/ItemNodeDtoSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class ItemNodeDtoSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/item_node.json",
              expected = ItemNodeDto(id = "PVTI_13"),
          )
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*ItemNodeDtoSpec*'` — падает: `Unresolved reference: ItemNodeDto`
- [ ] 3. Минимальный код `M/task/github/ItemNodeDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Элемент доски в REST-списке: [id] — глобальный id (`node_id`), не числовой. */
  @Serializable
  data class ItemNodeDto(
      @SerialName("node_id")
      val id: String,
  )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*ItemNodeDtoSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 16: Board.isVisible на DTO
- Изменить: `M/task/board/Board.kt:126-136` — видимость через `readPages` и `ItemNodeDto`
- Изменить: `T/task/board/BoardSpec.kt:68-109`, `BoardSpecData.kt:8,48-54` — JSON-страницы вместо строк

- [ ] 1. Падающий тест
  `T/task/board/BoardSpecData.kt`: удалить `NODE_IDS_JQ`, `makeHiddenItems()`, `makeVisibleItems()`; добавить:
  ```kotlin
  const val VISIBLE_NODES_JSON = """[[{"node_id":"PVTI_1"},{"node_id":"PVTI_13"}]]"""
  const val HIDDEN_NODES_JSON = """[[{"node_id":"PVTI_1"}]]"""
  ```
  `T/task/board/BoardSpec.kt`: в блоке «добавление: видна с первой проверки» — `every { gitHub.readPages(ITEMS_PATH) } returns VISIBLE_NODES_JSON`, в `verifySequence` последняя строка — `gitHub.readPages(ITEMS_PATH)`. В блоке «…видна с третьей проверки»:
  ```kotlin
  every {
      gitHub.readPages(ITEMS_PATH)
  } returnsMany listOf(
      HIDDEN_NODES_JSON,
      HIDDEN_NODES_JSON,
      VISIBLE_NODES_JSON,
  )
  ```
  и три `gitHub.readPages(ITEMS_PATH)` в `verifySequence` (между ними `pause.sleep(millis = VISIBILITY_PAUSE)` как сейчас). В тесте «не видна» — `every { gitHub.readPages(ITEMS_PATH) } returns HIDDEN_NODES_JSON`.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).listRest(path=…, jq=.[].node_id)`
- [ ] 3. Минимальный код `M/task/board/Board.kt` (импорты `ListSerializer`, `GitHubJson`, `ItemNodeDto`):
  ```kotlin
  private val NODE_PAGES = ListSerializer(ListSerializer(ItemNodeDto.serializer()))

  private fun isVisible(items: String, itemId: String): Boolean {
      repeat(times = VISIBILITY_CHECKS) { attempt ->
          if (itemId in readNodeIds(items)) {
              return true
          }
          if (attempt < VISIBILITY_CHECKS - 1) {
              pause.sleep(VISIBILITY_PAUSE_MS)
          }
      }
      return false
  }

  private fun readNodeIds(items: String): List<String> {
      return GitHubJson.decode(NODE_PAGES, gitHub.readPages(items))
          .flatten()
          .map { node -> node.id }
  }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 17: удалить GitHub.listRest
- Изменить: `M/task/github/GitHub.kt:20-24,95-98,123-137` — удалить `listRest`, поправить KDoc
- Изменить: `T/task/github/GitHubSpec.kt:107-116,148-151`, `GitHubSpecData.kt:12,86-88,154-156` — убрать тесты и данные `listRest`
- Тест: «красный» шаг — компиляция тестов после удаления кода; новых тестов нет (удаляемый код тестируется только удаляемыми тестами)

- [ ] 1. Удалить код: в `GitHub.kt` функцию `listRest` (`:123-137`); KDoc класса (`:20-24`) заменить на:
  ```kotlin
  /**
   * Вызовы `gh`. Чтение при временном сбое (`5xx`, сеть) повторяется один раз, запись — нет: она могла пройти. Списки
   * читаются только [readPages] и [listGraphql] — целиком, постранично: доска бывает больше 100 элементов, а у
   * `gh … list` по умолчанию 30.
   */
  ```
  KDoc `readPages` (`:95-98`) заменить на:
  ```kotlin
  /** Все страницы REST-списка [path] одним JSON — массив страниц (`--paginate --slurp`), для разбора в DTO. */
  ```
- [ ] 2. Запустить `./gradlew :adapters:compileTestKotlin` — падает: `Unresolved reference: listRest` только в `GitHubSpec.kt` (`:110`, `:150`); в другом файле — вызов остался, вернуться к задаче 16
- [ ] 3. Удалить тесты и данные: из `GitHubSpec.kt` блок `given(name = "REST-список") { … }` (`:107-116`) и случай `shouldReturnTest(emptyList<String>()) { … listRest … }` (`:148-151`); из `GitHubSpecData.kt` — `NUMBERS_JQ`, `makeRestListCommand()`, `makeEmptyResult()`, если после этого их нет в файлах (`grep -rn 'NUMBERS_JQ\|makeRestListCommand\|makeEmptyResult' scripts/adapters/src/test` — пусто). `OPEN_ISSUES_PATH` остаётся — его использует набор «все страницы».
- [ ] 4. Запустить `./gradlew :adapters:test` — `BUILD SUCCESSFUL`; `grep -rn 'listRest' scripts/adapters/src` — пусто
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (покрытие ≥ 98)
- [ ] 6. Коммит — код и тесты вместе

### Приёмка PR 7
- [ ] Что даёт этот PR — проверено: `listRest` нигде не вызывается и удалён; `isVisible` читает `readPages`
- [ ] Крайние случаи: видна с 1-й и с 3-й проверки, не видна — три чтения и две паузы (случаи спеки)
- [ ] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 8: Board.item читает элементы доски задачи через DTO
**Объём:** `M/task/github/IssueItemsDto.kt`, `IssueProjectItemsDto.kt`, `BoardItemDto.kt`, `ItemProjectDto.kt`, `ItemStatusDto.kt`, спека, образец, `Board.kt` и его спека с данными; ≈ 10 файлов

### Задача 18: IssueItemsDto и вложенные — элементы доски задачи
- Создать: `M/task/github/IssueItemsDto.kt` (поля запроса: `node`), `IssueProjectItemsDto.kt` (`projectItems`), `BoardItemDto.kt` (элемент), `ItemProjectDto.kt` (доска и поле Status), `ItemStatusDto.kt` (значение статуса)
- Создать: `T/task/github/IssueItemsDtoSpec.kt`, `R/dto/github/issue_board_items.json`
- Переиспользуются: `NodesDto`, `StatusFieldDto`, `StatusOptionDto`, `GraphqlResponse`

- [ ] 1. Падающий тест
  `R/dto/github/issue_board_items.json` (одна страница `--slurp`, значения абстрактные):
  ```json
  {
    "data": {
      "node": {
        "projectItems": {
          "nodes": [
            {
              "id": "PVTI_13",
              "project": {
                "id": "PVT_10",
                "field": {
                  "id": "PVTSSF_status",
                  "options": [
                    {"id": "b1", "name": "Backlog", "color": "GRAY", "description": ""},
                    {"id": "g1", "name": "Groomed", "color": "BLUE", "description": ""}
                  ]
                }
              },
              "fieldValueByName": {"name": "Groomed"}
            }
          ],
          "pageInfo": {"hasNextPage": false, "endCursor": "MQ"}
        }
      }
    }
  }
  ```
  `T/task/github/IssueItemsDtoSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class IssueItemsDtoSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/issue_board_items.json",
              expected = GraphqlResponse(
                  data = IssueItemsDto(
                      node = IssueProjectItemsDto(
                          projectItems = NodesDto(
                              nodes = listOf(
                                  BoardItemDto(
                                      id = "PVTI_13",
                                      project = ItemProjectDto(
                                          id = "PVT_10",
                                          field = StatusFieldDto(
                                              options = listOf(
                                                  StatusOptionDto(
                                                      name = "Backlog",
                                                      color = "GRAY",
                                                      description = "",
                                                      id = "b1",
                                                  ),
                                                  StatusOptionDto(
                                                      name = "Groomed",
                                                      color = "BLUE",
                                                      description = "",
                                                      id = "g1",
                                                  ),
                                              ),
                                              id = "PVTSSF_status",
                                          ),
                                      ),
                                      status = ItemStatusDto(name = "Groomed"),
                                  ),
                              ),
                          ),
                      ),
                  ),
              ),
          )
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*IssueItemsDtoSpec*'` — падает: `Unresolved reference: IssueItemsDto`
- [ ] 3. Минимальный код (пакет `io.github.nakulov.standards.task.github`, импорты `SerialName`, `Serializable`):
  `IssueItemsDto.kt`:
  ```kotlin
  /** Поля запроса элементов доски задачи. */
  @Serializable
  data class IssueItemsDto(
      @SerialName("node")
      val node: IssueProjectItemsDto,
  )
  ```
  `IssueProjectItemsDto.kt`:
  ```kotlin
  /** Задача и её элементы на досках: по одному на доску. */
  @Serializable
  data class IssueProjectItemsDto(
      @SerialName("projectItems")
      val projectItems: NodesDto<BoardItemDto>,
  )
  ```
  `BoardItemDto.kt`:
  ```kotlin
  /** Элемент задачи на доске; [status] `null` — статус не выставлен. */
  @Serializable
  data class BoardItemDto(
      @SerialName("id")
      val id: String,
      @SerialName("project")
      val project: ItemProjectDto,
      @SerialName("fieldValueByName")
      val status: ItemStatusDto? = null,
  )
  ```
  `ItemProjectDto.kt`:
  ```kotlin
  /** Доска элемента и её поле Status; [field] `null` — поля Status нет. */
  @Serializable
  data class ItemProjectDto(
      @SerialName("id")
      val id: String,
      @SerialName("field")
      val field: StatusFieldDto? = null,
  )
  ```
  `ItemStatusDto.kt`:
  ```kotlin
  /** Значение статуса элемента: поле не одиночного выбора GitHub отдаёт пустым объектом — [name] `null`. */
  @Serializable
  data class ItemStatusDto(
      @SerialName("name")
      val name: String? = null,
  )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*IssueItemsDtoSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 19: Board.item на DTO
- Изменить: `M/task/board/Board.kt:9-13,24-25,42-60,138-143` — запрос с `color description`, чтение страницами, `toBoardItem`; убрать `ITEM_IDS`, `OPTION_SEPARATOR`, `ITEMS_JQ`, `parseOptions`
- Изменить: `T/task/board/BoardSpec.kt:35-50,57-109`, `BoardSpecData.kt` — JSON-страницы и аргументы запроса

- [ ] 1. Падающий тест
  `T/task/board/BoardSpecData.kt`: удалить `makeVariables()`, `makeItemRows()`, `makeTwoRows()`; добавить (строка запроса — копия `ITEMS_QUERY` из `Board.kt`, как в `BoardSetupFactsSpecData`):
  ```kotlin
  const val BOARD_ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
      "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
      "... on ProjectV2SingleSelectField{id options{id name color description}}}} " +
      "fieldValueByName(name:\"Status\"){... on ProjectV2ItemFieldSingleSelectValue{name}}} " +
      "pageInfo{hasNextPage endCursor}}}}}"
  const val BOARD_OPTIONS_JSON =
      """[{"id":"b1","name":"Backlog","color":"GRAY","description":""},""" +
          """{"id":"g1","name":"Groomed","color":"BLUE","description":""},""" +
          """{"id":"p1","name":"In progress","color":"YELLOW","description":""},""" +
          """{"id":"r1","name":"In review","color":"PURPLE","description":""},""" +
          """{"id":"d1","name":"Done","color":"GREEN","description":""}]"""
  const val ITEM_HEAD =
      """{"id":"PVTI_13","project":{"id":"PVT_10","field":{"id":"PVTSSF_status","options":""" +
          BOARD_OPTIONS_JSON + "}}"
  const val ITEM_JSON = ITEM_HEAD + ""","fieldValueByName":{"name":"Groomed"}}"""
  const val ITEM_NO_STATUS_JSON = ITEM_HEAD + ""","fieldValueByName":null}"""
  const val ITEM_PAGE_JSON = """{"data":{"node":{"projectItems":{"nodes":[""" + ITEM_JSON + """]}}}}"""
  const val ITEMS_JSON = "[$ITEM_PAGE_JSON]"
  const val TWO_ITEMS_JSON = "[$ITEM_PAGE_JSON,$ITEM_PAGE_JSON]"
  const val NO_ITEMS_JSON = """[{"data":{"node":{"projectItems":{"nodes":[]}}}}]"""
  const val NO_STATUS_ITEMS_JSON =
      """[{"data":{"node":{"projectItems":{"nodes":[""" + ITEM_NO_STATUS_JSON + """]}}}}]"""

  fun makeItemArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--paginate",
          "--slurp",
          "-f",
          "query=$BOARD_ITEMS_QUERY",
          "-F",
          "id=I_issue13",
      )
  }

  fun makeItem(): BoardItem {
      return makeBoardItem(status = "Groomed")
  }

  fun makeItemWithoutStatus(): BoardItem {
      return makeBoardItem(status = "")
  }

  private fun makeBoardItem(status: String): BoardItem {
      return BoardItem(
          id = "PVTI_13",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = status,
          options = mapOf(
              "Backlog" to "b1",
              "Groomed" to "g1",
              "In progress" to "p1",
              "In review" to "r1",
              "Done" to "d1",
          ),
      )
  }
  ```
  (прежнюю `makeItem()` удалить.) `T/task/board/BoardSpec.kt`: четыре случая `item` и места `add`:
  ```kotlin
  shouldReturnTest(makeItem()) {
      every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
      board.item(issue = ISSUE, nodeId = NODE_ID)
  }

  shouldReturnTest(makeItemWithoutStatus()) {
      every { gitHub.read(makeItemArgs()) } returns NO_STATUS_ITEMS_JSON
      board.item(issue = ISSUE, nodeId = NODE_ID)
  }

  shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
      every { gitHub.read(makeItemArgs()) } returns NO_ITEMS_JSON
      board.item(issue = ISSUE, nodeId = NODE_ID)
  }

  shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_BOARDS_MESSAGE) {
      every { gitHub.read(makeItemArgs()) } returns TWO_ITEMS_JSON
      board.item(issue = ISSUE, nodeId = NODE_ID)
  }
  ```
  В блоках `add`: каждую заглушку `every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()` заменить на `every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON`; в `verifySequence` строку `gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables())` — на `gitHub.read(makeItemArgs())`; в тесте «403» — `… returns NO_ITEMS_JSON`.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).listGraphql(query=…, jq=…, variables={id=I_issue13})`
- [ ] 3. Минимальный код `M/task/board/Board.kt` (импорты `ListSerializer`, `GitHubJson`, `GraphqlResponse`, `IssueItemsDto`, `BoardItemDto`, `readGraphqlPages`):
  ```kotlin
  private const val ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
      "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
      "... on ProjectV2SingleSelectField{id options{id name color description}}}} " +
      "fieldValueByName(name:\"Status\"){... on ProjectV2ItemFieldSingleSelectValue{name}}} " +
      "pageInfo{hasNextPage endCursor}}}}}"
  private val ITEM_PAGES = ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))

  /** Элемент задачи [issue] с глобальным id [nodeId]; задача должна быть ровно на одной доске. */
  fun item(issue: Int, nodeId: String): BoardItem {
      val pages = GitHubJson.decode(ITEM_PAGES, gitHub.readGraphqlPages(ITEMS_QUERY, mapOf("id" to nodeId)))
      val items = pages.flatMap { page ->
          page.data
              .node
              .projectItems
              .nodes
      }
      if (items.size != 1) {
          val reason = if (items.isEmpty()) "не на доске — добавьте её на доску проекта" else "на нескольких досках"
          throw TaskError.Refusal(message = "#$issue $reason")
      }
      return toBoardItem(items.first())
  }

  private fun toBoardItem(item: BoardItemDto): BoardItem {
      val field = item.project.field
      val options = field?.options
          .orEmpty()
          .associate { option -> option.name to option.id.orEmpty() }
      return BoardItem(
          id = item.id,
          projectId = item.project.id,
          fieldId = field?.id.orEmpty(),
          status = item.status?.name.orEmpty(),
          options = options,
      )
  }
  ```
  Удалить `ITEM_IDS`, `OPTION_SEPARATOR`, `ITEMS_JQ`, `parseOptions`; `TAB` остаётся (его использует `itemsPath` до PR 10).
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка PR 8
- [ ] Что даёт этот PR — проверено: `item` не содержит `ITEMS_JQ`, `;`/`=`-разбора вариантов; живой запрос с `color description` принят GitHub (проверено при плане)
- [ ] Крайние случаи: нет статуса (`null`) → `""`; ни одной доски; две доски (две страницы); `field` без `id`
- [ ] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 9: Board находит доску репозитория через DTO
**Объём:** `M/task/github/ProjectsDto.kt`, `ProjectsRepositoryDto.kt`, `ProjectRefDto.kt`, `ProjectOwnerDto.kt`, спека, образец, `Board.kt` и его спека с данными; ≈ 9 файлов

### Задача 20: ProjectsDto и вложенные — доски репозитория
- Создать: `M/task/github/ProjectsDto.kt` (поля запроса: `repository`), `ProjectsRepositoryDto.kt` (`projectsV2`), `ProjectRefDto.kt` (номер и владелец), `ProjectOwnerDto.kt` (`__typename`, `login`)
- Создать: `T/task/github/ProjectsDtoSpec.kt`, `R/dto/github/repository_projects.json`
- Переиспользуется: `NodesDto`, `GraphqlResponse`

- [ ] 1. Падающий тест
  `R/dto/github/repository_projects.json`:
  ```json
  {
    "data": {
      "repository": {
        "projectsV2": {
          "nodes": [{"number": 10, "owner": {"__typename": "User", "login": "owner"}}],
          "pageInfo": {"hasNextPage": false, "endCursor": "MQ"}
        }
      }
    }
  }
  ```
  `T/task/github/ProjectsDtoSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class ProjectsDtoSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/repository_projects.json",
              expected = GraphqlResponse(
                  data = ProjectsDto(
                      repository = ProjectsRepositoryDto(
                          projects = NodesDto(
                              nodes = listOf(
                                  ProjectRefDto(
                                      number = 10,
                                      owner = ProjectOwnerDto(typename = "User", login = "owner"),
                                  ),
                              ),
                          ),
                      ),
                  ),
              ),
          )
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*ProjectsDtoSpec*'` — падает: `Unresolved reference: ProjectsDto`
- [ ] 3. Минимальный код (пакет `io.github.nakulov.standards.task.github`, импорты `SerialName`, `Serializable`):
  `ProjectsDto.kt`:
  ```kotlin
  /** Поля запроса досок, связанных с репозиторием. */
  @Serializable
  data class ProjectsDto(
      @SerialName("repository")
      val repository: ProjectsRepositoryDto,
  )
  ```
  `ProjectsRepositoryDto.kt`:
  ```kotlin
  /** Репозиторий и связанные с ним доски [projects] — одна страница. */
  @Serializable
  data class ProjectsRepositoryDto(
      @SerialName("projectsV2")
      val projects: NodesDto<ProjectRefDto>,
  )
  ```
  `ProjectRefDto.kt`:
  ```kotlin
  /** Доска: [number] и владелец — из них строится REST-путь `<orgs|users>/<логин>/projectsV2/<номер>`. */
  @Serializable
  data class ProjectRefDto(
      @SerialName("number")
      val number: Int,
      @SerialName("owner")
      val owner: ProjectOwnerDto,
  )
  ```
  `ProjectOwnerDto.kt`:
  ```kotlin
  /** Владелец доски: [typename] — `Organization` или `User`. */
  @Serializable
  data class ProjectOwnerDto(
      @SerialName("__typename")
      val typename: String,
      @SerialName("login")
      val login: String,
  )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*ProjectsDtoSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 21: Board.itemsPath читает доски через DTO
- Изменить: `M/task/board/Board.kt:12,18-19,109-124` — убрать `PROJECTS_JQ`; доски страницами, путь собирается по `__typename`
- Изменить: `T/task/board/BoardSpec.kt:24-27,68-109,111-113`, `BoardSpecData.kt` — JSON-страницы и аргументы запроса досок

- [ ] 1. Падающий тест
  `T/task/board/BoardSpecData.kt`: удалить `makeProjectRows()`, `makeRepoVariables()`; добавить:
  ```kotlin
  const val BOARD_PROJECTS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
      "repository(owner:\$owner,name:\$name){projectsV2(first:20,after:\$endCursor){nodes{number " +
      "owner{__typename ... on User{login} ... on Organization{login}}} pageInfo{hasNextPage endCursor}}}}"
  const val ORG_ITEMS_PATH = "orgs/org/projectsV2/10/items"
  const val SEVERAL_LINKED_BOARDS_MESSAGE =
      "у репозитория несколько связанных досок — свяжите с репозиторием одну доску"
  const val PROJECTS_JSON =
      """[{"data":{"repository":{"projectsV2":{"nodes":""" +
          """[{"number":10,"owner":{"__typename":"User","login":"owner"}}]}}}}]"""
  const val ORG_PROJECTS_JSON =
      """[{"data":{"repository":{"projectsV2":{"nodes":""" +
          """[{"number":10,"owner":{"__typename":"Organization","login":"org"}}]}}}}]"""
  const val TWO_PROJECTS_JSON =
      """[{"data":{"repository":{"projectsV2":{"nodes":""" +
          """[{"number":10,"owner":{"__typename":"User","login":"owner"}},""" +
          """{"number":11,"owner":{"__typename":"User","login":"owner"}}]}}}}]"""
  const val NO_PROJECTS_JSON = """[{"data":{"repository":{"projectsV2":{"nodes":[]}}}}]"""

  fun makeProjectsArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--paginate",
          "--slurp",
          "-f",
          "query=$BOARD_PROJECTS_QUERY",
          "-F",
          "owner=owner",
          "-F",
          "name=repo",
      )
  }

  fun makeOrgAddArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          ORG_ITEMS_PATH,
          "-f",
          "type=Issue",
          "-F",
          "id=9013",
      )
  }
  ```
  `T/task/board/BoardSpec.kt`: верхний мок —
  ```kotlin
  val gitHub = mockk<GitHub> {
      every { read(makeRepoArgs()) } returns "owner\trepo"
      every { read(makeProjectsArgs()) } returns PROJECTS_JSON
  }
  ```
  (строка `read(makeRepoArgs())` пока прежняя; её меняет PR 10). В `verifySequence` блоков `add` строку `gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables())` заменить на `gitHub.read(makeProjectsArgs())`. Тест «нет связанной доски»: `every { gitHub.read(makeProjectsArgs()) } returns NO_PROJECTS_JSON`. Новые случаи:
  ```kotlin
  shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_LINKED_BOARDS_MESSAGE) {
      every { gitHub.read(makeProjectsArgs()) } returns TWO_PROJECTS_JSON
      board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
  }

  shouldReturnTest(makeItem()) {
      every { gitHub.read(makeProjectsArgs()) } returns ORG_PROJECTS_JSON
      every { gitHub.write(makeOrgAddArgs()) } returns ""
      every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
      every { gitHub.readPages(ORG_ITEMS_PATH) } returns VISIBLE_NODES_JSON
      board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
  }
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).listGraphql(query=…, jq=…, variables={owner=owner, name=repo})`
- [ ] 3. Минимальный код `M/task/board/Board.kt` (удалить `PROJECTS_JQ`; импорты `ProjectsDto`, `ProjectRefDto`):
  ```kotlin
  private const val ORGANIZATION = "Organization"
  private val PROJECT_PAGES = ListSerializer(GraphqlResponse.serializer(ProjectsDto.serializer()))

  private fun itemsPath(): String {
      val repository = gitHub.read(
          listOf(
              "repo",
              "view",
              "--json",
              "owner,name",
              "--jq",
              REPO_JQ,
          ),
      )
      val project = readProject(repository)
      val kind = if (project.owner.typename == ORGANIZATION) "orgs" else "users"
      return "$kind/${project.owner.login}/projectsV2/${project.number}/items"
  }

  private fun readProject(repository: String): ProjectRefDto {
      val (owner, name) = repository.split(TAB)
      val variables = mapOf("owner" to owner, "name" to name)
      val pages = GitHubJson.decode(PROJECT_PAGES, gitHub.readGraphqlPages(PROJECTS_QUERY, variables))
      val projects = pages.flatMap { page ->
          page.data
              .repository
              .projects
              .nodes
      }
      if (projects.size != 1) {
          val reason = if (projects.isEmpty()) "нет связанной доски" else "несколько связанных досок"
          throw TaskError.Refusal(message = "у репозитория $reason — свяжите с репозиторием одну доску")
      }
      return projects.first()
  }
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка PR 9
- [ ] Что даёт этот PR — проверено: `itemsPath` не содержит `PROJECTS_JQ`; ни одного вызова `listGraphql` в `Board.kt`
- [ ] Крайние случаи: доска организации (`orgs/…`), ни одной доски, несколько досок (тексты отказов прежние)
- [ ] Полный набор тестов зелёный: `./gradlew :adapters:check`

## PR 10: Board читает репозиторий через DTO, `listGraphql` удалён
**Объём:** `M/task/github/RepositoryNameResponse.kt`, `OwnerLoginDto.kt`, спека, образец, `Board.kt` и его спека с данными, `GitHub.kt` и его спека с данными; ≈ 10 файлов

### Задача 22: RepositoryNameResponse — владелец и имя репозитория
- Создать: `M/task/github/RepositoryNameResponse.kt`, `M/task/github/OwnerLoginDto.kt` — ответ `gh repo view --json owner,name`
- Создать: `T/task/github/RepositoryNameResponseSpec.kt`, `R/dto/github/repository_name.json`

- [ ] 1. Падающий тест
  `R/dto/github/repository_name.json`:
  ```json
  {"name": "repo", "owner": {"id": "MDQ6VXNlcjE5NTUzODMz", "login": "owner"}}
  ```
  `T/task/github/RepositoryNameResponseSpec.kt` (импорты как в задаче 1):
  ```kotlin
  class RepositoryNameResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(
              resource = "dto/github/repository_name.json",
              expected = RepositoryNameResponse(owner = OwnerLoginDto(login = "owner"), name = "repo"),
          )
      }
  })
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*RepositoryNameResponseSpec*'` — падает: `Unresolved reference: RepositoryNameResponse`
- [ ] 3. Минимальный код (пакет `io.github.nakulov.standards.task.github`):
  `OwnerLoginDto.kt`:
  ```kotlin
  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Владелец репозитория: нужен только [login]. */
  @Serializable
  data class OwnerLoginDto(
      @SerialName("login")
      val login: String,
  )
  ```
  `RepositoryNameResponse.kt`:
  ```kotlin
  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ `gh repo view --json owner,name`. */
  @Serializable
  data class RepositoryNameResponse(
      @SerialName("owner")
      val owner: OwnerLoginDto,
      @SerialName("name")
      val name: String,
  )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*RepositoryNameResponseSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 23: Board читает репозиторий на DTO, удалить GitHub.listGraphql
- Изменить: `M/task/board/Board.kt:12-14,109-125` — убрать `TAB`, `REPO_JQ`; репозиторий через DTO
- Изменить: `T/task/board/BoardSpec.kt:24-27`, `BoardSpecData.kt` — JSON вместо `owner\trepo`
- Изменить: `M/task/github/GitHub.kt:20-24,139-161,182-185` — удалить `listGraphql` и `lines`, поправить KDoc
- Изменить: `T/task/github/GitHubSpec.kt:129-146`, `GitHubSpecData.kt:8-9,125-152` — убрать тесты и данные `listGraphql`

- [ ] 1. Падающий тест
  `T/task/board/BoardSpecData.kt` (заменить существующую `makeRepoArgs()`):
  ```kotlin
  const val REPO_JSON = """{"name":"repo","owner":{"login":"owner"}}"""

  fun makeRepoArgs(): List<String> {
      return listOf(
          "repo",
          "view",
          "--json",
          "owner,name",
      )
  }
  ```
  `T/task/board/BoardSpec.kt:24-27`: `every { read(makeRepoArgs()) } returns REPO_JSON`.
  `T/task/github/GitHubSpec.kt`: удалить блок `given(name = "GraphQL-список") { … }` (`:129-142`) и случай `shouldThrowWithMessageTest<IllegalArgumentException>(message = UNPAGED_QUERY_MESSAGE) { … listGraphql … }` (`:144-146`); `GitHubSpecData.kt` — `UNPAGED_QUERY`, `UNPAGED_QUERY_MESSAGE`, `makePagedQuery()`, `makeGraphqlListCommand()`, `makeIdsResult()`, `makeIds()`, если после этого их нет в файлах (`grep -rn` по именам в `scripts/adapters/src/test` — пусто; импорты `IllegalArgumentException`-случая — убрать, если не нужны).
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — падает: `MockKException: no answer found for: GitHub(#…).read([repo, view, --json, owner,name, --jq, …])`
- [ ] 3. Минимальный код
  `M/task/board/Board.kt` (удалить `TAB`, `REPO_JQ`; `readProject` берёт `RepositoryNameResponse`):
  ```kotlin
  private fun itemsPath(): String {
      val repository = GitHubJson.decode(
          RepositoryNameResponse.serializer(),
          gitHub.read(
              listOf(
                  "repo",
                  "view",
                  "--json",
                  "owner,name",
              ),
          ),
      )
      val project = readProject(repository)
      val kind = if (project.owner.typename == ORGANIZATION) "orgs" else "users"
      return "$kind/${project.owner.login}/projectsV2/${project.number}/items"
  }

  private fun readProject(repository: RepositoryNameResponse): ProjectRefDto {
      val variables = mapOf("owner" to repository.owner.login, "name" to repository.name)
      val pages = GitHubJson.decode(PROJECT_PAGES, gitHub.readGraphqlPages(PROJECTS_QUERY, variables))
      val projects = pages.flatMap { page ->
          page.data
              .repository
              .projects
              .nodes
      }
      if (projects.size != 1) {
          val reason = if (projects.isEmpty()) "нет связанной доски" else "несколько связанных досок"
          throw TaskError.Refusal(message = "у репозитория $reason — свяжите с репозиторием одну доску")
      }
      return projects.first()
  }
  ```
  `M/task/github/GitHub.kt`: удалить `listGraphql` (`:139-161`) и `lines` (`:182-185`); KDoc класса:
  ```kotlin
  /**
   * Вызовы `gh`. Чтение при временном сбое (`5xx`, сеть) повторяется один раз, запись — нет: она могла пройти. Списки
   * читаются только [readPages] и [readGraphqlPages] — целиком, постранично: доска бывает больше 100 элементов, а у
   * `gh … list` по умолчанию 30.
   */
  ```
- [ ] 4. Запустить `./gradlew :adapters:test` — `BUILD SUCCESSFUL`; `grep -rn -e '"--jq"' -e '@tsv' -e 'split(TAB)' -e 'listRest' -e 'listGraphql' -e 'LINK_JQ' scripts/adapters/src` — пусто
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (покрытие ≥ 98)
- [ ] 6. Коммит — код и тесты вместе

### Приёмка PR 10
- [ ] Что даёт этот PR — проверено: из `:adapters` ушли последние `--jq` и оба `list…`-помощника
- [ ] Крайние случаи: репозиторий с владельцем-организацией разбирается так же (поле `login`)
- [ ] Полный набор тестов зелёный: `./gradlew build`
- [ ] Критерии цели из «Обзора» — по пунктам:
  - `grep` из шага 4 — пусто;
  - случаи с табуляцией и переводом строки в теле (`IssuesSpec`, `IssueBodyResponseSpec`), запятой в имени метки (`IssuesSpec`, `IssueStateResponseSpec`), `;`/`=` в имени варианта статуса (задача 19: вариант разбирается списком) — зелёные;
  - ответ не по формату — `TaskError.Failure` (`IssuesSpec`);
  - покрытие `:adapters` ≥ 98.
- [ ] Документация: `scripts/ARCHITECTURE.md` не меняется — зависимостей и модулей не прибавилось

## Открыто
- Нет.

## После завершения
- Ручная проверка: на тестовой задаче выполнить `task new` — «#N создана → Backlog», затем `task start N <slug>` — карточка уходит в In progress; в обеих командах нет ошибок «ответ не по формату».
- Обновить тело задачи #219 под результат.

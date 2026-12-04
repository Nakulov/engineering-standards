# Доска по схеме ядра

**Цель:** шаг `setup` «доска» работает по схеме ядра «спросить → решить → выполнить»: доска создаётся за несколько проходов, прерванный запуск сходится, чужая доска не привязывается.
**Архитектура:** факты доски собирает свой порт `BoardSetupFactSource` (сборщик `BoardSetupFacts` в `:adapters`, ответы `gh api graphql` — DTO), решение — чистая `decideBoardSetup()` в `:core`, изменения — действия `BoardAction` (`CopyBoard`, `LinkBoard`, `UpdateStatusOptions`) через `BoardActionHandler`. Режим и повтор проходов — общий исполнитель `setup`. Старый `BoardSetup` удаляется.
**Стек:** Kotlin, kotlinx.serialization (`GitHubJson`), Kotest + KotestKit, mockk, Jimfs, Dagger 2.

---

## Ограничения
- Не трогать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt` — доска команд `task` и её `--jq` переводит #219.
- Не трогать: `SetupEntry.Legacy`, `Setup`, `Finding`, `Launch.getScratchDirectory()`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt` — старый `setup` удаляет #227; после этой задачи у `getScratchDirectory()` не остаётся вызовов в рабочем коде, а комментарий `SetupSpecData.kt:6–7` называет удалённую `BoardSetupSpec` — файл уходит в #227, а правка вывела бы PR 7 за лимит в 10 файлов. Исключение — `FindingSpec` и `FindingSpecData.kt` (задача 9): новые файлы, `Finding` не меняется; решение пользователя после падения `koverVerify` — порог `:scripts` не снижается, покрытие добирается тестами.
- `@Suppress` — только с согласия пользователя (KT-DOC-7): нарушение detekt исправляется в коде.
- Ответы `gh api` разбирает `GitHubJson`; объект `Json` файла `.claude/settings.json` (#223) не используется.
- Порог `:core` — 100 %, `:adapters` — 99 % (`scripts/ARCHITECTURE.md`): не снижается.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: порт фактов доски и сборщик на DTO, чистое решение `decideBoardSetup()`, разбор `board.yml` в `:core`, три действия доски и их обработчик, GraphQL-аналог `readPages`; шаг в `SetupModule` — `createBoardEntry()` вместо `Legacy(BoardSetup(…))`.
- Какую проблему решает: `BoardSetup` создаёт доску и привязывает её одной функцией — прерванный запуск оставляет несвязанную копию, повторный её не находит и делает вторую; тесты — на моках `GitHub`, ответы — `--jq` и табуляции.
- Как встраивается: как шаги «настройки», «защита», «метки» (#267, #274, #278) — порт фактов, `decide…`, действия в `GitHubAction`, обработчик области.
- Критерии цели:
  - спеки `decideBoardSetup` и `parseBoardTemplate` зелёные без моков: доски нет, прерванный запуск, две несвязанные копии, копия с карточками, шаблон и чужие доски — не кандидаты;
  - спеки `BoardActionHandler` и ветки `BoardAction` в `GitHubActionHandler` зелёные;
  - `BoardSetup.kt`, `BoardSetupSpec.kt`, `BoardSetupSpecData.kt` удалены;
  - `./gradlew build` зелёный;
  - `task setup` в репозитории без доски: проход 1 — копия, проход 2 — связь, повторный запуск — `[ok] доска`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/BoardSetup.kt` — старый шаг: запросы, копия + связь в одной функции, тело через `scratch`; удаляется
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:56–78` — `BoardSetup.parse`, `scratch`, `Legacy(BoardSetup(…))`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:3–5` — «новая область — свой порт»
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:82` — `RepositorySetupAction`; `BoardAction` — рядом, не под ним: маршрут `GitHubActionHandler.kt:35` увёл бы его в `RepositorySetupActionHandler`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/Status.kt` — перечень статусов стандарта
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:90,99,143` — `write(args, input)`, `readPages` (REST), `listGraphql` (`--jq`); в классе 11 функций — порог detekt `TooManyFunctions` (`allowedFunctionsPerClass = 11`, detekt 2.0.0-alpha.6)
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:177` — `readLabelsTemplate()`: образец чтения шаблона из установки
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/LabelActionHandler.kt` — образец обработчика своей области
  - `templates/github/board.yml` — доска-шаблон: `owner`, `number`
- Паттерны: `LabelFacts.kt` — данные фактов + разбор шаблона в `companion` + `decide…` расширением; `RulesetRequestSpec` — DTO запроса через `withJson(json = GitHubJson.format)`; `RepositorySetupFactsSpec` — сборщик на `mockk<GitHub>` и Jimfs (`makeFactsFileSystem`, `makeFactsLaunch`, `makeFactsFile`, `makeFactsFolder` из `FileFactsSpecData.kt`).
- Зависимости: `GitHub.write(args, input)` уже есть (#262); `kotlinx-serialization-json` в `:adapters` уже есть (#223).

## Структура файлов

Отвечает за тело запроса вариантов поля Status (PR 1):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionDto.kt` — вариант поля Status в ответе и теле; `id = null` в тело не пишется
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionsVariablesDto.kt` — переменные мутации `updateProjectV2Field`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionsRequest.kt` — тело `gh api graphql --input -`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/StatusOptionsRequestSpec.kt`, `scripts/adapters/src/test/resources/dto/github/status_options_request.json` — кодирование тела

Отвечает за действия доски (PR 2):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/StatusOption.kt` — вариант поля Status в ядре
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:220` — `sealed interface BoardAction` с тремя действиями
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — `describe()`, `report()`, `isDestructive` трёх действий
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BoardActionHandler.kt` — три мутации; вход: `perform(action: BoardAction)`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BoardActionHandlerSpec.kt`, `BoardActionHandlerSpecData.kt` — аргументы мутаций, тело точной строкой
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:26,35` — ветка `is BoardAction`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — случай ветки

Отвечает за решение доски (PR 3):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardTemplateAddress.kt` — владелец и номер шаблона из `board.yml`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardTemplate.kt` — шаблон на GitHub: id и включённые workflow
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/LinkedBoard.kt` — доска, связанная с репозиторием
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StatusField.kt` — поле Status и его варианты
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/OwnerBoard.kt` — доска владельца — кандидат на связь
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardFacts.kt` — факты доски, `parseBoardTemplate(text, file)`, `decideBoardSetup(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BoardFactsSpec.kt`, `BoardFactsSpecData.kt` — разбор и решение

Отвечает за чтение GraphQL-списка (PR 4):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/ReadGraphqlPages.kt` — расширение `GitHub.readGraphqlPages(query, variables): String`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/ReadGraphqlPagesSpec.kt`, `ReadGraphqlPagesSpecData.kt` — аргументы `gh`, запрос без страниц

Отвечает за разбор ответа «доски репозитория» (PR 5):
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GraphqlResponse.kt` — ответ `gh api graphql`: `data`
- Создать: `…/task/github/NodesDto.kt` — связь GraphQL: `nodes`
- Создать: `…/task/github/NodeIdDto.kt` — узел, от которого нужен только id
- Создать: `…/task/github/RepositoryBoardsDto.kt` — поля запроса досок репозитория
- Создать: `…/task/github/BoardRepositoryDto.kt` — репозиторий, владелец, связанные доски
- Создать: `…/task/github/LinkedBoardDto.kt` — связанная доска
- Создать: `…/task/github/StatusFieldDto.kt` — поле Status
- Создать: `…/task/github/WorkflowDto.kt` — workflow доски
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/repository_boards.json` — разбор ответа

Отвечает за разбор ответов «шаблон» и «доски владельца» (PR 6):
- Создать: `…/task/github/OwnerDataDto.kt` — поля запроса по владельцу
- Создать: `…/task/github/TemplateOwnerDto.kt` — владелец доски-шаблона
- Создать: `…/task/github/TemplateBoardDto.kt` — доска-шаблон
- Создать: `…/task/github/BoardOwnerDto.kt` — владелец и его доски
- Создать: `…/task/github/OwnerBoardDto.kt` — доска владельца
- Создать: `…/task/github/TotalCountDto.kt` — `totalCount` связи GraphQL
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt`; создать `scripts/adapters/src/test/resources/dto/github/template_board.json`, `owner_boards.json` — разбор ответов

Отвечает за шаг «доска» в графе (PR 7):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BoardSetupFactSource.kt` — порт; вход: `getBoard(): BoardFacts`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:14` — строка порта
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt` — сборщик фактов доски
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFactsSpec.kt`, `BoardSetupFactsSpecData.kt` — запросы, страницы, сбои
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SetupFacts.kt` — композит шагов `setup`: делегирует порты `RepositorySetupFactSource` и `BoardSetupFactSource`; новые шаги добавляются сюда, конструктор `AdapterFactSource` не растёт
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/SetupFactsSpec.kt` — делегирование обоих портов
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — параметр `setup: SetupFacts` вместо `repositorySetup`, делегаты `by setup`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — параметр `setup` и случай `getBoard()`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:56–92` — `createBoardEntry()`; уходят `BoardSetup.parse`, `scratch`, `readTemplate`, `BOARD`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/BoardSetup.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/BoardSetupSpec.kt`, `BoardSetupSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — удаляются строки удалённых файлов
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — граф не читает шаблон
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/FindingSpec.kt`, `FindingSpecData.kt` — `line()` и `failing` семи статусов `Finding`; `Finding` не меняется, спеку вместе с ним удалит #227
- Изменить (правки по ревью, задача 10): `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFactsSpec.kt`, `BoardSetupFactsSpecData.kt` — случаи «сбой `gh`», «доски владельца: две страницы», «владельца нет»
- Изменить (задача 10): `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt` — литерал `"-f"` → константа файла `FIELD`
- Изменить (задача 10): в `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/` — `@SerialName` на каждое поле конструктора: `GraphqlResponse.kt`, `NodesDto.kt`, `NodeIdDto.kt`, `TotalCountDto.kt`, `OwnerDataDto.kt`, `OwnerBoardDto.kt`, `LinkedBoardDto.kt`, `TemplateBoardDto.kt`, `StatusFieldDto.kt`, `StatusOptionDto.kt`, `StatusOptionsRequest.kt`, `StatusOptionsVariablesDto.kt`, `BoardRepositoryDto.kt`, `RepositoryBoardsDto.kt`, `WorkflowDto.kt` (15 файлов)

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — «свой порт области "доска"» (`plans/journal/groom-226.md`, решение 1).
- Решения:
  - действие не ссылается на результат другого: копия — проход 1, связь — проход 2 (видит копию как факт) — решение 5 #165;
  - кандидат на `LinkBoard` — несвязанная доска владельца с точным названием репозитория, не шаблон, ровно одна и без карточек; иначе — отклонение «привяжите вручную» — решение 5а #165 и поправка груминга #226;
  - доски владельца читаются только при 0 связанных и все, без `query:`: поиск через индекс мог не увидеть свежую копию (предположение груминга, `Board.kt:9–10`);
  - итоговый список вариантов поля Status собирает `decideBoardSetup` (порядок стандарта по `Status.entries`, текущие — со своими id, недостающие — `GRAY`, без описания, лишние — в конце), обработчик только кодирует тело — решение 2 груминга;
  - GraphQL-аналог `readPages` — расширение `GitHub.readGraphqlPages` в своём файле `ReadGraphqlPages.kt`, а не функция класса: в `GitHub` уже 11 функций — порог `TooManyFunctions`; двенадцатая уронит detekt, а переделка класса — вне задачи. **Изменено при плане** (груминг: «аналог `readPages` в `GitHub`»): вызов для #219 тот же — `gitHub.readGraphqlPages(…)`;
  - общие `GraphqlResponse<T>` и `NodesDto<T>` — обёртки GraphQL повторяются в трёх ответах; без них DTO на ≈ 6 файлов больше;
  - `readBoardTemplate()` сборщика повторяет `readLabelsTemplate()` (`RepositorySetupFacts.kt:177`) — дублирование, как у меток: 8 строк; общий читатель шаблонов — отдельной задачей с согласия;
  - `LinkedBoard.statusField` — последним полем со значением `null` (KT-CLASS-7), в груминге оно стояло третьим;
  - 7 блоков PR (на этапе 2 — 4; ≈ 52 файла вместо ≈ 33: вложенные DTO ответов GraphQL, по файлу на модель) — согласовано с пользователем.
- Как вписывается в систему: шаг стоит на прежнем месте списка `SetupModule` — после «меток», до «ссылки на task»; режимы `--check` / применение / `--confirm` решает `SetupRunner`.
- Обратная совместимость: не нужна — `task setup` внутренний; меняются строки отчёта: `[ok] доска` без url (решение 1 #165), копия и связь — двумя строками `[исправлено]`.
- Запасной: нет — подход единственный (груминг: расширение `RepositorySetupFactSource` нарушает правило `FactSource.kt:3–5`).
- Отклонено:
  - составное `CreateBoard` — прерванный запуск всё равно требует факта и `LinkBoard`, выигрыш только цикл; отменяет решение 5;
  - действие возвращает результат, следующее ссылается на него — план становится графом, исполнитель разрешает ссылки;
  - `AddStatuses(fieldId, missing)` со сборкой в обработчике — порядок и сохранение id ушли бы в `:adapters` на подделку `GitHub`, «спросить» и «решить» снова вместе;
  - фильтр кандидатов в сборщике — половина 5а в `:adapters` на подделке `GitHub`; забытый шаблон привязался бы к чужому репозиторию;
  - поиск `projectsV2(query: …)` — свежая копия может не попасть в индекс, второй проход сделал бы вторую копию;
  - разбивка #226 на подзадачи — пользователь выбрал одну задачу с 7 блоками.

## Технические детали
- Структуры данных (`:core`):
  - `StatusOption(name, color, description, id: String? = null)` — `id = null` — новый вариант;
  - `BoardFacts(repositoryId, ownerId, repositoryName, linked: List<LinkedBoard>, owned: List<OwnerBoard>, template: BoardTemplate)`;
  - `LinkedBoard(id, url, enabledWorkflows: List<String>, statusField: StatusField? = null)`; `StatusField(id, options: List<StatusOption>)`;
  - `OwnerBoard(id, title, url, itemCount, linkedCount)`; `BoardTemplate(id, enabledWorkflows: List<String>)`; `BoardTemplateAddress(owner, number)`;
  - `GitHubAction.BoardAction`: `CopyBoard(templateId, ownerId, title)`, `LinkBoard(boardId, url, repositoryId)`, `UpdateStatusOptions(fieldId, options)` — все неудаляющие.
- Ветки `decideBoardSetup` (область «доска»):
  - связанных > 1 → `DEVIATION` «с репозиторием связано досок: N — task работает с одной, лишние отвяжите»;
  - связанных 0, кандидатов 0 → `CopyBoard(template.id, ownerId, repositoryName)`;
  - связанных 0, кандидат один без карточек → `LinkBoard(id, url, repositoryId)`;
  - связанных 0, кандидатов > 1 или с карточками → `DEVIATION` «несвязанные доски «<имя>»: <url, …> — привяжите вручную»;
  - связанная одна без поля Status → одно `DEVIATION` «на доске <url> нет поля Status»;
  - связанная одна: нет статуса стандарта → `UpdateStatusOptions` целым списком; лишние → `NOTE` «статусы вне стандарта: … — не удаляются: на них могут стоять задачи»; выключены workflow шаблона → `DEVIATION` «выключены workflow: … — включите: <url>/workflows»; всё совпадает → пусто (`[ok] доска`).
- Тексты действий: `CopyBoard` — «нет доски — будет создана копия шаблона «<имя>»» / «создана доска «<имя>» — копия шаблона»; `LinkBoard` — «доска <url> будет связана с репозиторием» / «доска <url> связана с репозиторием»; `UpdateStatusOptions` — «нет статусов: …» / «добавлены статусы: …» (варианты с `id = null`).
- Запросы сборщика за проход: `board.yml` → доски репозитория (все страницы, `--paginate --slurp`) → шаблон (`repositoryOwner(login){… on ProjectV2Owner{projectV2(number)}}`) → только при 0 связанных — все доски владельца (страницы). 3–4 запроса.
- Мутации обработчика: `copyProjectV2` (`includeDraftIssues:false`), `linkProjectV2ToRepository` — полями `-f`; `updateProjectV2Field` — тело `{query, variables:{field, options}}` через `GitHubJson.format.encodeToString` в stdin (`--input -`). Ответы мутаций не читаются.
- Формат тела: `GitHubJson.format` не кодирует значения по умолчанию (`encodeDefaults = false` у `Json {}`), поэтому у нового варианта ключа `id` нет — не `"id": null` (как `BoardSetup.kt:122`).
- Сбои: сломанный `board.yml` → `Failure` код 2 из `parseBoardTemplate` (теперь на шаге «доска», раньше — при сборке графа); нет `board.yml` в установке → «templates/github/board.yml: нет в установке task — переустановите»; шаблон `projectV2: null` → «доска-шаблон <owner>/<number> из templates/github/board.yml не найдена или недоступна»; ответ не по DTO → `GitHubJson.decode` → `Failure`; сбой `gh` → `Failure`, отката нет.
- Проходы: доски нет — `CopyBoard` → `LinkBoard` → пусто; прерванный запуск — `LinkBoard` → пусто; две копии — отклонение; шаблон без статуса стандарта — 4 прохода → код 2 «не сошёлся за 3 прохода: доска» (принято при груминге).

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: тело вариантов поля Status кодируется в формат GitHub
  - [x] Задача 1: DTO тела `updateProjectV2Field`
  - [x] Приёмка
- PR 2: действия доски выполняются
  - [x] Задача 2: действия `BoardAction` и их обработчик
  - [x] Приёмка
- PR 3: решение доски в ядре
  - [x] Задача 3: модели фактов доски и разбор `board.yml`
  - [x] Задача 4: `decideBoardSetup`
  - [x] Приёмка
- PR 4: слой gh читает GraphQL-список одним JSON
  - [x] Задача 5: `readGraphqlPages`
  - [x] Приёмка
- PR 5: ответ «доски репозитория» разбирается по DTO
  - [x] Задача 6: DTO досок репозитория
  - [x] Задача 6.1: тестовые данные задачи по KT-TEST
  - [x] Приёмка
- PR 6: ответы «шаблон» и «доски владельца» разбираются по DTO
  - [x] Задача 7: DTO шаблона и досок владельца
  - [x] Приёмка
- PR 7: шаг «доска» работает по схеме ядра
  - [x] Задача 8: порт и сборщик фактов доски
  - [x] Задача 9: шаг в графе, `BoardSetup` удалён
  - [x] Задача 10: правки по ревью
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручные проверки `task setup` на тестовом репозитории — раздел «После завершения»

## PR 1: тело вариантов поля Status кодируется в формат GitHub
**Объём:** DTO тела `updateProjectV2Field` — 3 модели, спека, образец; ≈ 5 файлов

### Задача 1: DTO тела `updateProjectV2Field`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionDto.kt` — вариант поля
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionsVariablesDto.kt` — переменные мутации
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusOptionsRequest.kt` — тело
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/StatusOptionsRequestSpec.kt`, `scripts/adapters/src/test/resources/dto/github/status_options_request.json` — кодирование и разбор

- [x] 1. Падающий тест: тело кодируется по образцу, у нового варианта нет ключа `id`
  `scripts/adapters/src/test/resources/dto/github/status_options_request.json`:
  ```json
  {
    "query": "mutation { updateProjectV2Field }",
    "variables": {
      "field": "PVTSSF_1",
      "options": [
        {
          "name": "Backlog",
          "color": "BLUE",
          "description": "Задача \"на потом\"\nвторая строка",
          "id": "o1"
        },
        {
          "name": "Groomed",
          "color": "GRAY",
          "description": ""
        }
      ]
    }
  }
  ```
  `StatusOptionsRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class StatusOptionsRequestSpec : BehaviorSpec({
      val request = StatusOptionsRequest(
          query = "mutation { updateProjectV2Field }",
          variables = StatusOptionsVariablesDto(
              field = "PVTSSF_1",
              options = listOf(
                  StatusOptionDto(
                      name = "Backlog",
                      color = "BLUE",
                      description = "Задача \"на потом\"\nвторая строка",
                      id = "o1",
                  ),
                  StatusOptionDto(
                      name = "Groomed",
                      color = "GRAY",
                      description = "",
                  ),
              ),
          ),
      )

      withJson(json = GitHubJson.format) {
          shouldEncodeTest(value = request, resource = "dto/github/status_options_request.json")
          shouldDecodeTest(resource = "dto/github/status_options_request.json", expected = request)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*StatusOptionsRequestSpec*'` — падает: `Unresolved reference 'StatusOptionsRequest'`
- [x] 3. Минимальный код: три DTO
  `StatusOptionDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /**
   * Вариант поля Status доски — в ответе и в теле `updateProjectV2Field`. [id] `null` — новый вариант: в тело ключ не
   * пишется ([GitHubJson] не кодирует значения по умолчанию), GitHub выдаёт id сам.
   */
  @Serializable
  data class StatusOptionDto(
      val name: String,
      val color: String,
      val description: String,
      val id: String? = null,
  )
  ```
  `StatusOptionsVariablesDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Переменные мутации `updateProjectV2Field`: поле Status [field] и все его варианты [options] по порядку колонок. */
  @Serializable
  data class StatusOptionsVariablesDto(
      val field: String,
      val options: List<StatusOptionDto>,
  )
  ```
  `StatusOptionsRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Тело `gh api graphql --input -` для `updateProjectV2Field`: GitHub заменяет варианты поля целым списком. */
  @Serializable
  data class StatusOptionsRequest(
      val query: String,
      val variables: StatusOptionsVariablesDto,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*StatusOptionsRequestSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: тело кодируется по образцу, ключа `id` у нового варианта нет
- [x] Крайние случаи обработаны: кавычка и перевод строки в описании, пустое описание
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: действия доски выполняются
**Объём:** `StatusOption`, `BoardAction`, `BoardActionHandler`, ветка `GitHubActionHandler` и их спеки, случай графа `getSetupRunner()`; ≈ 12 файлов

### Задача 2: действия `BoardAction` и их обработчик
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/StatusOption.kt` — вариант поля Status
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:220` — `BoardAction` перед последней `}` файла
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — строки трёх действий
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/BoardActionHandler.kt` — три мутации
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BoardActionHandlerSpec.kt`, `BoardActionHandlerSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandler.kt:17–36` — параметр `boardSetup`, ветка `is GitHubAction.BoardAction`, KDoc
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — случай ветки
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — случай `getSetupRunner()` и шаблон доски в папке плагина

Действия и обработчик — одна задача и один коммит: новый тип `GitHubAction` без ветки в `GitHubActionHandler.kt:30` не даёт собрать `:adapters` — `when` по sealed-типу исчерпывающий.

Порог покрытия `:app` (45 %): новый `@Inject`-класс даёт в `:app` фабрику Dagger, которую граф не вызывает (он пишет `new` сам), — 5–7 непокрытых строк, и порог нарушен (44.84 %). Фабрику тестом не покрыть; покрывается непокрытый код `:app` — `SetupModule` и функции `create…Entry()` через `getSetupRunner()` (KT-TEST-7).

- [x] 1. Падающий тест: строки и `isDestructive` трёх действий; аргументы трёх мутаций, тело `UpdateStatusOptions` точной строкой, маршрут `BoardAction`
  В `GitHubActionSpecData.kt` — в конец файла:
  ```kotlin
  const val BOARD_ACTION_COPY_DESCRIPTION = "нет доски — будет создана копия шаблона «my-service»"
  const val BOARD_ACTION_COPY_REPORT = "создана доска «my-service» — копия шаблона"
  const val BOARD_ACTION_LINK_DESCRIPTION = "доска https://github.com/users/owner/projects/7 будет связана " +
      "с репозиторием"
  const val BOARD_ACTION_LINK_REPORT = "доска https://github.com/users/owner/projects/7 связана с репозиторием"
  const val BOARD_ACTION_STATUSES_DESCRIPTION = "нет статусов: Groomed, In review"
  const val BOARD_ACTION_STATUSES_REPORT = "добавлены статусы: Groomed, In review"

  fun makeMyServiceBoardCopy(): GitHubAction.BoardAction.CopyBoard {
      return GitHubAction.BoardAction.CopyBoard(
          templateId = "PVT_template",
          ownerId = "U_1",
          title = "my-service",
      )
  }

  fun makeFreshBoardLink(): GitHubAction.BoardAction.LinkBoard {
      return GitHubAction.BoardAction.LinkBoard(
          boardId = "PVT_7",
          url = "https://github.com/users/owner/projects/7",
          repositoryId = "R_1",
      )
  }

  fun makeMissingStatusesUpdate(): GitHubAction.BoardAction.UpdateStatusOptions {
      return GitHubAction.BoardAction.UpdateStatusOptions(
          fieldId = "PVTSSF_1",
          options = listOf(
              StatusOption(
                  name = "Backlog",
                  color = "BLUE",
                  description = "",
                  id = "o1",
              ),
              StatusOption(
                  name = "Groomed",
                  color = "GRAY",
                  description = "",
              ),
              StatusOption(
                  name = "In review",
                  color = "GRAY",
                  description = "",
              ),
              StatusOption(
                  name = "Done",
                  color = "GREEN",
                  description = "",
                  id = "o5",
              ),
          ),
      )
  }
  ```
  В `GitHubActionSpec.kt` — в первый `withGivens` после `case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_DESCRIPTION),`:
  ```kotlin
          case(arg1 = makeMyServiceBoardCopy(), arg2 = BOARD_ACTION_COPY_DESCRIPTION),
          case(arg1 = makeFreshBoardLink(), arg2 = BOARD_ACTION_LINK_DESCRIPTION),
          case(arg1 = makeMissingStatusesUpdate(), arg2 = BOARD_ACTION_STATUSES_DESCRIPTION),
  ```
  во второй — после `case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = LABEL_ACTION_DELETE_UNUSED_REPORT),`:
  ```kotlin
          case(arg1 = makeMyServiceBoardCopy(), arg2 = BOARD_ACTION_COPY_REPORT),
          case(arg1 = makeFreshBoardLink(), arg2 = BOARD_ACTION_LINK_REPORT),
          case(arg1 = makeMissingStatusesUpdate(), arg2 = BOARD_ACTION_STATUSES_REPORT),
  ```
  в третий — после `case(arg1 = makeUnusedWontfixLabelDelete(), arg2 = false),`:
  ```kotlin
          case(arg1 = makeMyServiceBoardCopy(), arg2 = false),
          case(arg1 = makeFreshBoardLink(), arg2 = false),
          case(arg1 = makeMissingStatusesUpdate(), arg2 = false),
  ```
  `BoardActionHandlerSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.BoardAction
  import io.github.nakulov.standards.action.StatusOption

  const val BOARD_WRITE_RESPONSE = "{\"data\":{}}"
  const val BOARD_COPY_MUTATION = "mutation(\$template:ID!,\$owner:ID!,\$title:String!){copyProjectV2(input:{" +
      "projectId:\$template,ownerId:\$owner,title:\$title,includeDraftIssues:false}){projectV2{id}}}"
  const val BOARD_LINK_MUTATION = "mutation(\$project:ID!,\$repository:ID!){linkProjectV2ToRepository(input:{" +
      "projectId:\$project,repositoryId:\$repository}){repository{id}}}"
  const val BOARD_STATUSES_MUTATION = "mutation(\$field:ID!,\$options:[ProjectV2SingleSelectFieldOptionInput!]){" +
      "updateProjectV2Field(input:{fieldId:\$field,singleSelectOptions:\$options}){projectV2Field{" +
      "... on ProjectV2SingleSelectField{id}}}}"

  /** Тело одной строкой: у нового варианта ключа id нет, кавычка и перевод строки в описании экранированы. */
  const val BOARD_STATUSES_BODY = "{\"query\":\"$BOARD_STATUSES_MUTATION\",\"variables\":{\"field\":\"PVTSSF_1\"," +
      "\"options\":[{\"name\":\"Backlog\",\"color\":\"BLUE\",\"description\":\"Задача \\\"на потом\\\"\\nвторая " +
      "строка\",\"id\":\"o1\"},{\"name\":\"Groomed\",\"color\":\"GRAY\",\"description\":\"\"}]}}"

  fun makeMyServiceBoardCopy(): BoardAction.CopyBoard {
      return BoardAction.CopyBoard(
          templateId = "PVT_template",
          ownerId = "U_1",
          title = "my-service",
      )
  }

  fun makeBoardCopyArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "-f",
          "query=$BOARD_COPY_MUTATION",
          "-f",
          "template=PVT_template",
          "-f",
          "owner=U_1",
          "-f",
          "title=my-service",
      )
  }

  fun makeFreshBoardLink(): BoardAction.LinkBoard {
      return BoardAction.LinkBoard(
          boardId = "PVT_7",
          url = "https://github.com/users/owner/projects/7",
          repositoryId = "R_1",
      )
  }

  fun makeBoardLinkArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "-f",
          "query=$BOARD_LINK_MUTATION",
          "-f",
          "project=PVT_7",
          "-f",
          "repository=R_1",
      )
  }

  fun makeQuotedStatusesUpdate(): BoardAction.UpdateStatusOptions {
      return BoardAction.UpdateStatusOptions(
          fieldId = "PVTSSF_1",
          options = listOf(
              StatusOption(
                  name = "Backlog",
                  color = "BLUE",
                  description = "Задача \"на потом\"\nвторая строка",
                  id = "o1",
              ),
              StatusOption(
                  name = "Groomed",
                  color = "GRAY",
                  description = "",
              ),
          ),
      )
  }

  fun makeStatusOptionsArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--input",
          "-",
      )
  }
  ```
  `BoardActionHandlerSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.github.GitHub
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class BoardActionHandlerSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val handler = BoardActionHandler(gitHub)

      given(name = "копия шаблона: без черновиков, название — имя репозитория") {
          every { gitHub.write(makeBoardCopyArgs()) } returns BOARD_WRITE_RESPONSE
          `when` {
              handler.perform(makeMyServiceBoardCopy())
              then {
                  verifySequence { gitHub.write(makeBoardCopyArgs()) }
              }
          }
      }

      given(name = "связь доски с репозиторием") {
          every { gitHub.write(makeBoardLinkArgs()) } returns BOARD_WRITE_RESPONSE
          `when` {
              handler.perform(makeFreshBoardLink())
              then {
                  verifySequence { gitHub.write(makeBoardLinkArgs()) }
              }
          }
      }

      given(name = "статусы: тело в stdin, у нового варианта нет id, описание с кавычкой и переводом строки") {
          every { gitHub.write(makeStatusOptionsArgs(), input = BOARD_STATUSES_BODY) } returns BOARD_WRITE_RESPONSE
          `when` {
              handler.perform(makeQuotedStatusesUpdate())
              then {
                  verifySequence { gitHub.write(makeStatusOptionsArgs(), input = BOARD_STATUSES_BODY) }
              }
          }
      }
  })
  ```
  В `GitHubActionHandlerSpecData.kt` — в конец файла:
  ```kotlin
  fun makeHandlerBoardLink(): GitHubAction.BoardAction.LinkBoard {
      return GitHubAction.BoardAction.LinkBoard(
          boardId = "PVT_7",
          url = "https://github.com/users/owner/projects/7",
          repositoryId = "R_1",
      )
  }
  ```
  В `GitHubActionHandlerSpec.kt`: после `val repositorySetup = mockk<RepositorySetupActionHandler>()` — строка `val boardSetup = mockk<BoardActionHandler>()`; в вызов `GitHubActionHandler(` после `repositorySetup = repositorySetup,` — `boardSetup = boardSetup,`; в конец спеки, перед `})`:
  ```kotlin

      given(name = "действие шага «доска»") {
          justRun { boardSetup.perform(makeHandlerBoardLink()) }
          `when` {
              handler.perform(makeHandlerBoardLink())
              then {
                  verifySequence { boardSetup.perform(makeHandlerBoardLink()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference 'BoardAction'`
- [x] 3. Минимальный код
  `StatusOption.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Вариант поля Status на доске. [id] — id варианта на GitHub; `null` — новый, id выдаст GitHub. Текущий вариант
   * передаётся со своим id: без него GitHub выдаст новый, и задачи на нём потеряют статус.
   */
  data class StatusOption(
      val name: String,
      val color: String,
      val description: String,
      val id: String? = null,
  )
  ```
  В `GitHubAction.kt` — заменить последние строки файла
  ```kotlin
              }
          }
      }
  }
  ```
  на
  ```kotlin
              }
          }
      }

      /**
       * Действия шага `setup` «доска» — свой обработчик и не под [RepositorySetupAction]: маршрут обработчика области
       * GitHub увёл бы их в обработчик шагов над репозиторием. Действие не ссылается на результат другого: следующий
       * проход видит новую доску как факт.
       */
      sealed interface BoardAction : GitHubAction {

          /** Скопировать доску-шаблон [templateId] владельцу [ownerId] с названием [title]. */
          data class CopyBoard(
              val templateId: String,
              val ownerId: String,
              val title: String,
          ) : BoardAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "нет доски — будет создана копия шаблона «$title»"
              }

              override fun report(): String {
                  return "создана доска «$title» — копия шаблона"
              }
          }

          /** Связать доску [boardId] с репозиторием [repositoryId]; [url] — для строк отчёта. */
          data class LinkBoard(
              val boardId: String,
              val url: String,
              val repositoryId: String,
          ) : BoardAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "доска $url будет связана с репозиторием"
              }

              override fun report(): String {
                  return "доска $url связана с репозиторием"
              }
          }

          /**
           * Записать варианты поля Status [fieldId] целым списком [options]: порядок — порядок колонок, текущие — со
           * своими id, без id — недостающие статусы стандарта.
           */
          data class UpdateStatusOptions(
              val fieldId: String,
              val options: List<StatusOption>,
          ) : BoardAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "нет статусов: ${formatAdded()}"
              }

              override fun report(): String {
                  return "добавлены статусы: ${formatAdded()}"
              }

              private fun formatAdded(): String {
                  return options.filter { option -> option.id == null }
                      .joinToString(separator = ", ") { option -> option.name }
              }
          }
      }
  }
  ```
  `BoardActionHandler.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.BoardAction
  import io.github.nakulov.standards.action.StatusOption
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHubJson
  import io.github.nakulov.standards.task.github.StatusOptionDto
  import io.github.nakulov.standards.task.github.StatusOptionsRequest
  import io.github.nakulov.standards.task.github.StatusOptionsVariablesDto
  import jakarta.inject.Inject

  private const val GRAPHQL = "graphql"
  private const val FIELD = "-f"
  private const val COPY_MUTATION = "mutation(\$template:ID!,\$owner:ID!,\$title:String!){copyProjectV2(input:{" +
      "projectId:\$template,ownerId:\$owner,title:\$title,includeDraftIssues:false}){projectV2{id}}}"
  private const val LINK_MUTATION = "mutation(\$project:ID!,\$repository:ID!){linkProjectV2ToRepository(input:{" +
      "projectId:\$project,repositoryId:\$repository}){repository{id}}}"
  private const val STATUSES_MUTATION = "mutation(\$field:ID!,\$options:[ProjectV2SingleSelectFieldOptionInput!]){" +
      "updateProjectV2Field(input:{fieldId:\$field,singleSelectOptions:\$options}){projectV2Field{" +
      "... on ProjectV2SingleSelectField{id}}}}"

  /**
   * Выполнение действий шага `setup` «доска». Новый тип [BoardAction] — ветка здесь. Ответы мутаций не читаются:
   * следующий проход видит результат как факт.
   */
  class BoardActionHandler
  @Inject constructor(
      private val gitHub: GitHub,
  ) {

      fun perform(action: BoardAction) {
          when (action) {
              is BoardAction.CopyBoard -> copyBoard(action)
              is BoardAction.LinkBoard -> linkBoard(action)
              is BoardAction.UpdateStatusOptions -> updateStatusOptions(action)
          }
      }

      // Черновики шаблона не копируются: они стали бы карточками новой доски.
      private fun copyBoard(action: BoardAction.CopyBoard) {
          gitHub.write(
              listOf(
                  API,
                  GRAPHQL,
                  FIELD,
                  "query=$COPY_MUTATION",
                  FIELD,
                  "template=${action.templateId}",
                  FIELD,
                  "owner=${action.ownerId}",
                  FIELD,
                  "title=${action.title}",
              ),
          )
      }

      private fun linkBoard(action: BoardAction.LinkBoard) {
          gitHub.write(
              listOf(
                  API,
                  GRAPHQL,
                  FIELD,
                  "query=$LINK_MUTATION",
                  FIELD,
                  "project=${action.boardId}",
                  FIELD,
                  "repository=${action.repositoryId}",
              ),
          )
      }

      // Тело — в stdin `gh` (`--input -`): список вариантов полями `-f` не передать, а временный файл остался бы на диске
      // после `kill -9`.
      private fun updateStatusOptions(action: BoardAction.UpdateStatusOptions) {
          val request = StatusOptionsRequest(
              query = STATUSES_MUTATION,
              variables = StatusOptionsVariablesDto(
                  field = action.fieldId,
                  options = action.options
                      .map { option -> toDto(option) },
              ),
          )
          val body = GitHubJson.format
              .encodeToString(StatusOptionsRequest.serializer(), request)
          val args = listOf(
              API,
              GRAPHQL,
              "--input",
              "-",
          )
          gitHub.write(args, input = body)
      }

      private fun toDto(option: StatusOption): StatusOptionDto {
          return StatusOptionDto(
              name = option.name,
              color = option.color,
              description = option.description,
              id = option.id,
          )
      }
  }
  ```
  В `GitHubActionHandler.kt`: KDoc класса —
  ```kotlin
  /**
   * Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке; действия шагов
   * над репозиторием — в [RepositorySetupActionHandler], шага «доска» — в [BoardActionHandler].
   */
  ```
  в конструктор после `private val repositorySetup: RepositorySetupActionHandler,` — `private val boardSetup: BoardActionHandler,`; в `when` после `is GitHubAction.RepositorySetupAction -> repositorySetup.perform(action)` — `is GitHubAction.BoardAction -> boardSetup.perform(action)`.
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*' :adapters:test --tests '*BoardActionHandlerSpec*' --tests '*GitHubActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Случай графа `getSetupRunner()` — покрывает `SetupModule` в `:app`
  `WorkspaceComponentSpecData.kt` — импорты `kotlin.io.path.createDirectories`, `kotlin.io.path.writeText` (по алфавиту); после `const val UPDATE_COMMAND = "update"`:
  ```kotlin
  const val BOARD_TEMPLATE = "templates/github/board.yml"
  const val BOARD_TEMPLATE_TEXT = "owner: owner\nnumber: 1\n"
  ```
  в конец файла:
  ```kotlin

  // Папка плагина с шаблоном доски: граф читает его, когда собирает шаги setup.
  fun makePluginDirectory(): Path {
      val directory = makeWorkDirectory()
      val file = directory.resolve(BOARD_TEMPLATE)
      file.parent
          .createDirectories()
      file.writeText(text = BOARD_TEMPLATE_TEXT)
      return directory
  }
  ```
  `WorkspaceComponentSpec.kt` — импорт `io.github.nakulov.standards.task.setup.SetupRunner` (перед `io.kotest…`); `val directory = makeWorkDirectory()` → `val directory = makePluginDirectory()`; в конец спеки, после случая `AdapterActionExecutor::class`:
  ```kotlin

      shouldReturnTest(expected = SetupRunner::class) {
          workspace.getSetupRunner()::class
      }
  ```
  Запустить `./gradlew :app:clean :app:test --tests '*WorkspaceComponentSpec*'` — `BUILD SUCCESSFUL`
- [x] 6. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (Dagger в `:app` создаёт `BoardActionHandler` по `@Inject constructor`; покрытие `:app` — не ниже 45 %)
- [x] 7. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: три действия описываются строками и выполняются своими мутациями
- [x] Крайние случаи обработаны: новый вариант без `id`, кавычка и перевод строки в описании
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: решение доски в ядре
**Объём:** модели фактов доски, `parseBoardTemplate`, `decideBoardSetup` и их спека; ≈ 8 файлов

### Задача 3: модели фактов доски и разбор `board.yml`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardTemplateAddress.kt`, `BoardTemplate.kt`, `LinkedBoard.kt`, `StatusField.kt`, `OwnerBoard.kt` — модели
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardFacts.kt` — факты и `parseBoardTemplate`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BoardFactsSpec.kt`, `BoardFactsSpecData.kt` — разбор

- [x] 1. Падающий тест: разбор `board.yml` — комментарий и пустая строка пропускаются; нет `owner`, `number` не число — `Failure`
  `BoardFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  const val BOARD_YML_FILE = "board.yml"

  /** `board.yml` с комментарием и пустой строкой — их разбор пропускает. */
  const val BOARD_YML_TEXT = "# Доска-шаблон\n\nowner: owner\nnumber: 12\n"
  const val BOARD_YML_NO_OWNER_TEXT = "number: 12\n"
  const val BOARD_YML_BAD_NUMBER_TEXT = "owner: owner\nnumber: twelve\n"
  const val BOARD_YML_MESSAGE = "board.yml: нужны строки «owner: <владелец>» и «number: <номер доски>»"

  fun makeBoardTemplateAddress(): BoardTemplateAddress {
      return BoardTemplateAddress(owner = "owner", number = 12)
  }
  ```
  `BoardFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.style.BehaviorSpec

  class BoardFactsSpec : BehaviorSpec({
      shouldReturnTest(
          expected = makeBoardTemplateAddress(),
          options = TestOptions(name = "board.yml: комментарий и пустая строка пропускаются"),
      ) {
          BoardFacts.parseBoardTemplate(text = BOARD_YML_TEXT, file = BOARD_YML_FILE)
      }

      withGivens(
          nameFn = { case -> "сломанный board.yml: ${case.arg1}" },
          case(arg1 = "нет owner", arg2 = BOARD_YML_NO_OWNER_TEXT),
          case(arg1 = "number не число", arg2 = BOARD_YML_BAD_NUMBER_TEXT),
      ) { name, text ->
          shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_YML_MESSAGE, options = TestOptions(name)) {
              BoardFacts.parseBoardTemplate(text, file = BOARD_YML_FILE)
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BoardFactsSpec*'` — падает: `Unresolved reference 'BoardFacts'`
- [x] 3. Минимальный код
  `BoardTemplateAddress.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /** Доска-шаблон из `board.yml`: владелец [owner] и номер доски [number]. */
  data class BoardTemplateAddress(
      val owner: String,
      val number: Int,
  )
  ```
  `BoardTemplate.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /**
   * Доска-шаблон на GitHub: [id] — источник копии, [enabledWorkflows] — workflow, которые должны быть включены на доске
   * репозитория: API их не включает, переносит только копия.
   */
  data class BoardTemplate(
      val id: String,
      val enabledWorkflows: List<String>,
  )
  ```
  `LinkedBoard.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /** Доска, связанная с репозиторием; [statusField] `null` — на доске нет поля Status одиночного выбора. */
  data class LinkedBoard(
      val id: String,
      val url: String,
      val enabledWorkflows: List<String>,
      val statusField: StatusField? = null,
  )
  ```
  `StatusField.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.StatusOption

  /** Поле Status доски [id] и его варианты [options] — по порядку колонок. */
  data class StatusField(
      val id: String,
      val options: List<StatusOption>,
  )
  ```
  `OwnerBoard.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  /**
   * Доска владельца репозитория — кандидат на связь: [itemCount] — карточек на доске, [linkedCount] — связанных
   * репозиториев.
   */
  data class OwnerBoard(
      val id: String,
      val title: String,
      val url: String,
      val itemCount: Int,
      val linkedCount: Int,
  )
  ```
  `BoardFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.task.cli.TaskError

  private const val KEY_SEPARATOR = ":"
  private const val COMMENT = "#"

  /**
   * Доска репозитория: [linked] — доски, связанные с репозиторием; [owned] — все доски владельца, только когда
   * связанных нет; [template] — доска-шаблон из `board.yml`.
   */
  data class BoardFacts(
      val repositoryId: String,
      val ownerId: String,
      val repositoryName: String,
      val linked: List<LinkedBoard>,
      val owned: List<OwnerBoard>,
      val template: BoardTemplate,
  ) {

      companion object {

          /**
           * Доска-шаблон из `board.yml` [text]: строки `owner: …` и `number: …`, `#` — комментарий; [file] — имя файла в
           * сообщении. Сломанный файл — [TaskError.Failure], код 2.
           */
          fun parseBoardTemplate(text: String, file: String): BoardTemplateAddress {
              val values = text.lines()
                  .filter { line -> line.isNotBlank() && !line.startsWith(prefix = COMMENT) }
                  .associate { line -> toPair(line) }
              val owner = values["owner"]
              val number = values["number"]?.toIntOrNull()
              if (owner.isNullOrEmpty() || number == null) {
                  throw TaskError.Failure(message = "$file: нужны строки «owner: <владелец>» и «number: <номер доски>»")
              }
              return BoardTemplateAddress(owner = owner, number = number)
          }
      }
  }

  private fun toPair(line: String): Pair<String, String> {
      val key = line.substringBefore(delimiter = KEY_SEPARATOR)
          .trim()
      val value = line.substringAfter(delimiter = KEY_SEPARATOR)
          .trim()
      return key to value
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*BoardFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Не применим — перенесено в Задачу 4: покрытие моделей (порог kover 100 %) даёт `decideBoardSetup`; `:core:check` — шаг 5 Задачи 4
- [x] 6. Не применим — перенесено в Задачу 4: коммит Задачи 3 входит в коммит Задачи 4

### Задача 4: `decideBoardSetup`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/BoardFacts.kt` — `decideBoardSetup()` и закрытые функции
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BoardFactsSpec.kt`, `BoardFactsSpecData.kt` — случаи решения

- [x] 1. Падающий тест: все ветки решения — списки и тексты целиком
  В `BoardFactsSpecData.kt`: импорты после `package`:
  ```kotlin
  import io.github.nakulov.standards.action.GitHubAction.BoardAction
  import io.github.nakulov.standards.action.StatusOption
  ```
  в конец файла:
  ```kotlin
  const val BOARD_AREA = "доска"
  const val BOARD_REPOSITORY_ID = "R_1"
  const val BOARD_OWNER_ID = "U_1"
  const val BOARD_REPOSITORY_NAME = "my-service"
  const val BOARD_TEMPLATE_ID = "PVT_template"
  const val BOARD_FIELD_ID = "PVTSSF_1"
  const val BOARD_URL = "https://github.com/users/owner/projects/7"
  const val SECOND_BOARD_URL = "https://github.com/users/owner/projects/8"
  const val ITEM_CLOSED = "Item closed"
  const val PULL_REQUEST_MERGED = "Pull request merged"
  const val TWO_LINKED_BOARDS_MESSAGE = "с репозиторием связано досок: 2 — task работает с одной, лишние отвяжите"
  const val TWO_COPIES_MESSAGE = "несвязанные доски «my-service»: $BOARD_URL, $SECOND_BOARD_URL — привяжите вручную"
  const val COPY_WITH_ITEMS_MESSAGE = "несвязанные доски «my-service»: $BOARD_URL — привяжите вручную"
  const val NO_STATUS_FIELD_MESSAGE = "на доске $BOARD_URL нет поля Status"
  const val EXTRA_STATUSES_MESSAGE = "статусы вне стандарта: Blocked — не удаляются: на них могут стоять задачи"
  const val DISABLED_WORKFLOWS_MESSAGE = "выключены workflow: $PULL_REQUEST_MERGED — включите: $BOARD_URL/workflows"

  fun makeTwoLinkedBoardsFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(
              makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = makeTemplateWorkflows()),
              LinkedBoard(
                  id = "PVT_8",
                  url = SECOND_BOARD_URL,
                  enabledWorkflows = makeTemplateWorkflows(),
              ),
          ),
          owned = emptyList(),
      )
  }

  fun makeTwoLinkedBoardsResult(): StepResult {
      return makeBoardDeviationResult(text = TWO_LINKED_BOARDS_MESSAGE)
  }

  fun makeNoBoardFacts(): BoardFacts {
      return makeBoardFacts(linked = emptyList(), owned = emptyList())
  }

  fun makeCopyBoardResult(): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = listOf(
              BoardAction.CopyBoard(
                  templateId = BOARD_TEMPLATE_ID,
                  ownerId = BOARD_OWNER_ID,
                  title = BOARD_REPOSITORY_NAME,
              ),
          ),
          messages = emptyList(),
      )
  }

  fun makeFreshCopyFacts(): BoardFacts {
      return makeBoardFacts(linked = emptyList(), owned = listOf(makeFreshCopy(id = "PVT_7", url = BOARD_URL)))
  }

  fun makeLinkBoardResult(): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = listOf(
              BoardAction.LinkBoard(
                  boardId = "PVT_7",
                  url = BOARD_URL,
                  repositoryId = BOARD_REPOSITORY_ID,
              ),
          ),
          messages = emptyList(),
      )
  }

  fun makeTwoCopiesFacts(): BoardFacts {
      return makeBoardFacts(
          linked = emptyList(),
          owned = listOf(
              makeFreshCopy(id = "PVT_7", url = BOARD_URL),
              makeFreshCopy(id = "PVT_8", url = SECOND_BOARD_URL),
          ),
      )
  }

  fun makeTwoCopiesResult(): StepResult {
      return makeBoardDeviationResult(text = TWO_COPIES_MESSAGE)
  }

  fun makeCopyWithItemsFacts(): BoardFacts {
      return makeBoardFacts(
          linked = emptyList(),
          owned = listOf(
              OwnerBoard(
                  id = "PVT_7",
                  title = BOARD_REPOSITORY_NAME,
                  url = BOARD_URL,
                  itemCount = 3,
                  linkedCount = 0,
              ),
          ),
      )
  }

  fun makeCopyWithItemsResult(): StepResult {
      return makeBoardDeviationResult(text = COPY_WITH_ITEMS_MESSAGE)
  }

  fun makeTemplateAmongOwnedFacts(): BoardFacts {
      return makeBoardFacts(linked = emptyList(), owned = listOf(makeFreshCopy(id = BOARD_TEMPLATE_ID, url = BOARD_URL)))
  }

  fun makeSimilarTitleFacts(): BoardFacts {
      return makeBoardFacts(
          linked = emptyList(),
          owned = listOf(
              OwnerBoard(
                  id = "PVT_7",
                  title = "my-service old",
                  url = BOARD_URL,
                  itemCount = 0,
                  linkedCount = 0,
              ),
          ),
      )
  }

  fun makeLinkedElsewhereFacts(): BoardFacts {
      return makeBoardFacts(
          linked = emptyList(),
          owned = listOf(
              OwnerBoard(
                  id = "PVT_7",
                  title = BOARD_REPOSITORY_NAME,
                  url = BOARD_URL,
                  itemCount = 0,
                  linkedCount = 1,
              ),
          ),
      )
  }

  /** Без поля Status и с выключенным workflow — workflow уже не проверяются. */
  fun makeNoStatusFieldFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(
              LinkedBoard(
                  id = "PVT_7",
                  url = BOARD_URL,
                  enabledWorkflows = listOf(ITEM_CLOSED),
              ),
          ),
          owned = emptyList(),
      )
  }

  fun makeNoStatusFieldResult(): StepResult {
      return makeBoardDeviationResult(text = NO_STATUS_FIELD_MESSAGE)
  }

  /** Нет Groomed и In review, лишний Blocked — посередине. */
  fun makeMissingStatusesFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(
              makeLinkedBoard(
                  options = listOf(
                      makeBacklogOption(),
                      makeInProgressOption(),
                      makeBlockedOption(),
                      makeDoneOption(),
                  ),
                  enabledWorkflows = makeTemplateWorkflows(),
              ),
          ),
          owned = emptyList(),
      )
  }

  /** Порядок стандарта, текущие — со своими id, новые — серые без описания, лишний Blocked — в конце. */
  fun makeMissingStatusesResult(): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = listOf(
              BoardAction.UpdateStatusOptions(
                  fieldId = BOARD_FIELD_ID,
                  options = listOf(
                      makeBacklogOption(),
                      StatusOption(
                          name = "Groomed",
                          color = "GRAY",
                          description = "",
                      ),
                      makeInProgressOption(),
                      StatusOption(
                          name = "In review",
                          color = "GRAY",
                          description = "",
                      ),
                      makeDoneOption(),
                      makeBlockedOption(),
                  ),
              ),
          ),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = EXTRA_STATUSES_MESSAGE)),
      )
  }

  fun makeExtraStatusFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(
              makeLinkedBoard(
                  options = listOf(
                      makeBacklogOption(),
                      makeGroomedOption(),
                      makeInProgressOption(),
                      makeInReviewOption(),
                      makeDoneOption(),
                      makeBlockedOption(),
                  ),
                  enabledWorkflows = makeTemplateWorkflows(),
              ),
          ),
          owned = emptyList(),
      )
  }

  fun makeExtraStatusResult(): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = EXTRA_STATUSES_MESSAGE)),
      )
  }

  fun makeDisabledWorkflowFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = listOf(ITEM_CLOSED))),
          owned = emptyList(),
      )
  }

  fun makeDisabledWorkflowResult(): StepResult {
      return makeBoardDeviationResult(text = DISABLED_WORKFLOWS_MESSAGE)
  }

  fun makeMatchingBoardFacts(): BoardFacts {
      return makeBoardFacts(
          linked = listOf(makeLinkedBoard(options = makeStandardOptions(), enabledWorkflows = makeTemplateWorkflows())),
          owned = emptyList(),
      )
  }

  fun makeMatchingBoardResult(): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }

  private fun makeBoardFacts(linked: List<LinkedBoard>, owned: List<OwnerBoard>): BoardFacts {
      return BoardFacts(
          repositoryId = BOARD_REPOSITORY_ID,
          ownerId = BOARD_OWNER_ID,
          repositoryName = BOARD_REPOSITORY_NAME,
          linked = linked,
          owned = owned,
          template = BoardTemplate(id = BOARD_TEMPLATE_ID, enabledWorkflows = makeTemplateWorkflows()),
      )
  }

  private fun makeTemplateWorkflows(): List<String> {
      return listOf(ITEM_CLOSED, PULL_REQUEST_MERGED)
  }

  private fun makeLinkedBoard(options: List<StatusOption>, enabledWorkflows: List<String>): LinkedBoard {
      return LinkedBoard(
          id = "PVT_7",
          url = BOARD_URL,
          enabledWorkflows = enabledWorkflows,
          statusField = StatusField(id = BOARD_FIELD_ID, options = options),
      )
  }

  // Несвязанная пустая доска с названием репозитория: копия шаблона, прерванная до связи.
  private fun makeFreshCopy(id: String, url: String): OwnerBoard {
      return OwnerBoard(
          id = id,
          title = BOARD_REPOSITORY_NAME,
          url = url,
          itemCount = 0,
          linkedCount = 0,
      )
  }

  private fun makeBoardDeviationResult(text: String): StepResult {
      return StepResult(
          area = BOARD_AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
      )
  }

  private fun makeStandardOptions(): List<StatusOption> {
      return listOf(
          makeBacklogOption(),
          makeGroomedOption(),
          makeInProgressOption(),
          makeInReviewOption(),
          makeDoneOption(),
      )
  }

  private fun makeBacklogOption(): StatusOption {
      return StatusOption(
          name = "Backlog",
          color = "BLUE",
          description = "Ещё не взята",
          id = "o1",
      )
  }

  private fun makeGroomedOption(): StatusOption {
      return StatusOption(
          name = "Groomed",
          color = "PURPLE",
          description = "",
          id = "o2",
      )
  }

  private fun makeInProgressOption(): StatusOption {
      return StatusOption(
          name = "In progress",
          color = "YELLOW",
          description = "",
          id = "o3",
      )
  }

  private fun makeInReviewOption(): StatusOption {
      return StatusOption(
          name = "In review",
          color = "ORANGE",
          description = "",
          id = "o4",
      )
  }

  private fun makeDoneOption(): StatusOption {
      return StatusOption(
          name = "Done",
          color = "GREEN",
          description = "",
          id = "o5",
      )
  }

  private fun makeBlockedOption(): StatusOption {
      return StatusOption(
          name = "Blocked",
          color = "RED",
          description = "Ждёт другую задачу",
          id = "o9",
      )
  }
  ```
  В `BoardFactsSpec.kt` — в конец спеки, перед `})`:
  ```kotlin

      withGivens(
          nameFn = { case -> "доска: ${case.arg1}" },
          case(
              arg1 = "связано две доски",
              arg2 = makeTwoLinkedBoardsFacts(),
              arg3 = makeTwoLinkedBoardsResult(),
          ),
          case(
              arg1 = "доски нет — копия шаблона",
              arg2 = makeNoBoardFacts(),
              arg3 = makeCopyBoardResult(),
          ),
          case(
              arg1 = "прерванный запуск: одна пустая несвязанная копия — связь",
              arg2 = makeFreshCopyFacts(),
              arg3 = makeLinkBoardResult(),
          ),
          case(
              arg1 = "две несвязанные копии",
              arg2 = makeTwoCopiesFacts(),
              arg3 = makeTwoCopiesResult(),
          ),
          case(
              arg1 = "несвязанная копия с карточками",
              arg2 = makeCopyWithItemsFacts(),
              arg3 = makeCopyWithItemsResult(),
          ),
          case(
              arg1 = "шаблон среди досок владельца — не кандидат",
              arg2 = makeTemplateAmongOwnedFacts(),
              arg3 = makeCopyBoardResult(),
          ),
          case(
              arg1 = "«my-service old» — не кандидат",
              arg2 = makeSimilarTitleFacts(),
              arg3 = makeCopyBoardResult(),
          ),
          case(
              arg1 = "связана с другим репозиторием — не кандидат",
              arg2 = makeLinkedElsewhereFacts(),
              arg3 = makeCopyBoardResult(),
          ),
          case(
              arg1 = "нет поля Status — одно отклонение",
              arg2 = makeNoStatusFieldFacts(),
              arg3 = makeNoStatusFieldResult(),
          ),
          case(
              arg1 = "нет статусов стандарта — весь список",
              arg2 = makeMissingStatusesFacts(),
              arg3 = makeMissingStatusesResult(),
          ),
          case(
              arg1 = "лишний статус — заметка",
              arg2 = makeExtraStatusFacts(),
              arg3 = makeExtraStatusResult(),
          ),
          case(
              arg1 = "выключен workflow шаблона",
              arg2 = makeDisabledWorkflowFacts(),
              arg3 = makeDisabledWorkflowResult(),
          ),
          case(
              arg1 = "всё совпадает",
              arg2 = makeMatchingBoardFacts(),
              arg3 = makeMatchingBoardResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideBoardSetup()
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*BoardFactsSpec*'` — падает: `Unresolved reference 'decideBoardSetup'`
- [x] 3. Минимальный код: в `BoardFacts.kt` импорты —
  ```kotlin
  import io.github.nakulov.standards.action.GitHubAction.BoardAction
  import io.github.nakulov.standards.action.StatusOption
  import io.github.nakulov.standards.lifecycle.Status
  import io.github.nakulov.standards.task.cli.TaskError
  ```
  константы над классом (после `COMMENT`):
  ```kotlin
  private const val AREA = "доска"
  private const val SEPARATOR = ", "
  private const val NEW_OPTION_COLOR = "GRAY"
  private val STANDARD_STATUSES: Set<String> = Status.entries.map { status -> status.title }
      .toSet()
  ```
  в конец файла:
  ```kotlin
  /**
   * Доска: связанных больше одной — отклонение; нет — копия шаблона или связь свежей копии; одна — статусы и workflow.
   * Связать можно только несвязанную доску владельца с названием репозитория — ровно одну, без карточек и не шаблон:
   * иначе это может быть чужая доска, её привязывает человек.
   */
  fun BoardFacts.decideBoardSetup(): StepResult {
      return when (linked.size) {
          0 -> decideMissingBoard()

          1 -> decideLinkedBoard(board = linked.single())

          else -> createDeviationResult(
              text = "с репозиторием связано досок: ${linked.size} — task работает с одной, лишние отвяжите",
          )
      }
  }

  // Шаблон — не кандидат: без задач и без связи он прошёл бы за свежую копию.
  private fun BoardFacts.decideMissingBoard(): StepResult {
      val candidates = owned.filter { board ->
          board.title == repositoryName && board.linkedCount == 0 && board.id != template.id
      }
      val fresh = candidates.singleOrNull()
          ?.takeIf { board -> board.itemCount == 0 }
      val action = when {
          candidates.isEmpty() -> BoardAction.CopyBoard(
              templateId = template.id,
              ownerId = ownerId,
              title = repositoryName,
          )

          fresh != null -> BoardAction.LinkBoard(
              boardId = fresh.id,
              url = fresh.url,
              repositoryId = repositoryId,
          )

          else -> null
      }
      if (action != null) {
          return StepResult(
              area = AREA,
              actions = listOf(action),
              messages = emptyList(),
          )
      }
      val urls = candidates.joinToString(separator = SEPARATOR) { board -> board.url }
      return createDeviationResult(text = "несвязанные доски «$repositoryName»: $urls — привяжите вручную")
  }

  // Без поля Status статусы не сверить — остальное не проверяется.
  private fun BoardFacts.decideLinkedBoard(board: LinkedBoard): StepResult {
      val field = board.statusField
          ?: return createDeviationResult(text = "на доске ${board.url} нет поля Status")
      val update = BoardAction.UpdateStatusOptions(fieldId = field.id, options = orderStatusOptions(field.options))
          .takeIf { action -> action.options.any { option -> option.id == null } }
      return StepResult(
          area = AREA,
          actions = listOfNotNull(update),
          messages = listOfNotNull(
              decideExtraStatuses(field.options),
              decideDisabledWorkflows(board),
          ),
      )
  }

  // Порядок вариантов — порядок колонок доски: статусы стандарта по порядку, затем статусы проекта. Текущие — со своими
  // id: без id GitHub выдаст новые, и задачи потеряют статус.
  private fun orderStatusOptions(current: List<StatusOption>): List<StatusOption> {
      val byName = current.associateBy { option -> option.name }
      val standard = Status.entries.map { status ->
          byName[status.title] ?: StatusOption(
              name = status.title,
              color = NEW_OPTION_COLOR,
              description = "",
          )
      }
      return standard + current.filter { option -> option.name !in STANDARD_STATUSES }
  }

  // Лишние статусы не удаляются: удаление сотрёт статус задачам на них.
  private fun decideExtraStatuses(current: List<StatusOption>): StepMessage? {
      val extra = current.map { option -> option.name }
          .filter { name -> name !in STANDARD_STATUSES }
      if (extra.isEmpty()) return null
      val names = extra.joinToString(separator = SEPARATOR)
      return StepMessage(
          kind = MessageKind.NOTE,
          text = "статусы вне стандарта: $names — не удаляются: на них могут стоять задачи",
      )
  }

  // Workflow включает человек: API их не включает.
  private fun BoardFacts.decideDisabledWorkflows(board: LinkedBoard): StepMessage? {
      val disabled = template.enabledWorkflows.filter { name -> name !in board.enabledWorkflows }
      if (disabled.isEmpty()) return null
      val names = disabled.joinToString(separator = SEPARATOR)
      return StepMessage(
          kind = MessageKind.DEVIATION,
          text = "выключены workflow: $names — включите: ${board.url}/workflows",
      )
  }

  private fun createDeviationResult(text: String): StepResult {
      return StepResult(
          area = AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*BoardFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`, покрытие `:core` — 100
- [x] 6. Коммит — тест и код вместе; в коммит входят и файлы Задачи 3 (`BoardTemplateAddress.kt`, `BoardTemplate.kt`, `LinkedBoard.kt`, `StatusField.kt`, `OwnerBoard.kt`, `BoardFacts.kt`, `BoardFactsSpec.kt`, `BoardFactsSpecData.kt`) и отметки плана

### Приёмка
- [x] Что даёт этот PR — проверено: каждая ветка решения из «Технических деталей» — случай спеки
- [x] Крайние случаи обработаны: шаблон, «my-service old», доска другого репозитория — не кандидаты; без поля Status workflow не проверяются
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: слой gh читает GraphQL-список одним JSON
**Объём:** расширение `GitHub.readGraphqlPages` и его спека; ≈ 3 файла

### Задача 5: `readGraphqlPages`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/ReadGraphqlPages.kt` — расширение `GitHub`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/ReadGraphqlPagesSpec.kt`, `ReadGraphqlPagesSpecData.kt`

- [x] 1. Падающий тест: аргументы `gh` — `--paginate --slurp`, переменные полями `-F`; запрос без `$endCursor` — `IllegalArgumentException`
  `ReadGraphqlPagesSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  const val GRAPHQL_PAGED_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){repository(owner:\$owner," +
      "name:\$name){projectsV2(first:20,after:\$endCursor){nodes{id} pageInfo{hasNextPage endCursor}}}}"
  const val GRAPHQL_UNPAGED_QUERY = "query{viewer{projectsV2(first:20){nodes{id}}}}"
  const val GRAPHQL_UNPAGED_MESSAGE = "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
  const val GRAPHQL_PAGES = "[{\"data\":{\"repository\":{\"projectsV2\":{\"nodes\":[{\"id\":\"PVT_7\"}]}}}}]"

  fun makeGraphqlPagesArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--paginate",
          "--slurp",
          "-f",
          "query=$GRAPHQL_PAGED_QUERY",
          "-F",
          "owner={owner}",
          "-F",
          "name={repo}",
      )
  }
  ```
  `ReadGraphqlPagesSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class ReadGraphqlPagesSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()

      shouldReturnTest(
          expected = GRAPHQL_PAGES,
          options = TestOptions(name = "все страницы: --slurp, переменные полями -F"),
      ) {
          every { gitHub.read(makeGraphqlPagesArgs()) } returns GRAPHQL_PAGES
          gitHub.readGraphqlPages(
              query = GRAPHQL_PAGED_QUERY,
              variables = mapOf("owner" to "{owner}", "name" to "{repo}"),
          )
      }

      shouldThrowWithMessageTest<IllegalArgumentException>(message = GRAPHQL_UNPAGED_MESSAGE) {
          gitHub.readGraphqlPages(query = GRAPHQL_UNPAGED_QUERY, variables = emptyMap())
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*ReadGraphqlPagesSpec*'` — падает: `Unresolved reference 'readGraphqlPages'`
- [x] 3. Минимальный код: `ReadGraphqlPages.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.github.GitHub.Companion.API

  private const val GRAPHQL = "graphql"
  private const val VARIABLE_FIELD = "-F"

  /**
   * Все страницы GraphQL-списка одним JSON — массив ответов (`--paginate --slurp`), для разбора в DTO. [query] обязан
   * принимать `$endCursor` и запрашивать `pageInfo`, иначе `gh` прочитает только первую страницу; [variables] — полями
   * `-F`, `{owner}` и `{repo}` `gh` подставляет сам. Расширение, а не функция [GitHub]: класс на пороге
   * `TooManyFunctions`.
   */
  fun GitHub.readGraphqlPages(query: String, variables: Map<String, String>): String {
      require("\$endCursor" in query && "pageInfo" in query) {
          "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
      }
      val queryArgs = listOf(
          API,
          GRAPHQL,
          "--paginate",
          "--slurp",
          "-f",
          "query=$query",
      )
      val fields = variables.flatMap { (name, value) -> listOf(VARIABLE_FIELD, "$name=$value") }
      return read(queryArgs + fields)
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*ReadGraphqlPagesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: страницы GraphQL-списка читаются одним JSON
- [x] Крайние случаи обработаны: запрос без `$endCursor` и `pageInfo` — отказ до вызова `gh`
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: ответ «доски репозитория» разбирается по DTO
**Объём:** 8 DTO, спека, образец; ≈ 10 файлов

### Задача 6: DTO досок репозитория
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GraphqlResponse.kt`, `NodesDto.kt`, `NodeIdDto.kt`, `RepositoryBoardsDto.kt`, `BoardRepositoryDto.kt`, `LinkedBoardDto.kt`, `StatusFieldDto.kt`, `WorkflowDto.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/repository_boards.json`

- [x] 1. Падающий тест: страница досок репозитория — поле Status, пустое поле (не одиночный выбор), `null`; `pageInfo` пропускается
  `scripts/adapters/src/test/resources/dto/github/repository_boards.json`:
  ```json
  {
    "data": {
      "repository": {
        "id": "R_1",
        "name": "my-service",
        "owner": {
          "id": "U_1"
        },
        "projectsV2": {
          "nodes": [
            {
              "id": "PVT_7",
              "url": "https://github.com/users/owner/projects/7",
              "field": {
                "id": "PVTSSF_1",
                "options": [
                  {
                    "id": "o1",
                    "name": "Backlog",
                    "color": "BLUE",
                    "description": "Ещё не взята"
                  }
                ]
              },
              "workflows": {
                "nodes": [
                  {
                    "name": "Item closed",
                    "enabled": true
                  },
                  {
                    "name": "Auto-archive items",
                    "enabled": false
                  }
                ]
              }
            },
            {
              "id": "PVT_8",
              "url": "https://github.com/users/owner/projects/8",
              "field": {},
              "workflows": {
                "nodes": []
              }
            },
            {
              "id": "PVT_9",
              "url": "https://github.com/users/owner/projects/9",
              "field": null,
              "workflows": {
                "nodes": []
              }
            }
          ],
          "pageInfo": {
            "hasNextPage": false,
            "endCursor": "Mw"
          }
        }
      }
    }
  }
  ```
  `GraphqlResponseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class GraphqlResponseSpec : BehaviorSpec({
      val repositoryBoards = GraphqlResponse(
          data = RepositoryBoardsDto(
              repository = BoardRepositoryDto(
                  id = "R_1",
                  name = "my-service",
                  owner = NodeIdDto(id = "U_1"),
                  boards = NodesDto(
                      nodes = listOf(
                          LinkedBoardDto(
                              id = "PVT_7",
                              url = "https://github.com/users/owner/projects/7",
                              workflows = NodesDto(
                                  nodes = listOf(
                                      WorkflowDto(name = "Item closed", isEnabled = true),
                                      WorkflowDto(name = "Auto-archive items", isEnabled = false),
                                  ),
                              ),
                              field = StatusFieldDto(
                                  options = listOf(
                                      StatusOptionDto(
                                          name = "Backlog",
                                          color = "BLUE",
                                          description = "Ещё не взята",
                                          id = "o1",
                                      ),
                                  ),
                                  id = "PVTSSF_1",
                              ),
                          ),
                          LinkedBoardDto(
                              id = "PVT_8",
                              url = "https://github.com/users/owner/projects/8",
                              workflows = NodesDto(nodes = emptyList()),
                              field = StatusFieldDto(),
                          ),
                          LinkedBoardDto(
                              id = "PVT_9",
                              url = "https://github.com/users/owner/projects/9",
                              workflows = NodesDto(nodes = emptyList()),
                          ),
                      ),
                  ),
              ),
          ),
      )

      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/repository_boards.json", expected = repositoryBoards)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GraphqlResponseSpec*'` — падает: `Unresolved reference 'GraphqlResponse'`
- [x] 3. Минимальный код
  `GraphqlResponse.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Ответ `gh api graphql`: [data] — поля запроса; страница списка с `--slurp` — тоже такой ответ. */
  @Serializable
  data class GraphqlResponse<T>(
      val data: T,
  )
  ```
  `NodesDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Связь GraphQL — только узлы [nodes]: `pageInfo` читает `gh --paginate`, DTO он не нужен. */
  @Serializable
  data class NodesDto<T>(
      val nodes: List<T>,
  )
  ```
  `NodeIdDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Узел GraphQL, от которого нужен только [id]. */
  @Serializable
  data class NodeIdDto(
      val id: String,
  )
  ```
  `RepositoryBoardsDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Поля запроса досок репозитория. */
  @Serializable
  data class RepositoryBoardsDto(
      val repository: BoardRepositoryDto,
  )
  ```
  `BoardRepositoryDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Репозиторий: владелец [owner] и связанные доски [boards] — одна страница. */
  @Serializable
  data class BoardRepositoryDto(
      val id: String,
      val name: String,
      val owner: NodeIdDto,
      @SerialName("projectsV2")
      val boards: NodesDto<LinkedBoardDto>,
  )
  ```
  `LinkedBoardDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Доска, связанная с репозиторием; [field] `null` — поля Status нет. */
  @Serializable
  data class LinkedBoardDto(
      val id: String,
      val url: String,
      val workflows: NodesDto<WorkflowDto>,
      val field: StatusFieldDto? = null,
  )
  ```
  `StatusFieldDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /**
   * Поле Status доски. Поле с этим именем не одиночного выбора GitHub отдаёт пустым объектом — фрагмент
   * `... on ProjectV2SingleSelectField` не совпал: [id] тогда `null`.
   */
  @Serializable
  data class StatusFieldDto(
      val options: List<StatusOptionDto> = emptyList(),
      val id: String? = null,
  )
  ```
  `WorkflowDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Workflow доски — встроенная автоматизация GitHub Projects. */
  @Serializable
  data class WorkflowDto(
      val name: String,
      @SerialName("enabled")
      val isEnabled: Boolean,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GraphqlResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6.1: тестовые данные задачи по KT-TEST
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpecData.kt`, `StatusOptionsRequestSpecData.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt`, `StatusOptionsRequestSpec.kt` — данные из тела спеки в `make…`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/BoardFactsSpecData.kt` — константы, KDoc → `//`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpecData.kt` — константа цвета
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/BoardActionHandlerSpecData.kt` — KDoc → `//`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/GitHubActionHandlerSpec.kt`, `GitHubActionHandlerSpecData.kt` — дубль `makeHandlerBoardLink` → `makeFreshBoardLink`
- Изменить: `plans/board-core.md` — код задач 7 и 8 по тем же правилам

- [x] 1. Тест: не применим — перенос данных без изменения поведения; проверка — те же спеки зелёные до и после
- [x] 2. Запуск до изменений: `./gradlew :core:test :adapters:test` — `BUILD SUCCESSFUL`
- [x] 3. Изменения
  `GraphqlResponseSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  fun makeRepositoryBoardsResponse(): GraphqlResponse<RepositoryBoardsDto> {
      return GraphqlResponse(
          data = RepositoryBoardsDto(
              repository = BoardRepositoryDto(
                  id = "R_1",
                  name = "my-service",
                  owner = NodeIdDto(id = "U_1"),
                  boards = NodesDto(
                      nodes = listOf(
                          makeStatusFieldBoard(),
                          makeNotSingleSelectBoard(),
                          makeNoStatusFieldBoard(),
                      ),
                  ),
              ),
          ),
      )
  }

  private fun makeStatusFieldBoard(): LinkedBoardDto {
      return LinkedBoardDto(
          id = "PVT_7",
          url = "https://github.com/users/owner/projects/7",
          workflows = makeBoardWorkflows(),
          field = StatusFieldDto(
              options = listOf(
                  StatusOptionDto(
                      name = "Backlog",
                      color = "BLUE",
                      description = "Ещё не взята",
                      id = "o1",
                  ),
              ),
              id = "PVTSSF_1",
          ),
      )
  }

  // Поле Status не одиночного выбора GitHub отдаёт пустым объектом.
  private fun makeNotSingleSelectBoard(): LinkedBoardDto {
      return LinkedBoardDto(
          id = "PVT_8",
          url = "https://github.com/users/owner/projects/8",
          workflows = NodesDto(nodes = emptyList()),
          field = StatusFieldDto(),
      )
  }

  private fun makeNoStatusFieldBoard(): LinkedBoardDto {
      return LinkedBoardDto(
          id = "PVT_9",
          url = "https://github.com/users/owner/projects/9",
          workflows = NodesDto(nodes = emptyList()),
      )
  }

  private fun makeBoardWorkflows(): NodesDto<WorkflowDto> {
      return NodesDto(
          nodes = listOf(
              WorkflowDto(name = "Item closed", isEnabled = true),
              WorkflowDto(name = "Auto-archive items", isEnabled = false),
          ),
      )
  }
  ```
  `GraphqlResponseSpec.kt` — тело спеки целиком:
  ```kotlin
  class GraphqlResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/repository_boards.json", expected = makeRepositoryBoardsResponse())
      }
  })
  ```
  `StatusOptionsRequestSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  const val STATUS_OPTIONS_RESOURCE = "dto/github/status_options_request.json"

  fun makeQuotedStatusOptionsRequest(): StatusOptionsRequest {
      return StatusOptionsRequest(
          query = "mutation { updateProjectV2Field }",
          variables = StatusOptionsVariablesDto(
              field = "PVTSSF_1",
              options = listOf(
                  StatusOptionDto(
                      name = "Backlog",
                      color = "BLUE",
                      description = "Задача \"на потом\"\nвторая строка",
                      id = "o1",
                  ),
                  StatusOptionDto(
                      name = "Groomed",
                      color = "GRAY",
                      description = "",
                  ),
              ),
          ),
      )
  }
  ```
  `StatusOptionsRequestSpec.kt` — тело спеки целиком:
  ```kotlin
  class StatusOptionsRequestSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldEncodeTest(value = makeQuotedStatusOptionsRequest(), resource = STATUS_OPTIONS_RESOURCE)
          shouldDecodeTest(resource = STATUS_OPTIONS_RESOURCE, expected = makeQuotedStatusOptionsRequest())
      }
  })
  ```
  `BoardFactsSpecData.kt`: после `const val SECOND_BOARD_URL = …` — `const val BOARD_ID = "PVT_7"`, `const val SECOND_BOARD_ID = "PVT_8"`, `const val NEW_STATUS_COLOR = "GRAY"`; все `"PVT_7"` → `BOARD_ID`, `"PVT_8"` → `SECOND_BOARD_ID`, `"GRAY"` → `NEW_STATUS_COLOR`; четыре `/** … */` (строки 8, 156, 174, 192) → `// …` с тем же текстом.
  `GitHubActionSpecData.kt`: после `const val BOARD_ACTION_STATUSES_REPORT = …` — `const val NEW_STATUS_COLOR = "GRAY"`; оба `"GRAY"` → `NEW_STATUS_COLOR`.
  `BoardActionHandlerSpecData.kt:15`: `/** Тело одной строкой: … */` → `// Тело одной строкой: …`.
  `GitHubActionHandlerSpec.kt`: три `makeHandlerBoardLink()` → `makeFreshBoardLink()`; в `GitHubActionHandlerSpecData.kt` удалить `makeHandlerBoardLink`.
  `plans/board-core.md`, задача 7: `val templateBoard`, `val ownerBoards` → `makeTemplateBoardResponse()`, `makeOwnerBoardsResponse()` в `GraphqlResponseSpecData.kt`; workflow шаблона — `makeBoardWorkflows()`; повторы `"PVT_7"`, `"my-service"`, URL доски 7 — константы `GRAPHQL_BOARD_ID`, `GRAPHQL_REPOSITORY_NAME`, `GRAPHQL_BOARD_URL`, и ими же заменить литералы в `makeStatusFieldBoard`; `shouldDecodeTest(…, expected = make…())`.
  `plans/board-core.md`, задача 8: в `BoardSetupFactsSpecData.kt` два `/** … */` → `// …`; повторы `"R_1"`, `"U_1"`, `"my-service"`, `"PVT_7"`, `"Item closed"` — константы `BOARD_FACTS_REPOSITORY_ID`, `BOARD_FACTS_OWNER_ID`, `BOARD_FACTS_REPOSITORY_NAME`, `BOARD_FACTS_BOARD_ID`, `BOARD_FACTS_ITEM_CLOSED` в `make…` (в JSON-строках литералы остаются — образец ответа).
- [x] 4. Запустить `./gradlew :core:test :adapters:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`; `grep -n "^    val .* = [A-Z][A-Za-z]*Dto\|^    val .* = GraphqlResponse\|^    val .* = StatusOptionsRequest" scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/StatusOptionsRequestSpec.kt` — пусто
- [x] 6. Коммит — данные и план вместе

### Приёмка
- [x] Что даёт этот PR — проверено: страница досок репозитория разбирается в DTO
- [x] Крайние случаи обработаны: поле Status — `{}` и `null`, выключенный workflow
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: ответы «шаблон» и «доски владельца» разбираются по DTO
**Объём:** 6 DTO, спека, 2 образца; ≈ 9 файлов

### Задача 7: DTO шаблона и досок владельца
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/OwnerDataDto.kt`, `TemplateOwnerDto.kt`, `TemplateBoardDto.kt`, `BoardOwnerDto.kt`, `OwnerBoardDto.kt`, `TotalCountDto.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GraphqlResponseSpec.kt`, `GraphqlResponseSpecData.kt` — два ответа
- Создать: `scripts/adapters/src/test/resources/dto/github/template_board.json`, `owner_boards.json`

- [x] 1. Падающий тест: ответ «шаблон» и страница «доски владельца»
  `template_board.json`:
  ```json
  {
    "data": {
      "repositoryOwner": {
        "projectV2": {
          "id": "PVT_template",
          "workflows": {
            "nodes": [
              {
                "name": "Item closed",
                "enabled": true
              },
              {
                "name": "Auto-archive items",
                "enabled": false
              }
            ]
          }
        }
      }
    }
  }
  ```
  `owner_boards.json`:
  ```json
  {
    "data": {
      "repositoryOwner": {
        "projectsV2": {
          "nodes": [
            {
              "id": "PVT_7",
              "title": "my-service",
              "url": "https://github.com/users/owner/projects/7",
              "items": {
                "totalCount": 0
              },
              "repositories": {
                "totalCount": 1
              }
            }
          ],
          "pageInfo": {
            "hasNextPage": false,
            "endCursor": "MQ"
          }
        }
      }
    }
  }
  ```
  В `GraphqlResponseSpecData.kt` — после строки `package` константы, перед `makeRepositoryBoardsResponse`, и две функции в конец файла:
  ```kotlin
  const val GRAPHQL_BOARD_ID = "PVT_7"
  const val GRAPHQL_REPOSITORY_NAME = "my-service"
  const val GRAPHQL_BOARD_URL = "https://github.com/users/owner/projects/7"

  fun makeTemplateBoardResponse(): GraphqlResponse<OwnerDataDto<TemplateOwnerDto>> {
      return GraphqlResponse(
          data = OwnerDataDto(
              repositoryOwner = TemplateOwnerDto(
                  board = TemplateBoardDto(
                      id = "PVT_template",
                      workflows = makeBoardWorkflows(),
                  ),
              ),
          ),
      )
  }

  fun makeOwnerBoardsResponse(): GraphqlResponse<OwnerDataDto<BoardOwnerDto>> {
      return GraphqlResponse(
          data = OwnerDataDto(
              repositoryOwner = BoardOwnerDto(
                  boards = NodesDto(
                      nodes = listOf(
                          OwnerBoardDto(
                              id = GRAPHQL_BOARD_ID,
                              title = GRAPHQL_REPOSITORY_NAME,
                              url = GRAPHQL_BOARD_URL,
                              items = TotalCountDto(totalCount = 0),
                              repositories = TotalCountDto(totalCount = 1),
                          ),
                      ),
                  ),
              ),
          ),
      )
  }
  ```
  в `makeRepositoryBoardsResponse` и `makeStatusFieldBoard` литералы `"my-service"`, `"PVT_7"` и URL доски 7 заменить на `GRAPHQL_REPOSITORY_NAME`, `GRAPHQL_BOARD_ID`, `GRAPHQL_BOARD_URL`.
  В `GraphqlResponseSpec.kt` — в `withJson`, после `shouldDecodeTest(resource = "dto/github/repository_boards.json", …)`:
  ```kotlin
          shouldDecodeTest(resource = "dto/github/template_board.json", expected = makeTemplateBoardResponse())
          shouldDecodeTest(resource = "dto/github/owner_boards.json", expected = makeOwnerBoardsResponse())
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GraphqlResponseSpec*'` — падает: `Unresolved reference 'OwnerDataDto'`
- [x] 3. Минимальный код
  `OwnerDataDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Поля запроса по владельцу; [repositoryOwner] `null` — владельца с таким логином нет. */
  @Serializable
  data class OwnerDataDto<T>(
      val repositoryOwner: T? = null,
  )
  ```
  `TemplateOwnerDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Владелец доски-шаблона; [board] `null` — доски с таким номером нет или к ней нет доступа. */
  @Serializable
  data class TemplateOwnerDto(
      @SerialName("projectV2")
      val board: TemplateBoardDto? = null,
  )
  ```
  `TemplateBoardDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Доска-шаблон: id для копии и её workflow. */
  @Serializable
  data class TemplateBoardDto(
      val id: String,
      val workflows: NodesDto<WorkflowDto>,
  )
  ```
  `BoardOwnerDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Владелец репозитория и его доски [boards] — одна страница. */
  @Serializable
  data class BoardOwnerDto(
      @SerialName("projectsV2")
      val boards: NodesDto<OwnerBoardDto>,
  )
  ```
  `OwnerBoardDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Доска владельца: [items] — карточки, [repositories] — связанные репозитории. */
  @Serializable
  data class OwnerBoardDto(
      val id: String,
      val title: String,
      val url: String,
      val items: TotalCountDto,
      val repositories: TotalCountDto,
  )
  ```
  `TotalCountDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Число узлов связи GraphQL без самих узлов. */
  @Serializable
  data class TotalCountDto(
      val totalCount: Int,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GraphqlResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: ответ шаблона и страница досок владельца разбираются в DTO
- [x] Крайние случаи обработаны: `pageInfo` пропускается, выключенный workflow шаблона
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 7: шаг «доска» работает по схеме ядра
**Объём:** порт, сборщик и спеки, `SetupFacts` со спекой, `AdapterFactSource` со спекой, `SetupModule`, два бейзлайна detekt, `WorkspaceComponentSpec` с данными, `FindingSpec` с данными (покрытие `:scripts`); удаление `BoardSetup` со спеками; правки по ревью — `@SerialName` в 15 DTO слоя `github`, константа в сборщике, случаи сборщика; ≈ 31 файл (удалённые файлы не считаются; сборщик и его спеки уже в счёте, 15 DTO добавлены задачей 10)

### Задача 8: порт и сборщик фактов доски
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BoardSetupFactSource.kt` — порт
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:14` — строка порта
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt` — сборщик
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFactsSpec.kt`, `BoardSetupFactsSpecData.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SetupFacts.kt` — композит шагов `setup`: делегирует порты `RepositorySetupFactSource` и `BoardSetupFactSource`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/SetupFactsSpec.kt` — делегирование обоих портов
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — параметр `setup: SetupFacts` вместо `repositorySetup`, делегаты `by setup`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — параметр `setup` и случай `getBoard()`

- [x] 1. Падающий тест: запросы сборщика, страницы, «доски владельца — только при 0 связанных», сбои, делегирование `SetupFacts`
  `BoardSetupFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.action.StatusOption
  import io.github.nakulov.standards.setup.BoardFacts
  import io.github.nakulov.standards.setup.BoardTemplate
  import io.github.nakulov.standards.setup.LinkedBoard
  import io.github.nakulov.standards.setup.OwnerBoard
  import io.github.nakulov.standards.setup.StatusField

  const val BOARD_FACTS_TEMPLATE_PATH = "/install/templates/github/board.yml"
  const val BOARD_FACTS_TEMPLATE_TEXT = "owner: owner\nnumber: 12\n"
  const val BOARD_FACTS_NO_TEMPLATE_MESSAGE = "templates/github/board.yml: нет в установке task — переустановите"
  const val BOARD_FACTS_UNREADABLE_MESSAGE = "/install/templates/github/board.yml: не прочитан — проверьте права"
  const val BOARD_FACTS_MISSING_TEMPLATE_MESSAGE = "доска-шаблон owner/12 из templates/github/board.yml не найдена " +
      "или недоступна"
  const val BOARD_FACTS_URL = "https://github.com/users/owner/projects/7"
  const val BOARD_FACTS_REPOSITORY_ID = "R_1"
  const val BOARD_FACTS_OWNER_ID = "U_1"
  const val BOARD_FACTS_REPOSITORY_NAME = "my-service"
  const val BOARD_FACTS_BOARD_ID = "PVT_7"
  const val BOARD_FACTS_ITEM_CLOSED = "Item closed"
  const val BOARD_FACTS_REPOSITORY_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
      "repository(owner:\$owner,name:\$name){id name owner{id} projectsV2(first:20,after:\$endCursor){nodes{id url " +
      "field(name:\"Status\"){... on ProjectV2SingleSelectField{id options{id name color description}}} " +
      "workflows(first:50){nodes{name enabled}}} pageInfo{hasNextPage endCursor}}}}"
  const val BOARD_FACTS_TEMPLATE_QUERY = "query(\$owner:String!,\$number:Int!){repositoryOwner(login:\$owner){" +
      "... on ProjectV2Owner{projectV2(number:\$number){id workflows(first:50){nodes{name enabled}}}}}}"
  const val BOARD_FACTS_OWNER_QUERY = "query(\$owner:String!,\$endCursor:String){repositoryOwner(login:\$owner){" +
      "... on ProjectV2Owner{projectsV2(first:50,after:\$endCursor){nodes{id title url items{totalCount} " +
      "repositories{totalCount}} pageInfo{hasNextPage endCursor}}}}}"

  // Две страницы: доска с полем Status, доска с полем не одиночного выбора ({}), доска без поля (null).
  const val BOARD_FACTS_LINKED_PAGES = "[" +
      "{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\",\"owner\":{\"id\":\"U_1\"}," +
      "\"projectsV2\":{\"nodes\":[{\"id\":\"PVT_7\",\"url\":\"$BOARD_FACTS_URL\",\"field\":{\"id\":\"PVTSSF_1\"," +
      "\"options\":[{\"id\":\"o1\",\"name\":\"Backlog\",\"color\":\"BLUE\",\"description\":\"Ещё не взята\"}]}," +
      "\"workflows\":{\"nodes\":[{\"name\":\"Item closed\",\"enabled\":true}," +
      "{\"name\":\"Auto-archive items\",\"enabled\":false}]}}]}}}}," +
      "{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\",\"owner\":{\"id\":\"U_1\"}," +
      "\"projectsV2\":{\"nodes\":[" +
      "{\"id\":\"PVT_8\",\"url\":\"https://github.com/users/owner/projects/8\",\"field\":{}," +
      "\"workflows\":{\"nodes\":[]}}," +
      "{\"id\":\"PVT_9\",\"url\":\"https://github.com/users/owner/projects/9\",\"field\":null," +
      "\"workflows\":{\"nodes\":[]}}]}}}}" +
      "]"
  const val BOARD_FACTS_NO_LINKED_PAGES = "[{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\"," +
      "\"owner\":{\"id\":\"U_1\"},\"projectsV2\":{\"nodes\":[]}}}}]"
  const val BOARD_FACTS_TEMPLATE = "{\"data\":{\"repositoryOwner\":{\"projectV2\":{\"id\":\"PVT_template\"," +
      "\"workflows\":{\"nodes\":[{\"name\":\"Item closed\",\"enabled\":true}," +
      "{\"name\":\"Auto-archive items\",\"enabled\":false}]}}}}}"
  const val BOARD_FACTS_MISSING_TEMPLATE = "{\"data\":{\"repositoryOwner\":{\"projectV2\":null}}}"

  // Владельца из `board.yml` нет: опечатка в `owner` или нет доступа.
  const val BOARD_FACTS_MISSING_OWNER = "{\"data\":{\"repositoryOwner\":null}}"
  const val BOARD_FACTS_OWNER_PAGES = "[{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
      "{\"id\":\"PVT_7\",\"title\":\"my-service\",\"url\":\"$BOARD_FACTS_URL\",\"items\":{\"totalCount\":0}," +
      "\"repositories\":{\"totalCount\":0}}]}}}}]"
  const val BOARD_FACTS_BROKEN_PAGES = "[{\"data\":{}}]"

  fun makeRepositoryBoardsArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--paginate",
          "--slurp",
          "-f",
          "query=$BOARD_FACTS_REPOSITORY_QUERY",
          "-F",
          "owner={owner}",
          "-F",
          "name={repo}",
      )
  }

  fun makeBoardTemplateArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "-f",
          "query=$BOARD_FACTS_TEMPLATE_QUERY",
          "-f",
          "owner=owner",
          "-F",
          "number=12",
      )
  }

  fun makeOwnerBoardsArgs(): List<String> {
      return listOf(
          "api",
          "graphql",
          "--paginate",
          "--slurp",
          "-f",
          "query=$BOARD_FACTS_OWNER_QUERY",
          "-F",
          "owner={owner}",
      )
  }

  fun makeLinkedBoardsFacts(): BoardFacts {
      return BoardFacts(
          repositoryId = BOARD_FACTS_REPOSITORY_ID,
          ownerId = BOARD_FACTS_OWNER_ID,
          repositoryName = BOARD_FACTS_REPOSITORY_NAME,
          linked = listOf(
              LinkedBoard(
                  id = BOARD_FACTS_BOARD_ID,
                  url = BOARD_FACTS_URL,
                  enabledWorkflows = listOf(BOARD_FACTS_ITEM_CLOSED),
                  statusField = StatusField(
                      id = "PVTSSF_1",
                      options = listOf(
                          StatusOption(
                              name = "Backlog",
                              color = "BLUE",
                              description = "Ещё не взята",
                              id = "o1",
                          ),
                      ),
                  ),
              ),
              LinkedBoard(
                  id = "PVT_8",
                  url = "https://github.com/users/owner/projects/8",
                  enabledWorkflows = emptyList(),
              ),
              LinkedBoard(
                  id = "PVT_9",
                  url = "https://github.com/users/owner/projects/9",
                  enabledWorkflows = emptyList(),
              ),
          ),
          owned = emptyList(),
          template = makeFactsBoardTemplate(),
      )
  }

  fun makeFreshCopyOwnerFacts(): BoardFacts {
      return BoardFacts(
          repositoryId = BOARD_FACTS_REPOSITORY_ID,
          ownerId = BOARD_FACTS_OWNER_ID,
          repositoryName = BOARD_FACTS_REPOSITORY_NAME,
          linked = emptyList(),
          owned = listOf(
              OwnerBoard(
                  id = BOARD_FACTS_BOARD_ID,
                  title = BOARD_FACTS_REPOSITORY_NAME,
                  url = BOARD_FACTS_URL,
                  itemCount = 0,
                  linkedCount = 0,
              ),
          ),
          template = makeFactsBoardTemplate(),
      )
  }

  private fun makeFactsBoardTemplate(): BoardTemplate {
      return BoardTemplate(id = "PVT_template", enabledWorkflows = listOf(BOARD_FACTS_ITEM_CLOSED))
  }
  ```
  `BoardSetupFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowExactlyTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.GitHub
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class BoardSetupFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val fileSystem = makeFactsFileSystem()
      val facts = BoardSetupFacts(gitHub, launch = makeFactsLaunch(fileSystem))

      // Доски владельца не заглушены: их запрос уронил бы тест.
      given(name = "связанные доски на двух страницах — доски владельца не читаются") {
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_LINKED_PAGES
          every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
          shouldReturnTest(makeLinkedBoardsFacts()) {
              facts.getBoard()
          }
      }

      given(name = "связанных досок нет — доски владельца прочитаны") {
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_NO_LINKED_PAGES
          every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
          every { gitHub.read(makeOwnerBoardsArgs()) } returns BOARD_FACTS_OWNER_PAGES
          shouldReturnTest(makeFreshCopyOwnerFacts()) {
              facts.getBoard()
          }
      }

      withGivens(
          nameFn = { case -> "доска-шаблон недоступна: ${case.arg1}" },
          case(arg1 = "доски с таким номером нет", arg2 = BOARD_FACTS_MISSING_TEMPLATE),
          case(arg1 = "владельца с таким логином нет", arg2 = BOARD_FACTS_MISSING_OWNER),
      ) { name, response ->
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_LINKED_PAGES
          every { gitHub.read(makeBoardTemplateArgs()) } returns response
          shouldThrowWithMessageTest<TaskError.Failure>(
              message = BOARD_FACTS_MISSING_TEMPLATE_MESSAGE,
              options = TestOptions(name),
          ) {
              facts.getBoard()
          }
      }

      given(name = "ответ досок не по DTO") {
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_BROKEN_PAGES
          shouldThrowExactlyTest<TaskError.Failure> {
              facts.getBoard()
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_NO_TEMPLATE_MESSAGE) {
          facts.getBoard()
      }

      given(name = "папка на месте board.yml — не читается") {
          makeFactsFolder(fileSystem, path = BOARD_FACTS_TEMPLATE_PATH)
          shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_UNREADABLE_MESSAGE) {
              facts.getBoard()
          }
      }
  })
  ```
  `SetupFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class SetupFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val repository = mockk<RepositorySetupFacts> {
          every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
          every { getRulesets() } returns makeNoDevRulesetFacts()
      }
      val board = mockk<BoardSetupFacts> {
          every { getBoard() } returns makeLinkedBoardsFacts()
      }
      val facts = SetupFacts(repository = repository, board = board)

      shouldReturnTest(expected = makeCommitMessagesSettingsFacts()) {
          facts.getRepositorySettings()
      }

      shouldReturnTest(expected = makeNoDevRulesetFacts()) {
          facts.getRulesets()
      }

      shouldReturnTest(expected = makeLinkedBoardsFacts()) {
          facts.getBoard()
      }
  })
  ```
  В `AdapterFactSourceSpec.kt`: блок `val repositorySetup = mockk<RepositorySetupFacts> { … }` заменить блоком
  ```kotlin
      val setup = mockk<SetupFacts> {
          every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
          every { getRulesets() } returns makeNoDevRulesetFacts()
          every { getBoard() } returns makeLinkedBoardsFacts()
      }
  ```
  в вызове `AdapterFactSource(` строку `repositorySetup = repositorySetup,` заменить на `setup = setup,`; в конец спеки, перед `})`:
  ```kotlin

      shouldReturnTest(expected = makeLinkedBoardsFacts()) {
          source.getBoard()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*BoardSetupFactsSpec*' --tests '*SetupFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `Unresolved reference 'BoardSetupFacts'`
- [x] 3. Минимальный код
  `BoardSetupFactSource.kt`:
  ```kotlin
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.setup.BoardFacts

  /** Факты шага `setup` «доска» — только чтение; реализация — `:adapters`. */
  interface BoardSetupFactSource {

      /** Доски репозитория и доска-шаблон из `board.yml`; доски владельца — только когда связанных нет. */
      fun getBoard(): BoardFacts
  }
  ```
  В `FactSource.kt` — после `RepositorySetupFactSource` строка порта:
  ```kotlin
  interface FactSource :
      GitFactSource,
      GitHubFactSource,
      FileFactSource,
      SettingsFactSource,
      InitialBranchFactSource,
      RepositorySetupFactSource,
      BoardSetupFactSource
  ```
  `BoardSetupFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.action.StatusOption
  import io.github.nakulov.standards.fact.BoardSetupFactSource
  import io.github.nakulov.standards.setup.BoardFacts
  import io.github.nakulov.standards.setup.BoardTemplate
  import io.github.nakulov.standards.setup.BoardTemplateAddress
  import io.github.nakulov.standards.setup.LinkedBoard
  import io.github.nakulov.standards.setup.OwnerBoard
  import io.github.nakulov.standards.setup.StatusField
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.BoardOwnerDto
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHubJson
  import io.github.nakulov.standards.task.github.GraphqlResponse
  import io.github.nakulov.standards.task.github.LinkedBoardDto
  import io.github.nakulov.standards.task.github.NodesDto
  import io.github.nakulov.standards.task.github.OwnerBoardDto
  import io.github.nakulov.standards.task.github.OwnerDataDto
  import io.github.nakulov.standards.task.github.RepositoryBoardsDto
  import io.github.nakulov.standards.task.github.StatusFieldDto
  import io.github.nakulov.standards.task.github.StatusOptionDto
  import io.github.nakulov.standards.task.github.TemplateOwnerDto
  import io.github.nakulov.standards.task.github.WorkflowDto
  import io.github.nakulov.standards.task.github.readGraphqlPages
  import jakarta.inject.Inject
  import kotlinx.serialization.builtins.ListSerializer
  import java.io.IOException
  import kotlin.io.path.notExists
  import kotlin.io.path.readText

  private const val BOARD_TEMPLATE = "templates/github/board.yml"
  private const val NOT_INSTALLED = "нет в установке task — переустановите"
  private const val GRAPHQL = "graphql"
  private const val OWNER = "owner"
  private const val REPOSITORY_BOARDS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
      "repository(owner:\$owner,name:\$name){id name owner{id} projectsV2(first:20,after:\$endCursor){nodes{id url " +
      "field(name:\"Status\"){... on ProjectV2SingleSelectField{id options{id name color description}}} " +
      "workflows(first:50){nodes{name enabled}}} pageInfo{hasNextPage endCursor}}}}"
  private const val TEMPLATE_QUERY = "query(\$owner:String!,\$number:Int!){repositoryOwner(login:\$owner){" +
      "... on ProjectV2Owner{projectV2(number:\$number){id workflows(first:50){nodes{name enabled}}}}}}"
  private const val OWNER_BOARDS_QUERY = "query(\$owner:String!,\$endCursor:String){repositoryOwner(login:\$owner){" +
      "... on ProjectV2Owner{projectsV2(first:50,after:\$endCursor){nodes{id title url items{totalCount} " +
      "repositories{totalCount}} pageInfo{hasNextPage endCursor}}}}}"
  private val REPOSITORY_VARIABLES = mapOf(OWNER to "{owner}", "name" to "{repo}")
  private val OWNER_VARIABLES = mapOf(OWNER to "{owner}")
  private val REPOSITORY_BOARDS_PAGES = ListSerializer(GraphqlResponse.serializer(RepositoryBoardsDto.serializer()))
  private val TEMPLATE_RESPONSE = GraphqlResponse.serializer(OwnerDataDto.serializer(TemplateOwnerDto.serializer()))
  private val OWNER_BOARDS_PAGES = ListSerializer(
      GraphqlResponse.serializer(OwnerDataDto.serializer(BoardOwnerDto.serializer())),
  )

  /**
   * Факты шага `setup` «доска»: `gh api graphql` с разбором по DTO. Доски владельца читаются, только когда связанных нет,
   * и все — без `query:`: поиск идёт через индекс, и копия прошлого прохода могла в него ещё не попасть. Ошибки `gh` и
   * ответ не по DTO идут дальше без обёртки, как в [RepositorySetupFacts].
   */
  class BoardSetupFacts
  @Inject constructor(
      private val gitHub: GitHub,
      private val launch: Launch,
  ) : BoardSetupFactSource {

      // Шаблон — до запросов к GitHub: сломанная установка падает сразу, без лишних вызовов `gh`.
      override fun getBoard(): BoardFacts {
          val address = BoardFacts.parseBoardTemplate(text = readBoardTemplate(), file = BOARD_TEMPLATE)
          val pages = GitHubJson.decode(
              REPOSITORY_BOARDS_PAGES,
              gitHub.readGraphqlPages(REPOSITORY_BOARDS_QUERY, REPOSITORY_VARIABLES),
          )
          val repository = pages.first()
              .data
              .repository
          val linked = pages.flatMap { page ->
              page.data
                  .repository
                  .boards
                  .nodes
          }
              .map { board -> toLinkedBoard(board) }
          val template = readTemplate(address)
          return BoardFacts(
              repositoryId = repository.id,
              ownerId = repository.owner
                  .id,
              repositoryName = repository.name,
              linked = linked,
              owned = if (linked.isEmpty()) readOwnerBoards() else emptyList(),
              template = template,
          )
      }

      // Доски-шаблона с таким номером нет или к ней нет доступа — GitHub отвечает null: копию не из чего создать.
      private fun readTemplate(address: BoardTemplateAddress): BoardTemplate {
          val args = listOf(
              API,
              GRAPHQL,
              "-f",
              "query=$TEMPLATE_QUERY",
              "-f",
              "$OWNER=${address.owner}",
              "-F",
              "number=${address.number}",
          )
          val board = GitHubJson.decode(TEMPLATE_RESPONSE, gitHub.read(args))
              .data
              .repositoryOwner
              ?.board
              ?: throw TaskError.Failure(
                  message = "доска-шаблон ${address.owner}/${address.number} из $BOARD_TEMPLATE не найдена " +
                      "или недоступна",
              )
          return BoardTemplate(id = board.id, enabledWorkflows = toEnabledNames(board.workflows))
      }

      private fun readOwnerBoards(): List<OwnerBoard> {
          val pages = GitHubJson.decode(
              OWNER_BOARDS_PAGES,
              gitHub.readGraphqlPages(OWNER_BOARDS_QUERY, OWNER_VARIABLES),
          )
          return pages.flatMap { page ->
              page.data
                  .repositoryOwner
                  ?.boards
                  ?.nodes
                  .orEmpty()
          }
              .map { board -> toOwnerBoard(board) }
      }

      private fun toLinkedBoard(board: LinkedBoardDto): LinkedBoard {
          return LinkedBoard(
              id = board.id,
              url = board.url,
              enabledWorkflows = toEnabledNames(board.workflows),
              statusField = toStatusField(board.field),
          )
      }

      // Поле Status не одиночного выбора приходит пустым объектом — для доски это то же, что «нет поля Status».
      private fun toStatusField(field: StatusFieldDto?): StatusField? {
          if (field == null) return null
          val id = field.id ?: return null
          return StatusField(
              id = id,
              options = field.options
                  .map { option -> toStatusOption(option) },
          )
      }

      private fun toStatusOption(option: StatusOptionDto): StatusOption {
          return StatusOption(
              name = option.name,
              color = option.color,
              description = option.description,
              id = option.id,
          )
      }

      private fun toEnabledNames(workflows: NodesDto<WorkflowDto>): List<String> {
          return workflows.nodes
              .filter { workflow -> workflow.isEnabled }
              .map { workflow -> workflow.name }
      }

      private fun toOwnerBoard(board: OwnerBoardDto): OwnerBoard {
          return OwnerBoard(
              id = board.id,
              title = board.title,
              url = board.url,
              itemCount = board.items
                  .totalCount,
              linkedCount = board.repositories
                  .totalCount,
          )
      }

      // Нет шаблона в установке — установка неполная, не читается — сбой с причиной, как readLabelsTemplate() в
      // RepositorySetupFacts: решать по неполным фактам нельзя.
      private fun readBoardTemplate(): String {
          val file = launch.pluginRoot
              .resolve(BOARD_TEMPLATE)
          if (file.notExists()) throw TaskError.Failure(message = "$BOARD_TEMPLATE: $NOT_INSTALLED")
          return try {
              file.readText()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
          }
      }
  }
  ```
  `SetupFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.BoardSetupFactSource
  import io.github.nakulov.standards.fact.RepositorySetupFactSource
  import jakarta.inject.Inject

  /**
   * Факты шагов `setup`: каждый шаг — своим сборщиком, здесь только делегирование портов.
   * Новые шаги `setup` добавляются сюда, конструктор [AdapterFactSource] от них не растёт.
   */
  class SetupFacts
  @Inject constructor(
      repository: RepositorySetupFacts,
      board: BoardSetupFacts,
  ) : RepositorySetupFactSource by repository,
      BoardSetupFactSource by board
  ```
  В `AdapterFactSource.kt`: импорты `BoardSetupFactSource` и `RepositorySetupFactSource` остаются; в конструкторе параметры `repositorySetup: RepositorySetupFacts,` и `boardSetup: BoardSetupFacts,` заменить одним `setup: SetupFacts,`; в списке делегатов — `RepositorySetupFactSource by setup,` и `BoardSetupFactSource by setup` (последняя без запятой):
  ```kotlin
      initialBranch: RepositoryBranchFacts,
      setup: SetupFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub,
      FileFactSource by file,
      SettingsFactSource by settings,
      InitialBranchFactSource by initialBranch,
      RepositorySetupFactSource by setup,
      BoardSetupFactSource by setup
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*BoardSetupFactsSpec*' --tests '*SetupFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (Dagger создаёт `BoardSetupFacts` и `SetupFacts` по `@Inject constructor`)
- [x] 6. Коммит — тест и код вместе

### Задача 9: шаг в графе, `BoardSetup` удалён
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:7,20,26,28,55–92` — `createBoardEntry()`; уходят `BoardSetup`, `GitHub`, `readText`, `BOARD`, `readTemplate`, параметры `provideEntries`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/BoardSetup.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/BoardSetupSpec.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/BoardSetupSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml:7,10–13,55`, `scripts/detekt-baseline-test.xml:10–16,61,76–79,277–279` — удалить строки `BoardSetup.kt`, `BoardSetupSpec.kt`, `BoardSetupSpecData.kt`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponentSpec.kt`, `WorkspaceComponentSpecData.kt` — `makePluginDirectory()` в спеке → `makeWorkDirectory()`; удалить функцию `makePluginDirectory`, константы `BOARD_TEMPLATE`, `BOARD_TEMPLATE_TEXT`, импорты `createDirectories`, `writeText`: `provideEntries()` больше не читает шаблон
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/FindingSpec.kt`, `FindingSpecData.kt` — `line()` и `failing` семи статусов `Finding`. Причина: строки `Finding` и `Finding.Status` в `:scripts` покрывали только спеки старых шагов; после удаления `BoardSetupSpec` покрытие модуля 96,67 % (843 из 872 строк) при пороге 97 %, порог не снижается (KT-TEST-7). 15 строк `Finding` — после спеки 858 из 872 (98,4 %). `Finding.kt` не меняется (ограничения)

- [x] 1. Тест: не применим — замена записи в списке графа без логики; поведение шага проверено спеками задач 4 и 8, порядок шагов — сборкой графа Dagger (`:app:check`)
- [x] 2. Запуск до изменений: не применим (тест не пишется)
- [x] 3. Изменения
  `SetupModule.kt`: импорты — удалить `io.github.nakulov.standards.setup.BoardSetup`, `io.github.nakulov.standards.task.github.GitHub`, `kotlin.io.path.readText`; добавить `io.github.nakulov.standards.setup.decideBoardSetup` (по алфавиту — перед `decideGitignoreBlock`); удалить `private const val BOARD = "templates/github/board.yml"`; `provideEntries` —
  ```kotlin
      @Provides
      fun provideEntries(): List<@JvmSuppressWildcards SetupEntry> {
          return listOf(
              createStandardFilesEntry(),
              createPythonConfigEntry(),
              createGitignoreEntry(),
              createPluginSettingsEntry(),
              createInitialBranchEntry(),
              createRepositorySettingsEntry(),
              createRulesetsEntry(),
              createLabelsEntry(),
              createBoardEntry(),
              createTaskLinkEntry(),
          )
      }
  ```
  удалить функцию `readTemplate(launch, path)` из объекта; после `createLabelsEntry()` —
  ```kotlin

  private fun createBoardEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getBoard()
                  .decideBoardSetup()
          },
      )
  }
  ```
  Удалить три файла `BoardSetup*`. В `WorkspaceComponentSpec*` вернуть `makeWorkDirectory()`, удалить `makePluginDirectory` и её константы и импорты — шаблон граф больше не читает. В бейзлайнах удалить все строки `<ID>…</ID>` с `BoardSetup.kt`, `BoardSetupSpec.kt`, `BoardSetupSpecData.kt` — только их, другие не трогать.
- [x] 4. Тесты на `Finding` для порога покрытия `:scripts`. Падающий тест не применим: спеки проверяют существующее поведение `Finding`, код не меняется; порог до них не проходит (`:scripts:koverVerify` — 96,67 % при 97 %), после — проходит
  `FindingSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  const val FINDING_AREA = "доска"
  const val FINDING_TEXT = "нужна доска"

  fun makeFinding(status: Finding.Status): Finding {
      return Finding(status = status, area = FINDING_AREA, text = FINDING_TEXT)
  }
  ```
  `FindingSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FindingSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "строка отчёта: ${case.arg1}" },
          case(arg1 = Finding.Status.OK, arg2 = "[ok] доска: нужна доска"),
          case(arg1 = Finding.Status.FIXED, arg2 = "[исправлено] доска: нужна доска"),
          case(arg1 = Finding.Status.DEVIATION, arg2 = "[отклонение] доска: нужна доска"),
          case(arg1 = Finding.Status.NEEDS_CONFIRM, arg2 = "[нужен --confirm] доска: нужна доска"),
          case(arg1 = Finding.Status.UNAVAILABLE, arg2 = "[недоступно] доска: нужна доска"),
          case(arg1 = Finding.Status.WAITING_CI, arg2 = "[ждёт CI] доска: нужна доска"),
          case(arg1 = Finding.Status.NOTE, arg2 = "[заметка] доска: нужна доска"),
      ) { status, expected ->
          shouldReturnTest(expected) {
              makeFinding(status).line()
          }
      }

      withGivens(
          nameFn = { case -> "роняет проверку: ${case.arg1}" },
          case(arg1 = Finding.Status.OK, arg2 = false),
          case(arg1 = Finding.Status.FIXED, arg2 = false),
          case(arg1 = Finding.Status.DEVIATION, arg2 = true),
          case(arg1 = Finding.Status.NEEDS_CONFIRM, arg2 = true),
          case(arg1 = Finding.Status.UNAVAILABLE, arg2 = false),
          case(arg1 = Finding.Status.WAITING_CI, arg2 = false),
          case(arg1 = Finding.Status.NOTE, arg2 = false),
      ) { status, expected ->
          shouldReturnTest(expected) {
              status.failing
          }
      }
  })
  ```
- [x] 5. Запустить `./gradlew :scripts:test --tests '*FindingSpec*'` — `BUILD SUCCESSFUL`, 14 случаев зелёные
- [x] 6. Запустить `./gradlew build` — `BUILD SUCCESSFUL` (`:scripts:koverVerify` — покрытие строк не ниже 97 %)
- [x] 7. Запустить `./gradlew check` — `BUILD SUCCESSFUL`; `grep -rn "BoardSetup\b\|BoardSetup\.\|BoardSetupSpec" scripts` — пусто (кроме `BoardSetupFact…`)
- [x] 8. Коммит — изменения, удаления и спека `Finding` вместе

### Задача 10: правки по ревью
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFactsSpecData.kt`, `BoardSetupFactsSpec.kt` — случаи «сбой `gh`», «доски владельца: две страницы», «владельца нет» (находки ревью В1, В2)
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/` — `@SerialName` на каждое поле конструктора в 15 DTO: `GraphqlResponse.kt`, `NodesDto.kt`, `NodeIdDto.kt`, `TotalCountDto.kt`, `OwnerDataDto.kt`, `OwnerBoardDto.kt`, `LinkedBoardDto.kt`, `TemplateBoardDto.kt`, `StatusFieldDto.kt`, `StatusOptionDto.kt`, `StatusOptionsRequest.kt`, `StatusOptionsVariablesDto.kt`, `BoardRepositoryDto.kt`, `RepositoryBoardsDto.kt`, `WorkflowDto.kt` (СВ1, KT-CLASS-11). `BoardOwnerDto.kt` и `TemplateOwnerDto.kt` уже с `@SerialName` на всех полях
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/BoardSetupFacts.kt` — литерал `"-f"` → константа файла `FIELD` (СВ2, KT-CLASS-3)

Вне задачи (минорные находки, пользователь не берёт): М1, М2, СМ1, СМ2. DTO старых областей (`LabelDto`, `Ref*`, `Ruleset*`, `StatusCheckDto`) без `@SerialName` — не из этого плана, не трогаются.

- [x] 1. Тест: не применим как «падающий» — случаи В1 и В2 проверяют существующее поведение `BoardSetupFacts`: `getBoard()` не ловит ошибку `gh` (нет `try`) и собирает `owned` по `flatMap` всех страниц, `repositoryOwner?.boards?.nodes.orEmpty()` даёт пустой список. Случаи закрепляют его
  `BoardSetupFactsSpecData.kt` — константы, после `BOARD_FACTS_BROKEN_PAGES` (выше функций):
  ```kotlin
  const val BOARD_FACTS_GH_FAILURE = "gh: HTTP 502"

  // Доски владельца на двух страницах: свободная копия, затем доска с карточками, связанная с репозиторием.
  const val BOARD_FACTS_OWNER_TWO_PAGES = "[" +
      "{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
      "{\"id\":\"PVT_7\",\"title\":\"my-service\",\"url\":\"$BOARD_FACTS_URL\",\"items\":{\"totalCount\":0}," +
      "\"repositories\":{\"totalCount\":0}}]}}}}," +
      "{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
      "{\"id\":\"PVT_10\",\"title\":\"other-service\",\"url\":\"https://github.com/users/owner/projects/10\"," +
      "\"items\":{\"totalCount\":3},\"repositories\":{\"totalCount\":1}}]}}}}" +
      "]"
  const val BOARD_FACTS_NO_OWNER_PAGES = "[$BOARD_FACTS_MISSING_OWNER]"
  ```
  `BoardSetupFactsSpecData.kt` — функция `makeFreshCopyOwnerFacts` заменить тремя функциями и двумя помощниками (помощники — рядом с `makeFactsBoardTemplate`, в конце файла):
  ```kotlin
  fun makeFreshCopyOwnerFacts(): BoardFacts {
      return makeOwnerFacts(owned = listOf(makeFreshCopyBoard()))
  }

  fun makeTwoPagesOwnerFacts(): BoardFacts {
      return makeOwnerFacts(
          owned = listOf(
              makeFreshCopyBoard(),
              OwnerBoard(
                  id = "PVT_10",
                  title = "other-service",
                  url = "https://github.com/users/owner/projects/10",
                  itemCount = 3,
                  linkedCount = 1,
              ),
          ),
      )
  }

  fun makeNoOwnerBoardsFacts(): BoardFacts {
      return makeOwnerFacts(owned = emptyList())
  }

  private fun makeFreshCopyBoard(): OwnerBoard {
      return OwnerBoard(
          id = BOARD_FACTS_BOARD_ID,
          title = BOARD_FACTS_REPOSITORY_NAME,
          url = BOARD_FACTS_URL,
          itemCount = 0,
          linkedCount = 0,
      )
  }

  private fun makeOwnerFacts(owned: List<OwnerBoard>): BoardFacts {
      return BoardFacts(
          repositoryId = BOARD_FACTS_REPOSITORY_ID,
          ownerId = BOARD_FACTS_OWNER_ID,
          repositoryName = BOARD_FACTS_REPOSITORY_NAME,
          linked = emptyList(),
          owned = owned,
          template = makeFactsBoardTemplate(),
      )
  }
  ```
  `BoardSetupFactsSpec.kt` — после `given(name = "связанных досок нет — доски владельца прочитаны") { … }` добавить:
  ```kotlin

      withGivens(
          nameFn = { case -> "связанных досок нет, доски владельца: ${case.arg1}" },
          case(
              arg1 = "две страницы — кандидаты со всех",
              arg2 = BOARD_FACTS_OWNER_TWO_PAGES,
              arg3 = makeTwoPagesOwnerFacts(),
          ),
          case(
              arg1 = "владельца нет — кандидатов нет",
              arg2 = BOARD_FACTS_NO_OWNER_PAGES,
              arg3 = makeNoOwnerBoardsFacts(),
          ),
      ) { name, response, expected ->
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_NO_LINKED_PAGES
          every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
          every { gitHub.read(makeOwnerBoardsArgs()) } returns response
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.getBoard()
          }
      }
  ```
  и после `given(name = "ответ досок не по DTO") { … }`:
  ```kotlin

      given(name = "gh не отвечает — ошибка проходит без обёртки") {
          makeFactsFile(
              fileSystem,
              path = BOARD_FACTS_TEMPLATE_PATH,
              text = BOARD_FACTS_TEMPLATE_TEXT,
          )
          every { gitHub.read(makeRepositoryBoardsArgs()) } throws TaskError.Failure(message = BOARD_FACTS_GH_FAILURE)
          shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_GH_FAILURE) {
              facts.getBoard()
          }
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*BoardSetupFactsSpec*'` — `BUILD SUCCESSFUL`, три новых случая зелёные (тест проверяет существующее поведение — до изменений кода он не падает)
- [x] 3. `@SerialName` на каждое поле конструктора (СВ1): в каждом из 15 файлов добавить `import kotlinx.serialization.SerialName` перед `import kotlinx.serialization.Serializable`, `@SerialName` — над каждым полем; уже стоящий `@SerialName` не трогать. KDoc всех файлов остаётся как есть
  `GraphqlResponse.kt`:
  ```kotlin
  @Serializable
  data class GraphqlResponse<T>(
      @SerialName("data")
      val data: T,
  )
  ```
  `NodesDto.kt`:
  ```kotlin
  @Serializable
  data class NodesDto<T>(
      @SerialName("nodes")
      val nodes: List<T>,
  )
  ```
  `NodeIdDto.kt`:
  ```kotlin
  @Serializable
  data class NodeIdDto(
      @SerialName("id")
      val id: String,
  )
  ```
  `TotalCountDto.kt`:
  ```kotlin
  @Serializable
  data class TotalCountDto(
      @SerialName("totalCount")
      val totalCount: Int,
  )
  ```
  `OwnerDataDto.kt`:
  ```kotlin
  @Serializable
  data class OwnerDataDto<T>(
      @SerialName("repositoryOwner")
      val repositoryOwner: T? = null,
  )
  ```
  `OwnerBoardDto.kt`:
  ```kotlin
  @Serializable
  data class OwnerBoardDto(
      @SerialName("id")
      val id: String,
      @SerialName("title")
      val title: String,
      @SerialName("url")
      val url: String,
      @SerialName("items")
      val items: TotalCountDto,
      @SerialName("repositories")
      val repositories: TotalCountDto,
  )
  ```
  `LinkedBoardDto.kt`:
  ```kotlin
  @Serializable
  data class LinkedBoardDto(
      @SerialName("id")
      val id: String,
      @SerialName("url")
      val url: String,
      @SerialName("workflows")
      val workflows: NodesDto<WorkflowDto>,
      @SerialName("field")
      val field: StatusFieldDto? = null,
  )
  ```
  `TemplateBoardDto.kt`:
  ```kotlin
  @Serializable
  data class TemplateBoardDto(
      @SerialName("id")
      val id: String,
      @SerialName("workflows")
      val workflows: NodesDto<WorkflowDto>,
  )
  ```
  `StatusFieldDto.kt`:
  ```kotlin
  @Serializable
  data class StatusFieldDto(
      @SerialName("options")
      val options: List<StatusOptionDto> = emptyList(),
      @SerialName("id")
      val id: String? = null,
  )
  ```
  `StatusOptionDto.kt`:
  ```kotlin
  @Serializable
  data class StatusOptionDto(
      @SerialName("name")
      val name: String,
      @SerialName("color")
      val color: String,
      @SerialName("description")
      val description: String,
      @SerialName("id")
      val id: String? = null,
  )
  ```
  `StatusOptionsRequest.kt`:
  ```kotlin
  @Serializable
  data class StatusOptionsRequest(
      @SerialName("query")
      val query: String,
      @SerialName("variables")
      val variables: StatusOptionsVariablesDto,
  )
  ```
  `StatusOptionsVariablesDto.kt`:
  ```kotlin
  @Serializable
  data class StatusOptionsVariablesDto(
      @SerialName("field")
      val field: String,
      @SerialName("options")
      val options: List<StatusOptionDto>,
  )
  ```
  `BoardRepositoryDto.kt`:
  ```kotlin
  @Serializable
  data class BoardRepositoryDto(
      @SerialName("id")
      val id: String,
      @SerialName("name")
      val name: String,
      @SerialName("owner")
      val owner: NodeIdDto,
      @SerialName("projectsV2")
      val boards: NodesDto<LinkedBoardDto>,
  )
  ```
  `RepositoryBoardsDto.kt`:
  ```kotlin
  @Serializable
  data class RepositoryBoardsDto(
      @SerialName("repository")
      val repository: BoardRepositoryDto,
  )
  ```
  `WorkflowDto.kt`:
  ```kotlin
  @Serializable
  data class WorkflowDto(
      @SerialName("name")
      val name: String,
      @SerialName("enabled")
      val isEnabled: Boolean,
  )
  ```
- [x] 4. Константа `"-f"` (СВ2): в `BoardSetupFacts.kt` после `private const val GRAPHQL = "graphql"` добавить `private const val FIELD = "-f"` (имя — как в `BoardActionHandler.kt:14`), в `readTemplate` заменить оба литерала `"-f"` на `FIELD`:
  ```kotlin
          val args = listOf(
              API,
              GRAPHQL,
              FIELD,
              "query=$TEMPLATE_QUERY",
              FIELD,
              "$OWNER=${address.owner}",
              "-F",
              "number=${address.number}",
          )
  ```
- [x] 5. Запустить `./gradlew :adapters:test --tests '*BoardSetupFactsSpec*' --tests '*GraphqlResponseSpec*' --tests '*StatusOptionsRequestSpec*' --tests '*BoardActionHandlerSpec*'` — `BUILD SUCCESSFUL`: разбор ответов и тело мутации с явными `@SerialName` не изменились
- [x] 6. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (ktlint, detekt)
- [x] 7. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 8. Коммит — тесты и изменения кода вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `task setup --check` из сборки ветки в настроенном репозитории — строка `[ok] доска`
- [x] Крайние случаи обработаны: связанные доски — доски владельца не читаются; шаблон недоступен, нет `board.yml`, ответ не по DTO — код 2
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам
- [x] Документация: нечего обновлять — `scripts/ARCHITECTURE.md` без новых модулей и зависимостей

## Открыто
- нет
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка 1 (из тела #226): тестовый репозиторий без доски → `task setup` → `[исправлено] доска: создана доска «<имя>» — копия шаблона`, `[исправлено] доска: доска <url> связана с репозиторием`; повторный `task setup` → `[ok] доска`.
- Ручная проверка 2 (прерванный запуск): вручную скопировать шаблон с названием репозитория без связи → `task setup` → `[исправлено] доска: доска <url> связана с репозиторием`, новой копии нет.
- Ручная проверка 3 (поиск без индекса — предположение груминга): проверка 1 проходит за один запуск без второй копии — свежая копия видна проходу 2 в списке досок владельца.

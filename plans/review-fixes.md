# Правки по ревью и стандарт в каждом блоке

**Цель:** правки по ревью PR блока идут через `/execute <N> <slug> --fixes` и агента `review-fixer`, а стандарт проверяется в каждом блоке до PR.
**Архитектура:** `task start` пускает задачу в In review на уже существующую ветку — на ней правки. Режим `--fixes` скилла `execute`: шаги 0–1 находят ветку PR, затем `fixes.md` — список правок из PR и журнала → выбор пользователя → `review-fixer` → повтор `task pr` / `task final`. Шаг 5 `execute` — в каждом блоке: промежуточный — только `standards-reviewer` с базой long-ветки, последний — три агента, как сейчас.
**Стек:** Kotlin (ядро `task`, `:core`), Kotest + KotestKit; тексты скиллов и агентов (Markdown); `gh`.

---

## Ограничения
- Не трогать: `agents/plan-executor.md` — правки по ревью не его вход (решение груминга); `agents/implementation-reviewer.md`, `agents/test-reviewer.md` — сверяют цель всего плана, запускаются только в последнем блоке.
- Команды `task` меняются только в `task start` (статус In review) — остальные (`pr`, `final`, `commit`) не трогаем: повтор `task pr` уже обновляет PR и не меняет черновик (`scripts/core/src/main/kotlin/io/github/nakulov/standards/task/pr/PullRequestPublication.kt:60–73`).
- В текстах скиллов и агентов — без номеров задач «(#N)».
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `task start` на ветке с PR в ревью; режим `/execute <N> <slug> --fixes` с агентом `review-fixer`; `standards-reviewer` в каждом блоке.
- Какую проблему решает, что даёт: правки по ревью PR перестают быть импровизацией основной сессии — у них есть шаг, вход агента и правила (банк целиком, только выбранные пункты); нарушения стандарта ловятся до PR каждого блока, а не только последнего.
- Как встраивается: новый режим того же скилла — шаги 0–1 общие; `review-fixer` — рядом с `plan-executor`, с теми же маркерными блоками правил; шаг 5 скилла получает два режима.
- Критерии цели:
  - `task start <N> <slug>` для задачи в In review с веткой в `origin` переключается на ветку, статус остаётся: «#<N> уже In review»; без ветки — отказ «сначала груминг», как раньше;
  - `/execute <N> <slug> --fixes` собирает правки из PR (общие и к строкам) и из журнала (`### Ревью`, `### Стандарты`), даёт выбрать, правит через `review-fixer`, обновляет PR (`task pr` или `task final` для `task/<N>-final`);
  - промежуточный блок запускает только `standards-reviewer` с базой `merge-base origin/long/<N>-<slug> HEAD`; последний — три агента с базой `origin/dev`;
  - `./gradlew :core:check` и `./gradlew :repo-checks:check` зелёные (маркеры `review-fixer` — копии 1 в 1).

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:25–29,72–79` — таблица переходов `start`: In review — отказ;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:28–51` — решение `task start`, вызывает `decideOnStart`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartBranchDecision.kt:23–43` — ветка есть → `SwitchBranch` (+ перемотка, если отстала);
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BranchFacts.kt:8–15` — `hasRemote`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/github/PrBody.kt:22–38,91–95` — сборка тела PR: ссылка `Closes`/`Part of` заменяется, строки проверок вставляются после «**Автоматически:**», старые остаются;
  - `skills/execute/SKILL.md` — шаги 0–1 (`:24–50`), шаг 4.7 (`:68`), шаги 5–6 (`:88–111`);
  - `skills/execute/review.md` — запуск ревьюеров и сведение находок;
  - `agents/standards-reviewer.md:3,30` — «один раз на план», «весь план целиком»;
  - `agents/plan-executor.md` — образец агента: вход, журнал, коммит (не меняется);
  - `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindRepoMarkerCopies.kt:5–19,44–55` — пары копий маркеров;
  - `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/MarkersSpec.kt:7–13` — комментарий о парах;
  - `docs/commands/start.md`, `pr.md`, `final.md`, `commit.md` — поведение команд.
- Паттерны: таблица переходов `TransitionRow` в `TaskLifecycle` — правила статуса только там; агент — по образцу `plan-executor.md` (принципы, маркеры, вход, журнал, коммит через `task commit`); шаг скилла в отдельном файле — по образцу `review.md`.
- Зависимости: `task commit` требует строку «Задача плана: …», если в ветке есть план (`docs/commands/commit.md:27`) — у веток блоков long-плана он есть; `task pr` без `--part` сам ставит `Part of` для ветки от long-ветки (`docs/commands/pr.md:13`); `gh api` подставляет `{owner}/{repo}` из репозитория папки.

## Структура файлов
PR 1 — `task start` на ветке с PR в ревью:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:5–7,25–29,72–79` — строки `start` для ветки в `origin`; вход: `decideOnStart(issue: Int, status: Status, hasBranch: Boolean): Decision`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpec.kt:22–34` — случаи `start` с веткой и без
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:28–34` — передаёт `branch.hasRemote`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt:52–56`, `StartFactsSpecData.kt` — случаи In review
- Изменить: `docs/commands/start.md:14,16,24,37` — In review с веткой

PR 2 — правки по ревью PR через `/execute --fixes`:
- Создать: `agents/review-fixer.md` — исполнитель правок по ревью: вход — рабочая папка, корень плагина, журнал, правки, проверки, попытка
- Изменить: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindRepoMarkerCopies.kt:5–19,44–55` — `review-fixer` в парах `rules:bash-commands`, `rules:bank`, `agents:*`
- Изменить: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/MarkersSpec.kt:12` — комментарий о парах `agents:*`
- Создать: `skills/execute/fixes.md` — шаги режима `--fixes`: PR → список → выбор → агент → повтор `task pr`/`task final` → итог
- Изменить: `skills/execute/SKILL.md:2–4,16–20,24–50` — флаг `--fixes`: вход, шаг 0 (ветка PR), развилка после шага 1
- Изменить: `docs/workflow.md:9` — строка про `--fixes`

PR 3 — проверка стандарта в каждом блоке:
- Изменить: `skills/execute/SKILL.md:68,88–100` — шаг 5 в каждом блоке, журнал и резюме
- Изменить: `skills/execute/review.md` — два режима: промежуточный блок — только стандарты с базой long
- Изменить: `agents/standards-reviewer.md:3,30` — в каждом блоке, база — блок или план

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — отдельный агент `review-fixer` в режиме `execute --fixes`; `standards-reviewer` в каждом блоке, реализация и тесты — только в последнем. При плане добавлено: `task start` пускает In review на существующую ветку (вариант А).
- Решения:
  - `task start` в In review — только если ветка уже в `origin` (`branch.hasRemote`): правки по ревью идут на ветке с PR; новую ветку для задачи на ревью не начать. Условие — в таблице `TaskLifecycle` (свой набор строк), а не в `StartFacts`: правила статуса остаются в одном месте — изменено при плане (груминг: «шаги 0–1 без изменений», но `task start` отказывал в In review, `docs/commands/start.md:24,37`);
  - режим `--fixes` ищет ветку PR сам: `task/<N>-final` → `task/<N>-<slug>-pr<k>` с наибольшим k → `task/<N>-<slug>` — уточнено при плане: груминг называл только `task/<N>-final`, ветки блоков long-плана — `-pr<k>`;
  - копия уже есть → `task -C <копия> start <N> <slug ветки>` без скилла `worktree`: ветка блока живёт в той же копии `.worktrees/<slug>` (SKILL.md шаг 3), скилл создал бы вторую копию и упёрся в «ветка открыта в <папка>»;
  - тело PR при повторе — из `gh pr view`, раздел «**Автоматически:**» сводится к одной строке: `PrBody.compose` вставляет результаты проверок после неё, старые строки иначе задвоятся (`PrBody.kt:34–36`); проверки (`--check`) — команды из этих строк;
  - коммит `review-fixer` — со строкой «Задача плана: правки по ревью PR #<P>»: `task commit` требует её, если в ветке план (`docs/commands/commit.md:27`), а проверяет только наличие;
  - промежуточный блок — только `standards-reviewer`, база `merge-base origin/long/<N>-<slug> HEAD`: `implementation-reviewer` сверяет цель всего плана (`review.md:8`) — в промежуточном блоке дал бы ложное «цель не достигнута».
- Как вписывается в систему: `fixes.md` — второй файл шага рядом с `review.md`; `review-fixer` получает те же маркерные блоки, что `plan-executor`, их копии сверяет `MarkersSpec`.
- Обратная совместимость: нужна — `/execute <N> <slug>` без флага работает как раньше; `task start` для Groomed, In progress, Backlog, Done — как раньше.
- Запасной: вариант Б — In review в `task start` как In progress, без условия ветки — переходим, если условие ветки не укладывается в таблицу `TaskLifecycle` без нарушения KT-FUN-7 / KT-FUN-8.
- Отклонено:
  - правки как задача плана — в плане из одного блока плана на ветке нет (`task pr` его убирает), шаги без кода спорят с «код бери из плана»;
  - режим `plan-executor` — половина правил агента в режиме не работает, ветвления путают исполнителя;
  - отдельный скилл `/fix` — повторил бы шаги 0–1 `execute`;
  - всё ревью в каждом блоке — ложные «цель не достигнута» в промежуточном блоке, ×3 стоимость;
  - автоисправление находок до PR — ломает «решает пользователь»: ложная находка уходит в код без человека;
  - `task start` без условия ветки (вариант Б) — пускает новую ветку задачи на ревью;
  - сессия переключает ветку `git switch` сама — ветки только командами `task` (SKILL.md:14).

## Технические детали
- Структуры данных и изменения: `TaskLifecycle.decideOnStart` получает `hasBranch: Boolean`; набор строк `reviewFixRows` = `Stay(In review)` + `startRows`. Константа `ALREADY_IN_PROGRESS` → `ALREADY_STARTED` (`"#<N> уже <статус>"`): теперь и для In review.
- Параметры и форматы:
  - строка пункта правки: `П<k>. `файл:строка` — <цитата> — <автор | журнал: К1>`; место не указано — «весь PR»;
  - ответ `review-fixer` — строка на пункт: `П<k> — исправлено | не исправлено — <причина> | ⚠️ спор — <с чем>`;
  - раздел журнала: `## Правки <ГГГГ-ММ-ДД ЧЧ:ММ> — PR #<P>`, в нём выбранные пункты, записи агента `### Правки — попытка <N>: …`, `### Итог правок`;
  - файл тела PR — `<рабочая папка>/plans/journal/<slug>-pr-body.md` (`plans/journal/` в `.gitignore`: рабочая папка остаётся чистой для `task pr`).
- Поток обработки:
  - `--fixes`: шаг 0 (ветка PR, `task start` на неё) → шаг 1 («Где») → `fixes.md`: `gh pr view` → пункты из PR и журнала, минус исправленные → выбор → `review-fixer` (до 3 попыток) → тело + `--check` → `task pr` / `task final` → итог;
  - шаг 5: блок закрыт → промежуточный: `merge-base` с long → `standards-reviewer` → `### Стандарты` → резюме с «Правки: `/execute <N> <slug> --fixes`» → черновик PR; последний: как сейчас.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: `task start` берёт ветку задачи с PR в ревью
  - [x] Задача 1: `task start` в In review — на ветку из `origin`
  - [x] Задача 2: документ `task start` — In review с веткой
  - [x] Приёмка
- PR 2: правки по ревью PR через `/execute --fixes`
  - [ ] Задача 3: агент `review-fixer` и копии маркеров
  - [ ] Задача 4: шаги режима `--fixes` — `fixes.md`
  - [ ] Задача 5: флаг `--fixes` в `execute` и памятке
  - [ ] Приёмка
- PR 3: проверка стандарта в каждом блоке
  - [ ] Задача 6: стандарты в каждом блоке
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручные сценарии ✋ из «После завершения» — на плане из ≥ 2 блоков в проекте с подключённым плагином;
- задача #125: «Решено в работе» — изменение шага 0 через `task start` (вариант А).

## PR 1: `task start` берёт ветку задачи с PR в ревью
**Объём:** `TaskLifecycle.kt`, `TaskLifecycleSpec.kt`, `StartFacts.kt`, `StartFactsSpec.kt`, `StartFactsSpecData.kt` — In review с веткой в `origin`; `docs/commands/start.md` — документ команды; ≈ 6 файлов

### Задача 1: `task start` в In review — на ветку из `origin`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt:5–7,25–29,72–79` — строки `start` для ветки в `origin`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/start/StartFacts.kt:28–34` — передаёт `branch.hasRemote`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpec.kt:22–34` — случаи с веткой и без
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/start/StartFactsSpec.kt:52–56`, `StartFactsSpecData.kt` — случаи In review

- [x] 1. Падающий тест: `start` с веткой и без; In review с веткой — заметка, без ветки — отказ.
  В `TaskLifecycleSpec.kt` вызов в блоке `start из …` (`:30–32`) — с `hasBranch = false`:
  ```kotlin
          shouldReturnTest(expected) {
              TaskLifecycle.decideOnStart(
                  TASK_NUMBER,
                  status,
                  hasBranch = false,
              )
          }
  ```
  Сразу после блока `start из …` — новый блок:
  ```kotlin
      withGivens(
          nameFn = { case -> "start с веткой из ${case.arg2.title}" },
          case(arg1 = makeMove(status = Status.IN_PROGRESS), arg2 = Status.GROOMED),
          case(arg1 = makeNote(text = "#163 уже In progress"), arg2 = Status.IN_PROGRESS),
          case(arg1 = makeNote(text = "#163 уже In review"), arg2 = Status.IN_REVIEW),
          case(arg1 = makeRefusal(text = "#163 в статусе «Backlog» — сначала груминг"), arg2 = Status.BACKLOG),
          case(arg1 = makeRefusal(text = "#163 в статусе «Done» — сначала груминг"), arg2 = Status.DONE),
      ) { expected, status ->
          shouldReturnTest(expected) {
              TaskLifecycle.decideOnStart(
                  TASK_NUMBER,
                  status,
                  hasBranch = true,
              )
          }
      }
  ```
  В `StartFactsSpec.kt` — в первый `withGivens`, после случая «ветки нет, задача уже In progress» (`:52–56`):
  ```kotlin
          case(
              arg1 = "ветки нет, задача In review",
              arg2 = makeReviewStartFacts(),
              arg3 = makeStartRefusal(START_REVIEW_TEXT),
          ),
          case(
              arg1 = "ветка в origin, задача In review",
              arg2 = makeReviewFixStartFacts(),
              arg3 = makeReviewFixStartDecision(),
          ),
  ```
  В `StartFactsSpecData.kt` — константы после `START_ALREADY_NOTE` (`:29`):
  ```kotlin
  const val START_REVIEW_TEXT = "#13 в статусе «In review» — сначала груминг"
  const val START_REVIEW_NOTE = "#13 уже In review"
  ```
  публичные `make…` — после `makeInProgressStartFacts` (`:162–173`):
  ```kotlin
  fun makeReviewStartFacts(): StartFacts {
      return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeReviewStartTask())
  }

  // Ветка задачи уже в origin: на ней правки по ревью PR.
  fun makeReviewFixStartFacts(): StartFacts {
      return StartFacts(
          workspace = makeCleanStartWorkspace(),
          task = makeReviewStartTask(),
          branch = BranchFacts(
              name = START_BRANCH,
              hasLocal = true,
              hasRemote = true,
          ),
      )
  }
  ```
  после `makeInProgressStartDecision` (`:188–190`):
  ```kotlin
  fun makeReviewFixStartDecision(): Decision.Proceed {
      return Decision.Proceed(
          actions = listOf(BranchAction.SwitchBranch(branch = START_BRANCH)),
          notes = listOf(START_REVIEW_NOTE),
      )
  }
  ```
  приватная — после `makeResearchStartTask` (`:233–241`):
  ```kotlin
  private fun makeReviewStartTask(): TaskFacts {
      return makeStartTask(
          isOpen = true,
          isEpic = false,
          isResearch = false,
          openBlockers = emptyList(),
          status = Status.IN_REVIEW,
      )
  }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*TaskLifecycleSpec*'` — падает: компиляция тестов `:core`, `No parameter with name 'hasBranch' found.` (`NAMED_PARAMETER_NOT_FOUND`, `TaskLifecycleSpec.kt`).
- [x] 3. Минимальный код.
  `TaskLifecycle.kt:6` — константа:
  ```kotlin
  private const val ALREADY_STARTED = "#<N> уже <статус>"
  ```
  `TaskLifecycle.kt:25–29` — строки `start` и набор для ветки в `origin`:
  ```kotlin
      private val startRows = listOf(
          TransitionRow.Move(from = setOf(Status.GROOMED), to = Status.IN_PROGRESS),
          TransitionRow.Stay(from = setOf(Status.IN_PROGRESS), note = ALREADY_STARTED),
          TransitionRow.Refuse(from = setOf(Status.BACKLOG, Status.IN_REVIEW, Status.DONE), text = NOT_GROOMED),
      )

      // Ветка задачи уже в origin — правки по ревью её PR: ветка берётся, In review остаётся.
      private val reviewFixRows = listOf(
          TransitionRow.Stay(from = setOf(Status.IN_REVIEW), note = ALREADY_STARTED),
      ) + startRows
  ```
  `TaskLifecycle.kt:72–79` — `decideOnStart`:
  ```kotlin
      /** [hasBranch] — ветка задачи уже есть в `origin`: In review пускает на неё правки по ревью PR. */
      fun decideOnStart(
          issue: Int,
          status: Status,
          hasBranch: Boolean,
      ): Decision {
          val rows = if (hasBranch) reviewFixRows else startRows
          return decide(
              rows = rows,
              issue = issue,
              status = status,
              isLastPart = null,
          )
      }
  ```
  `StartFacts.kt:30–31` — KDoc:
  ```kotlin
   * Отказ: правки в рабочей папке без `--worktree`; задача закрыта, эпик, не в Groomed или In progress (In review — без
   * ветки в `origin`), заблокирована; исследование с `--worktree`; отказы ветки и копии — [StartBranchDecision].
  ```
  `StartFacts.kt:34`:
  ```kotlin
      val status = TaskLifecycle.decideOnStart(
          task.number,
          task.status,
          hasBranch = branch.hasRemote,
      )
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*TaskLifecycleSpec*'` и `./gradlew :core:test --tests '*StartFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (detekt, порог покрытия 100)
- [x] 6. Коммит — тест и код вместе

### Задача 2: документ `task start` — In review с веткой
- Изменить: `docs/commands/start.md:14,16,24,37` — In review с веткой в `origin`

Тест: не применим — текст документа команды, проверки формата нет; проверки языка не применимы.
- [x] 1. `start.md:14` — в конец абзаца «Ветка уже есть — …» дописать:
  ```
   Задача в In review — только на ветку, которая уже есть в `origin`: правки по ревью её PR; статус остаётся, заметка «#<N> уже In review».
  ```
- [x] 2. `start.md:16` — `«#<N> уже In progress»,` заменить на `«#<N> уже In progress», «#<N> уже In review»,`
- [x] 3. `start.md:24` — `6. Статус Groomed или In progress.` заменить на:
  ```
  6. Статус Groomed или In progress; In review — только если ветка уже есть в `origin`.
  ```
- [x] 4. `start.md:37` — в строке отказа «сначала груминг» причину `статус не Groomed и не In progress` заменить на `статус не Groomed и не In progress; In review — без ветки в `origin``
- [x] 5. Коммит

### Приёмка
- [x] `task start` в In review с веткой в `origin` — заметка «#<N> уже In review», ветка берётся (случай `StartFactsSpec`)
- [x] Крайние случаи: In review без ветки, Done с веткой — отказ «сначала груминг» (случаи спек)
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: правки по ревью PR через `/execute --fixes`
**Объём:** `agents/review-fixer.md`, `FindRepoMarkerCopies.kt`, `MarkersSpec.kt` — агент правок и его маркеры; `skills/execute/fixes.md`, `skills/execute/SKILL.md`, `docs/workflow.md` — режим `--fixes`; ≈ 6 файлов

### Задача 3: агент `review-fixer` и копии маркеров
- Создать: `agents/review-fixer.md` — исполнитель правок по ревью
- Изменить: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindRepoMarkerCopies.kt:5–19,44–55` — `review-fixer` в парах
- Изменить: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/MarkersSpec.kt:12` — комментарий

- [ ] 1. Падающий тест: копии маркеров в `agents/review-fixer.md`.
  `FindRepoMarkerCopies.kt:5–19` — `findRuleAgents`:
  ```kotlin
  private fun findRuleAgents(): Map<String, List<String>> {
      return mapOf(
          "bash-commands" to listOf(
              "plan-executor",
              "implementation-reviewer",
              "test-reviewer",
              "standards-reviewer",
              "review-fixer",
          ),
          "bank" to listOf(
              "plan-executor",
              "plan-reviewer",
              "standards-reviewer",
              "review-fixer",
          ),
      )
  }
  ```
  `FindRepoMarkerCopies.kt:44–55` — список уже не только ревьюеры (KT-NAME-5):
  ```kotlin
      val workingFolderAgents = listOf(
          "implementation-reviewer",
          "test-reviewer",
          "standards-reviewer",
          "review-fixer",
      )
      val agentCopies = workingFolderAgents.map { agent ->
          MarkerCopies(
              source = "agents/plan-executor.md",
              copy = "agents/$agent.md",
              prefix = "agents",
          )
      }
  ```
  `MarkersSpec.kt:12`:
  ```kotlin
  // `agents:*` — `agents/plan-executor.md`, 3 ревьюера и `agents/review-fixer.md`.
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — падает: `NoSuchFileException` — `agents/review-fixer.md`
- [ ] 3. Минимальный код: `agents/review-fixer.md`. Три маркерных блока — копии 1 в 1, от строки `<!-- >>> …` до `<!-- <<< … -->` включительно: `rules:bash-commands` и `rules:bank` — из `rules/bash-commands.md`, `rules/bank.md`; `agents:working-folder` — из `agents/plan-executor.md:34–37`. Файл:
  ````markdown
  ---
  name: review-fixer
  description: Исполнитель правок по ревью PR — исправляет выбранные пользователем пункты: комментарии к PR и находки ревью и стандартов. Запускается скиллом execute в режиме `--fixes`, без истории сессии.
  tools: Read, Edit, Write, Bash, Grep, Glob
  model: sonnet
  ---

  # Исполнитель правок по ревью

  ## Ключевые принципы

  1. **Только пункты списка** — исправляешь выбранные пункты и ничего сверх: ни соседних улучшений, ни «заодно».
  2. **Банк целиком** — стандарт читаешь по строке своей работы целиком, а не одно правило из пункта: правка по одному правилу не ломает другое.
  3. **Спорное не исправляешь** — пункт требует нарушить правило банка или отменить решение плана — «⚠️ спор», без правки.
  4. **Чинишь только своё** — чужое и упавшее до тебя сообщаешь, не трогаешь.
  5. **Журнал — всегда** — и при успехе, и при провале.

  ## Файлы и команды

  <блок rules:bash-commands — копия 1 в 1>

  <блок rules:bank — копия 1 в 1>

  <блок agents:working-folder — копия 1 в 1>

  Путь из пункта правки (`файл:строка`) — то же, что путь из плана в правиле выше: от корня рабочей папки.

  ## Вход

  - **Рабочая папка** — абсолютный путь к корню рабочей копии. Все команды — в ней, без `cd`: `git -C <рабочая папка> …`, `task -C <рабочая папка> …`, `<рабочая папка>/gradlew -p <рабочая папка> …`.
  - **Корень плагина** — абсолютный путь к корню плагина: оглавление банка знаний — `<корень плагина>/docs/README.md` (правило «Банк знаний» выше).
  - **Журнал** — путь к `plans/journal/<slug>.md` в основной папке. План — `<рабочая папка>/plans/<slug>.md`; на ветке его нет — `plans/done/<slug>.md` в основной папке (рядом с папкой журнала); нет ни там, ни там — спора по решению плана не бывает.
  - **Правки** — выбранные пункты как есть: `П<k>. `файл:строка` — <цитата> — <автор | журнал: К1>`; «весь PR» — место не указано.
  - **Проверки** — команды «Валидации» из журнала блока.
  - **Попытка** — номер: 1, 2 или 3.
  - **Итог прошлой попытки** — только при повторе: запись журнала прошлой попытки.

  ## Правка

  1. Банк — до первой правки: строка работы — по видам файлов из пунктов, её файлы целиком (правило «Банк знаний» выше).
  2. Каждый пункт по порядку: прочитай место — диапазоном строк вокруг `файл:строка`; «весь PR» — найди место по цитате, не нашёл — «не исправлено — место не найдено».
  3. Пункт требует нарушить правило банка или отменить решение плана (раздел «Обзор решения», «Ограничения») — не правь: «⚠️ спор — <ID правила | раздел плана>: <в чём расходится>».
  4. Исправление — самое узкое, что закрывает пункт, по банку. Пункт меняет поведение — сначала падающий тест, потом код.
  5. Не получилось — правку пункта верни как было (Edit), пункт — «не исправлено — <причина>».

  ## Валидация

  1. После всех правок — каждая команда «Проверок» входа, по порядку.
  2. Упало от твоей правки — исправь, пока не станет зелёным. Упало то, чего ты не трогал, — «Вне задачи», не трогай.
  3. Проверки не ослабляешь: не подавляешь анализатор (`@Suppress`, baseline, настройки), не отключаешь, не удаляешь и не ослабляешь тесты.

  ## Завершение

  Коммит — один на запуск, если есть исправленное: `task -C <рабочая папка> commit --message-file <рабочая папка>/plans/journal/<slug>-commit.txt`; сообщение пишешь в этот файл через Write, `<slug>` — из имени журнала, `<P>` — номер PR из заголовка раздела `## Правки` журнала. Строка «Задача плана» нужна команде, если на ветке есть план. Только файлы исправленных пунктов; незакоммиченного не оставляй.
  ```
  Исправить по ревью PR: <что — кратко>

  Задача плана: правки по ревью PR #<P>
  Правки: П<k>, П<k>
  Файлы:
  - `путь` — что изменено
  ```

  ## Журнал

  После завершения — запись в журнал, всегда: дописывай в конец файла — в последний раздел `## Правки`; чужие записи не трогай. Ответ агента — эта запись. Остановись после неё.
  ```
  ### Правки — попытка <N>: <выполнена | выполнена частично | не выполнена>
  П<k> — исправлено: <что>
  П<k> — не исправлено — <причина>
  П<k> — ⚠️ спор — <ID правила | раздел плана>: <в чём расходится>
  Валидация:
  - `<команда>` — <прошла | упала: причина>
  Коммит: <хеш> <заголовок | нет — нечего коммитить>
  Вне задачи: <нет | что упало — где>
  ```
  ````
- [ ] 4. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и агент вместе

### Задача 4: шаги режима `--fixes` — `fixes.md`
- Создать: `skills/execute/fixes.md` — шаги режима правок по ревью

Тест: не применим — текст скилла без маркеров; проверки языка не применимы.
- [ ] 1. Создать `skills/execute/fixes.md`:
  ````markdown
  # Правки по ревью PR

  Читает скилл `execute` в режиме `--fixes` — после шага 1: рабочая папка, основная папка, ветка и журнал — из строки «Где». Источники правок — комментарии к PR на GitHub и находки ревью и стандартов из журнала; процесс один. Правки не оцениваешь и не отбрасываешь, кода не читаешь: что исправить, решает пользователь, правит агент `review-fixer`.

  ## 1. PR ветки

  `gh pr view <ветка> --json number,url,title,body` — только чтение. PR нет — «у ветки <ветка> нет PR — сначала `/execute <N> <slug>`» и остановись.
  Открой раздел в журнале (нет файла — создай с заголовком `# Журнал: <slug>`): `## Правки <ГГГГ-ММ-ДД ЧЧ:ММ> — PR #<P>`.

  ## 2. Список правок

  Пункты — из двух источников, команды — только чтение:
  - PR, общие комментарии и ревью: `gh pr view <P> --json comments,reviews` — тело и автор; ревью с пустым телом — не пункт. Место — «весь PR».
  - PR, комментарии к строкам: `gh api --paginate repos/{owner}/{repo}/pulls/<P>/comments` — `path`, `line`, `body`, `user.login`; без `--paginate` — только первые 30.
  - Журнал: последние разделы `### Ревью` и `### Стандарты` — первая строка каждой находки как есть (`К1. …`, `СВ2. …`). Разделы — `grep -n '^##' <журнал>`, затем диапазоном строк.

  Строка пункта, номера — подряд по всем источникам:
  ```
  П<k>. `файл:строка` — <цитата: первая строка комментария или находки> — <автор | журнал: К1>
  ```
  Пункт с теми же `файл:строка` и сутью, что «исправлено» в прошлом разделе `## Правки` журнала, — в списке с пометкой «исправлено <дата раздела>», в выбор не идёт.
  Пунктов для выбора нет — «Правок нет» и остановись.

  ## 3. Выбор

  Выведи список и спроси текстом: «Какие исправляем — номера через запятую или „все“?». Не оценивай, не отбрасывай, не советуй. Ничего не выбрано — «Правок нет» и остановись. Выбранные пункты — в раздел журнала как есть.

  ## 4. Агент правок

  Запусти нового агента `review-fixer` по имени, без истории сессии. Аргументы: рабочая папка; корень плагина — `${CLAUDE_PLUGIN_ROOT}`; журнал; правки — выбранные пункты как есть; проверки — команды «Валидации» из записей журнала (как `--check` шага 6 скилла); номер попытки; при повторе — итог прошлой попытки (его запись из журнала).

  Ответ агента — строка на пункт: «исправлено», «не исправлено — <причина>» или «⚠️ спор — <с чем>».
  - «не исправлено» — новый агент только с этими пунктами и итогом прошлой попытки. Попытка, после которой незакрытых пунктов не стало меньше, — проваленная; агент упал или ответил не по шаблону — тоже. 3 проваленные — остановись по шаблону провала скилла: вместо «Не закрыто» — пункты.
  - «⚠️ спор» — без повтора: пункт уходит пользователю в итог.
  - «Вне задачи» — в итог как есть.

  ## 5. Обновить PR

  После агента — и если исправлено не всё: исправленное должно попасть в PR.
  - Проверки — команды из строк `- `<команда>` — прошла` под «**Автоматически:**» в `body` шага 1, по порядку; каждая — `--check «команда»`.
  - Тело — `body` шага 1 в файл `<рабочая папка>/plans/journal/<slug>-pr-body.md` через Write. Под «**Автоматически:**» строки результатов убери, `**Автоматически:** нет` замени на `**Автоматически:**`: команда допишет результаты заново, старые иначе задвоятся. Остальное — как есть; ссылку `Closes` / `Part of` команда заменит сама.
  - Ветка `task/<N>-final` — `task -C <рабочая папка> final <N> --title «<title шага 1>» --body-file plans/journal/<slug>-pr-body.md --check «команда»…` (`${CLAUDE_PLUGIN_ROOT}/docs/commands/final.md`). Иначе — `task -C <рабочая папка> pr --title «<title шага 1>» --body-file plans/journal/<slug>-pr-body.md --check «команда»…`, без `--part`: для ветки от long-ветки команда ставит его сама (`${CLAUDE_PLUGIN_ROOT}/docs/commands/pr.md`).
  - Отказ команды (PR слит, проверка не прошла…) — покажи её ответ и остановись.

  Статус PR повтор не меняет: черновик остаётся черновиком, PR к ревью — к ревью.

  ## 6. Итог

  Допиши в раздел журнала `### Итог правок` — резюме ниже. Сообщи:
  ```
  Правки PR #<P>: выбрано <n> — исправлено <a>, не исправлено <b>, спор <c>.
  ⚠️ Спор:
  - П<k> — <с чем>
  Не исправлено:
  - П<k> — <причина>
  Вне задачи: <нет | что — где>
  Где: <ветка> (<здесь | ворктри <путь>>).
  Журнал: <путь>.
  PR: <ссылка> (статус не менялся).
  Дальше: на комментарии в PR отвечаешь ты; новые правки — `/execute <N> <slug> --fixes`.
  ```
  Группы «Спор» и «Не исправлено» без пунктов не выводи.
  ````
- [ ] 2. Коммит

### Задача 5: флаг `--fixes` в `execute` и памятке
- Изменить: `skills/execute/SKILL.md:2–4,16–20,24–50` — вход, шаг 0, развилка после шага 1
- Изменить: `docs/workflow.md:9` — строка про `--fixes`

Тест: не применим — текст скилла, маркер `execute:unit` не меняется; проверки языка не применимы.
Номера строк — по файлу до правок этой задачи: предыдущие шаги сдвигают строки, место ищи по цитате.
- [ ] 1. `SKILL.md:3` — в `description` `или следующий блок плана; вход — `<N> <slug>`.` заменить на `или следующий блок плана, или внести правки по ревью PR блока; вход — `<N> <slug>`, правки — `<N> <slug> --fixes`.`; `SKILL.md:4` — `argument-hint: "<N> <slug> [--fixes]"`.
- [ ] 2. `SKILL.md` — после строки `:20` («Готовность задачи проверяет `task start` …») добавить:
  ```
  - `--fixes` — режим правок по ревью PR блока или итогового PR: шаг 0 — с пометками «Режим `--fixes`», шаг 1 — как есть, затем шаги `fixes.md` рядом со скиллом; шаги 2–7 не выполняются.
  ```
- [ ] 3. `SKILL.md` — после строки `:25` («Сначала — сессия в основной папке …») добавить:
  ```
     Режим `--fixes` — план не нужен, нужна ветка PR: сначала п. 2, затем п. 1 и 3; п. 4–5 не выполняются.
  ```
- [ ] 4. `SKILL.md:34` — в конец строки «Копия `.worktrees/<slug>` … уже есть — не спрашивай …» дописать: ` Режим `--fixes` — та же копия `.worktrees/<slug>` (slug плана из входа): ветки блоков и итоговая ветка живут в ней; slug ветки (п. 2) — только для `task start`.`
- [ ] 5. `SKILL.md` — после строки `:35` (п. 2 «Какая ветка есть») добавить:
  ```
        Режим `--fixes` — `git ls-remote --heads origin task/<N>-<slug> 'task/<N>-<slug>-pr*' task/<N>-final`; ветка PR — первая из: `task/<N>-final`, `task/<N>-<slug>-pr<k>` с наибольшим k, `task/<N>-<slug>`. Slug ветки — имя после `task/<N>-`: `final`, `<slug>-pr<k>` или `<slug>`. Нет ни одной — «у задачи нет PR — сначала `/execute <N> <slug>`» и остановись.
  ```
- [ ] 6. `SKILL.md` — после строки `:36` (п. 3 «Здесь» / «Ворктри») добавить:
  ```
        Режим `--fixes` — вместо `<slug>` slug ветки, без `--long`; копия `.worktrees/<slug>` уже есть — `task -C <основная>/.worktrees/<slug> start <N> <slug ветки>` без скилла `worktree`: ветка блока живёт в той же копии (шаг 3). Задача в In review — не помеха: на ветку из `origin` `task start` пускает.
  ```
- [ ] 7. `SKILL.md` — после строки `:50` («Дальше „рабочая папка“ …») добавить:
  ```
     Режим `--fixes` — в строке «Где» вместо плана `PR: <ветка>`; дальше прочитай `fixes.md` рядом с этим скиллом и выполни его шаги. Шаги 2–7 не выполняются.
  ```
- [ ] 8. `docs/workflow.md:9` — в конец пункта 3 дописать: ` Комментарии к PR и находки ревью — `/execute <N> <slug> --fixes`: Claude соберёт их списком, ты выберешь, что исправить, PR обновится; на комментарии отвечаешь ты.`
- [ ] 9. Коммит

### Приёмка
- [ ] Что даёт этот PR — проверено: `/execute <N> <slug> --fixes` описан от шага 0 до итога — ветка PR, копия `.worktrees/<slug>`, список, выбор, агент, повтор `task pr` / `task final`
- [ ] Крайние случаи обработаны: нет PR, пустой список, ничего не выбрано, 3 провала, «⚠️ спор», отказ `task pr` / `task final` — каждый с исходом в `fixes.md`
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Документация: `docs/workflow.md` — строка про `--fixes` (задача 5)

## PR 3: проверка стандарта в каждом блоке
**Объём:** `skills/execute/SKILL.md`, `skills/execute/review.md`, `agents/standards-reviewer.md` — `standards-reviewer` в каждом блоке с базой блока; ≈ 3 файла

### Задача 6: стандарты в каждом блоке
- Изменить: `skills/execute/SKILL.md:68,88–100` — шаг 5 в каждом блоке
- Изменить: `skills/execute/review.md` — два режима
- Изменить: `agents/standards-reviewer.md:3,30` — в каждом блоке, база

Тест: не применим — тексты скилла и агента, маркеры не меняются; проверки языка не применимы.
Номера строк — по файлам до PR 2: задача 5 и предыдущие шаги сдвигают строки, место ищи по цитате.
- [ ] 1. `SKILL.md:68` — `   7. Задач в блоке не осталось — блок последний в плане: шаг 5; иначе — шаг 6.` заменить на `   7. Задач в блоке не осталось — шаг 5.`
- [ ] 2. `SKILL.md:88` — строку шага 5 `5. **Ревью и стандарты** — один раз на план: только в запуске последнего блока, после п. 4.7. …` (до `затем — шаг 6.`) заменить на:
  ```
  5. **Ревью и стандарты** — после п. 4.7, в каждом блоке: промежуточный блок — только стандарты, последний или единственный — ревью и стандарты. Цикл остановлен (3 провала, ошибка в плане) — не запускай. Прочитай `review.md` рядом с этим скиллом и выполни его шаги; затем — шаг 6.
  ```
- [ ] 3. `SKILL.md:89` — строку `6. **Итог блока.** Допиши в раздел запуска журнала: `### Ревью`, `### Стандарты` — находки полностью (только последний блок); `### Итог блока` — резюме ниже.` заменить на:
  ```
  6. **Итог блока.** Допиши в раздел запуска журнала: `### Стандарты` — находки полностью, в каждом блоке; `### Ревью` — находки полностью, только в последнем блоке; `### Итог блока` — резюме ниже.
  ```
- [ ] 4. `SKILL.md:100` — строку резюме `   Стандарты: <замечаний нет | К <к>, В <в>, М <м> | после последнего блока><, только по образцам — нет банка знаний>.` заменить на две:
  ```
     Стандарты: <замечаний нет | К <к>, В <в>, М <м> | не выполнено — <причина>><, только по образцам — нет банка знаний>.
     Правки: <нет | `/execute <N> <slug> --fixes` — после просмотра PR>.
  ```
- [ ] 5. `review.md:3` — строку `Читает скилл `execute` на шаге 5 — только в запуске последнего блока, цикл не остановлен. …` (до `кода для этого не читаешь.`) заменить на:
  ```
  Читает скилл `execute` на шаге 5 — в каждом блоке, цикл не остановлен. Промежуточный блок (k < M) — только стандарты; последний или единственный — ревью и стандарты. Агенты ревью и стандартов — только чтение, ничего не правят. Их находки сводишь только механически: не проверяешь, не оцениваешь, не выбрасываешь; кода для этого не читаешь.
  ```
- [ ] 6. `review.md:7` — `Запусти параллельно, по имени, без истории сессии — только этих:` заменить на `Последний или единственный блок — запусти параллельно, по имени, без истории сессии, только этих:`
- [ ] 7. `review.md` — после строки `:12` («Каждому: путь к плану, рабочая папка, база — …») добавить абзац:
  ```

  Промежуточный блок — только `standards-reviewer`, по имени, без истории сессии; вход — как выше, база — `git -C <рабочая папка> merge-base origin/long/<N>-<slug> HEAD`: ветка блока начата от long-ветки, прошлые блоки в неё слиты — в дифф идёт только этот блок. Команда упала — «Стандарты: не выполнено — <вывод>», агента не запускай.
  ```
- [ ] 8. `review.md:20` — в конец строки `- **Стандарты**: номера — СК1, СВ1, СМ1…; находка с теми же … — не повторяй: «= ревью К1».` дописать: ` В промежуточном блоке ревью нет — без сведения.`
- [ ] 9. `review.md:30` — `Находки не исправляешь: что исправить, решает пользователь после итога.` заменить на `Находки не исправляешь: что исправить, решает пользователь после итога — через `/execute <N> <slug> --fixes`.`
- [ ] 10. `review.md:34` — после строки `Сообщи — только первая строка каждой находки; сначала ревью, потом стандарты:` добавить строку: `Промежуточный блок — вместо строк ревью «Ревью: после последнего блока.»`
- [ ] 11. `review.md:59` — `Исправить: <К1, В1, СК1, СВ1…> — критичные и важные; минорные — по желанию.` заменить на `Исправить: <К1, В1, СК1, СВ1…> — критичные и важные; минорные — по желанию. Правки — `/execute <N> <slug> --fixes`.`
- [ ] 12. `standards-reviewer.md:3` — `Запускается скиллом execute параллельно с ревью зон, один раз на план.` заменить на `Запускается скиллом execute в каждом блоке плана, в последнем — параллельно с ревью зон.`
- [ ] 13. `standards-reviewer.md:30` — строку `- **База для сравнения** — начало ветки плана (передаёт `execute`); изменения — `git diff <база>`, весь план целиком; …` заменить на:
  ```
  - **База для сравнения** — начало изменений (передаёт `execute`): в промежуточном блоке — начало блока, в последнем — начало ветки плана; изменения — `git diff <база>`; `plans/` — не изменения, не смотри.
  ```
- [ ] 14. Коммит

### Приёмка
- [ ] Что даёт этот PR — проверено: шаг 5 — в каждом блоке; промежуточный — только `standards-reviewer` с базой long, последний — три агента с базой `dev`
- [ ] Крайние случаи обработаны: `merge-base` с long упал, агент упал, цикл остановлен — исходы в `review.md` / `SKILL.md`
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
- нет

## После завершения
- Ручная проверка ✋ (план из ≥ 2 блоков, проект с подключённым плагином):
  - промежуточный блок с нарушением стандарта — в журнале `### Стандарты`, находка только по файлам блока (база long), резюме «Ревью: после последнего блока», «Правки: `/execute … --fixes`»;
  - промежуточный блок без нарушений — «Стандарты: замечаний нет»;
  - последний блок — три агента, база `dev`;
  - PR блока с комментариями к строкам и общими → `/execute <N> <slug> --fixes` — список из PR и `### Стандарты`, выбор, коммит агента, PR обновлён без задвоенных проверок, статус PR прежний;
  - задача в In review (PR с `Closes` переведён `task pr --ready`) → `--fixes` берёт ветку через `task start` без отказа;
  - повторный `--fixes` — исправленное прошлым разделом не в выборе;
  - спорный пункт (против правила банка) → «⚠️ спор» без повторных попыток;
  - итоговый PR `task/<N>-final` → `--fixes` обновляет его через `task final`.

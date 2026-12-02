# Ядро команд task

**Цель:** в `:core` появляется библиотека ядра команд `task`: статусы и таблица переходов задачи, результат решения и действие, общие куски фактов и правила отказов, порты `FactSource` и `ActionExecutor`.
**Архитектура:** «функциональное ядро, императивная оболочка»: факты (данные) → правила и таблица переходов (чистые функции) → `Decision` (отказ или действия-данные) → исполнитель (порт, реализация — #186). Команды на ядро не переводятся (#164, #165); #163 даёт им библиотеку.
**Стек:** Kotlin, Kotest + KotestKit, Kover (порог `:core` — 100), detekt со `scripts/detekt.yml`.

---

## Ограничения
- Не трогать: команды `task` и шаги `setup` в `:scripts` (`scripts/src/main/.../task/command/`, `.../setup/`) — их перевод на ядро — #164 и #165.
- Не трогать: `docs/commands/*.md`, `docs/workflow.md` — текст отказа `pr` правит #164 при переводе `pr`, раздел «Доска» — #166.
- `:core` — только Kotlin, без библиотек и внешнего мира (`scripts/ARCHITECTURE.md`, «Правила»); покрытие `:core` — 100 (KT-TEST-7), порог `:scripts` (97) и `:adapters` (99) не снижаются.
- Тексты отказов и сообщений — как в командах сейчас, кроме «не ветка задачи» (форма `done`, см. «Обзор решения»).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `Status` и таблица переходов `TaskLifecycle` (решение статуса для `groomed`, `plan`, `start`, `pr --ready`, `final`, `done`); `Action` с первым типом `MoveCard`, `Decision`, порт `ActionExecutor`; куски фактов `Workspace`, `TaskFacts`, `BranchFacts`, `PullRequestFacts` и порт `FactSource`; библиотека правил `Rules` с `findFirstRefusal`; `BranchName` переезжает в `:core`.
- Какую проблему решает, что даёт: одна общая проверка вместо 2–4 копий в командах, жизненный цикл задачи — в одном месте, решение тестируется данными без моков.
- Как встраивается: `:core` уже подключён к `:adapters`, `:app`, `:scripts`; `Board` (`:adapters`) берёт статусы из `Status`; остальное ядро вызовут #164/#165, порты реализует #186.
- Критерии цели:
  - спеки `:core` зелёные, порог покрытия `:core` — 100 (`./gradlew :core:check`);
  - таблица переходов воспроизводит поведение `task`: каждая строка — случай `TaskLifecycleSpec`;
  - общие проверки — по одному правилу: незакоммиченные, закрыта, эпик, расходится с origin, нет PR, уже слит, не ветка задачи;
  - единственный перечень статусов — `Status`: `Board.STATUSES` ссылается на него; константы статусов `Board` убраны — вызовы берут `Status.<…>.title`;
  - `./gradlew build` зелёный.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskError.kt` — `Refusal` (код 1) и `Failure` (код 2); `Refusal` живёт до перевода команд (#164);
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:34-42` — константы статусов и `STATUSES`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/BranchName.kt` — разбор имени ветки задачи; спека и данные — `scripts/src/test/.../task/git/BranchNameSpec.kt`, `BranchNameSpecData.kt` (их `make…` нигде больше не вызываются);
  - переходы статусов: `Grooming.kt:15-22`, `StartCommand.kt:55-60`, `StartCommand.kt:92`, `PrCommand.kt:67-73`, `FinalCommand.kt:48-49`, `DoneCommand.kt:109-121` (`:scripts`, `task/command/`);
  - копии проверок: незакоммиченные — `StartCommand:39`, `DoneCommand:38`, `FinalCommand:35`, `Publisher:26`; закрыта — `PlanCommand:54`, `GroomedCommand:29`, `StartCommand:92`; эпик — `PlanCommand:57`, `GroomedCommand:32`, `StartCommand:92`; расходится с origin — `PlanCommand:74`, `StartCommand:226`; нет PR — `DoneCommand:41`, `PrCommand:61`; уже слит — `Publisher:39`, `PrCommand:63`; не ветка задачи — `DoneCommand:35`, `PrCommand:33`.
- Паттерны: спека — `class XSpec : BehaviorSpec({` одной строкой; функция с результатом — `shouldReturnTest`, однотипные случаи — `withGivens` (`TaskErrorSpec.kt`, `BranchNameSpec.kt`); данные — `…SpecData.kt` с `make…` и `const val`.
- Зависимости: KotestKit (`case`, `withGivens`, `shouldReturnTest`, `TestOptions`, `then`, `` `when` ``), mockk — в тестах `:core` через `libs.kotestkit`.

## Структура файлов
Корень пакетов: `scripts/core/src/main/kotlin/io/github/nakulov/standards/` (далее `main/`), тесты — `scripts/core/src/test/kotlin/io/github/nakulov/standards/` (далее `test/`).

Действия и результат решения:
- Создать: `main/action/Action.kt` — действие-данные: `describe()`, `report()`, `isDestructive`; тип `MoveCard`
- Создать: `main/action/Decision.kt` — итог решения: `Refused(text)` | `Proceed(actions, notes)`
- Создать: `main/action/ActionExecutor.kt` — порт исполнителя; вход: `execute(actions: List<Action>, isDryRun: Boolean)`
- Создать: `test/action/ActionSpec.kt` — тексты и признак `MoveCard`

Цикл задачи:
- Создать: `main/lifecycle/Status.kt` — перечень статусов доски
- Создать: `main/lifecycle/TransitionRow.kt` — строка таблицы: исходные статусы, условие, исход → `Decision`
- Создать: `main/lifecycle/TaskLifecycle.kt` — таблица переходов; вход: `decideOn<Команда>(issue: Int, status: Status[, isLastPart: Boolean]): Decision`
- Создать: `test/lifecycle/TaskLifecycleSpec.kt`, `TaskLifecycleSpecData.kt` — по случаю на строку таблицы
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:34-42` — константы статусов убрать, `STATUSES` из `Status`
- Изменить: вызовы `Board.BACKLOG`…`Board.DONE` → `Status.<…>.title` — 6 команд `scripts/src/main/kotlin/…/task/command/`, 3 спеки `scripts/src/test/kotlin/…/task/command/`, `BoardSpec` (задача 3)

Факты и правила:
- Создать: `main/fact/Workspace.kt` — рабочая папка
- Создать: `main/fact/TaskFacts.kt` — задача
- Создать: `main/fact/BranchFacts.kt` — ветка
- Создать: `main/fact/PullRequestFacts.kt` — PR ветки
- Создать: `main/fact/FactSource.kt` — порт сбора фактов; вход: `getWorkspace()`, `getTask(number)`, `getBranch(name)`, `findPullRequest(branch)`
- Создать: `main/rules/Rules.kt` — общие правила отказов и `findFirstRefusal`
- Создать: `test/rules/RulesSpec.kt`, `RulesSpecData.kt` — правила
- Изменить: `scripts/ARCHITECTURE.md:10` — пакет `fact/` в строке `:core`
- Изменить: `scripts/core/build.gradle.kts:8-9` — `testImplementation(libs.mockk)`

Ветка задачи в ядре:
- Переместить: `scripts/src/main/.../task/git/BranchName.kt` → `main/task/git/BranchName.kt` — пакет тот же, импорты команд не меняются
- Переместить: `scripts/src/test/.../task/git/BranchNameSpec.kt`, `BranchNameSpecData.kt` → `test/task/git/`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — «функциональное ядро, императивная оболочка» (#163, решение 1; журнал груминга пп. 1–6).
- Решения:
  - типы `Action` в #163 — только контракт и `MoveCard` (его даёт таблица переходов); остальные типы пишут #164/#165 в PR перевода своей команды или шага — изменено при плане: груминг п. 3 записал «типы действий» в #163; ≈ 40 видов изменяющих вызовов увеличили бы задачу до ≈ 50 файлов / 6 PR, а тип, написанный рядом с создающим его решением, проверяется запуском команды;
  - таблица переходов возвращает `Decision` сразу: «перевести» → `Proceed([MoveCard])`, «оставить» → `Proceed([], notes)`, «отказать» → `Refused` — #164 не переводит исход таблицы в решение в каждой команде;
  - функции таблицы — по одной на команду (`decideOnStart`), без перечня команд: у `pr --ready` и `done` есть условие, у остальных нет — сигнатура это показывает; имена `decideOn…` не совпадают с решениями команд #164 (`decideStart(StartFacts)`);
  - условие «Part of» — параметр `isLastPart`: `pr --ready` — ссылка PR `Closes`, `done` — задача закрыта; строка без условия — `isLastPart = null`;
  - тексты строк таблицы — шаблоны с `<N>` и `<статус>`, как в `docs/commands/*.md`: таблица читается как документ;
  - `done` из Done — «оставить» с текстом «#<N> → Done»: сейчас `DoneCommand:117` не двигает карточку, но печатает переход;
  - правило возвращает `Decision.Refused?` — отдельного типа `Refusal` нет: отказ правила и отказ решения — одно и то же;
  - имена по KT-NAME-9: правила — `find…Refusal`, первый отказ — `findFirstRefusal`, порт — `getWorkspace()`, `getTask()`, `getBranch()`, `findPullRequest()` (в груминге — `workspace()`, `firstRefusal` и т. п.);
  - `FactSource.findPullRequest(branch)` — по ветке, а не по задаче: PR находят по голове (`Issues.pullRequest(branch)`) — изменено при плане (груминг п. 5: `pullRequest(issue)`);
  - `PullRequestFacts.isClosingIssue` — факт для условия `pr --ready`;
  - «не ветка задачи» — одна форма, как у `done`: `<ветка> — не ветка задачи: <подсказка>`, на отсоединённом HEAD — «HEAD отсоединён»; у `task pr` уходят «» вокруг имени и пустое «» на HEAD — изменено при плане (груминг п. 6: тексты как сейчас), `pr.md` правит #164;
  - `BranchName` переезжает в `:core` с тем же пакетом `task.git`: правило «не ветка задачи» разбирает имя, а `:scripts` видит класс по прежнему импорту;
  - пакет фактов — `fact/`: куски нужны и правилам, и решениям команд; строка `:core` в `ARCHITECTURE.md` дополняется;
  - `Status.entries`, `Status.BACKLOG.title` — получатель `Status.<имя>`, цепочкой по KT-FMT-2 не считается.
- Как вписывается в систему: ядро в `dev` до #164 не вызывается — кроме `Status` через `Board`; неудобный API всплывёт в #164 → «Решено в работе» #163.
- Обратная совместимость: не нужна — константы статусов `Board` убраны, их 23 вызова в 10 файлах переходят на `Status.<…>.title` (задача 3); `Board.STATUSES` остаётся; ядро новое.
- Запасной: решения всех команд в #163 — переходим, если в #164 окажется, что API ядра без решений команд не проверить.
- Отклонено:
  - все типы `Action` в #163 — ≈ 50 файлов / 6 PR, типы по чтению старых `run` без запуска;
  - перечень команд (`enum`) для таблицы — у разных команд разная сигнатура условия, `enum` прятал бы её;
  - текст «не ветка задачи» формы `pr` («<ветка>») — на HEAD печатает пустое «»;
  - «не ветка задачи» без общего правила — 2 копии остаются.

## Технические детали
- Структуры данных: `Status(title)` — 5 значений по `Board.kt:36-40`; `TransitionRow` — `Move(from, to, isLastPart)`, `Stay(from, note, isLastPart)`, `Refuse(from, text, isLastPart)`; факты — см. задачи 4–6.
- Таблица переходов (из `docs/commands/*.md` и кода команд):

| Команда | Из | Условие | Исход |
|---|---|---|---|
| `groomed`, `plan` | Backlog | — | → Groomed |
| `groomed`, `plan` | Groomed, In progress, In review, Done | — | оставить: «#<N> уже в «<статус>»» |
| `start` | Groomed | — | → In progress |
| `start` | In progress | — | оставить: «#<N> уже In progress» |
| `start` | Backlog, In review, Done | — | отказ: «#<N> в статусе «<статус>» — сначала груминг» |
| `pr --ready` | любой | `Closes` | → In review |
| `pr --ready` | любой | `Part of` | оставить: «#<N> — PR не последний (Part of), статус остаётся» |
| `final` | любой | — | → In review |
| `done` | Backlog, Groomed, In progress, In review | задача закрыта | → Done |
| `done` | Done | задача закрыта | оставить: «#<N> → Done» |
| `done` | любой | задача открыта | оставить: «#<N> открыта — не последний PR задачи, статус остаётся» |

- Поток: оболочка команды (#164) собирает куски через `FactSource` → решение команды зовёт `Rules.findFirstRefusal(…)` и `TaskLifecycle.decideOn…` → `Decision` → `Refused` — код 1, `Proceed` — `ActionExecutor.execute`, `notes` печатает оболочка.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: решение статуса задачи по таблице переходов
  - [x] Задача 1: Действие и результат решения
  - [x] Задача 2: Статусы и таблица переходов
  - [x] Задача 3: `Board` берёт статусы из `Status`
  - [x] Приёмка
- PR 2: общие правила отказов над кусками фактов
  - [x] Задача 4: Рабочая папка и порядок правил
  - [x] Задача 5: Правила задачи
  - [x] Задача 6: Правила ветки и PR
  - [x] Задача 7: Порт сбора фактов
  - [x] Приёмка
- PR 3: правило «не ветка задачи» в ядре
  - [x] Задача 8: `BranchName` переезжает в `:core`
  - [x] Задача 9: Правило «не ветка задачи»
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- комментарий в #164: типы `Action` — в PR перевода команды; текст «не ветка задачи» у `pr` — форма `done`, `pr.md` правится при переводе `pr`; таблица — `TaskLifecycle.decideOn…`, правила — `Rules.find…Refusal`;
- комментарий в #165: типы `Action` шагов setup пишет #165, `isDestructive` — свойство `Action`;
- комментарий в #186: `FactSource` — `getWorkspace()`, `getTask(number)`, `getBranch(name)`, `findPullRequest(branch)`; `ActionExecutor.execute(actions, isDryRun)`;
- ручной критерий #163 «перечень статусов доски найден и записан в задачу спеки сверки» — закрыт при груминге комментарием в #166 (issuecomment-7312112662): перечня в стандарте нет, раздел «Доска» пишет #166; отметить в теле #163.

## PR 1: решение статуса задачи по таблице переходов
**Объём:** `main/action/` — результат решения и действие; `main/lifecycle/` — статусы и таблица; `Board.kt` и вызовы его констант — статусы из `Status`; ≈ 20 файлов

### Задача 1: Действие и результат решения
- Создать: `main/lifecycle/Status.kt` — перечень статусов (нужен `MoveCard`)
- Создать: `main/action/Action.kt` — действие-данные с текстами `--dry-run` и после выполнения
- Создать: `main/action/ActionExecutor.kt` — порт исполнителя
- Создать: `test/action/ActionSpec.kt` — тексты и признак `MoveCard`

- [x] 1. Падающий тест: тексты и признак `MoveCard` — `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/ActionSpec.kt`
```kotlin
package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.lifecycle.Status
import io.kotest.core.spec.style.BehaviorSpec

class ActionSpec : BehaviorSpec({
    val moveCard = Action.MoveCard(issue = 163, status = Status.IN_REVIEW)

    shouldReturnTest(expected = "перевести #163 в «In review»") {
        moveCard.describe()
    }

    shouldReturnTest(expected = "#163 → In review") {
        moveCard.report()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "перевод карточки не удаляет")) {
        moveCard.isDestructive
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*ActionSpec*'` — падает: `Unresolved reference: Action` (и `Status`)
- [x] 3. Минимальный код. `Status` нужен спеке — создаётся здесь, таблица — в задаче 2.

`scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/Status.kt`:
```kotlin
package io.github.nakulov.standards.lifecycle

/**
 * Статус задачи на доске проекта. [title] — имя варианта поля Status на доске; единственный перечень статусов.
 */
enum class Status(
    val title: String,
) {
    BACKLOG(title = "Backlog"),
    GROOMED(title = "Groomed"),
    IN_PROGRESS(title = "In progress"),
    IN_REVIEW(title = "In review"),
    DONE(title = "Done"),
}
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt`:
```kotlin
package io.github.nakulov.standards.action

import io.github.nakulov.standards.lifecycle.Status

/**
 * Действие команды — данные: что изменить во внешнем мире. Выполняет [ActionExecutor]: после успеха печатает
 * [report], при `--dry-run` — только [describe]. Типы пишутся рядом с решением, которое их создаёт.
 */
sealed interface Action {

    /** Удаляющее действие — режимы setup спрашивают подтверждение. */
    val isDestructive: Boolean

    /** Что будет сделано — строка `--dry-run`. */
    fun describe(): String

    /** Что сделано — строка после выполнения. */
    fun report(): String

    /** Перевести карточку задачи [issue] в [status]. */
    data class MoveCard(
        val issue: Int,
        val status: Status,
        override val isDestructive: Boolean = false,
    ) : Action {

        override fun describe(): String {
            return "перевести #$issue в «${status.title}»"
        }

        override fun report(): String {
            return "#$issue → ${status.title}"
        }
    }
}
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/action/ActionExecutor.kt`:
```kotlin
package io.github.nakulov.standards.action

/**
 * Исполнитель действий решения — один на все команды; реализация — в `:adapters`.
 */
interface ActionExecutor {

    /** Выполняет [actions] по порядку и печатает `report()` каждого; [isDryRun] — только печатает `describe()`. */
    fun execute(actions: List<Action>, isDryRun: Boolean)
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*ActionSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог 100: `Status` и `MoveCard` создаются спекой, у `ActionExecutor` строк нет)
- [x] 6. Коммит — тест и код вместе

### Задача 2: Статусы и таблица переходов
- Создать: `main/action/Decision.kt` — отказ или действия с заметками
- Создать: `main/lifecycle/TransitionRow.kt` — строка таблицы → `Decision`
- Создать: `main/lifecycle/TaskLifecycle.kt` — таблица переходов по командам
- Создать: `test/lifecycle/TaskLifecycleSpec.kt`, `TaskLifecycleSpecData.kt` — случай на каждую строку таблицы

- [x] 1. Падающий тест: строки таблицы — `scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpecData.kt`
```kotlin
package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.Decision

const val TASK_NUMBER = 163

fun makeMove(status: Status): Decision {
    return Decision.Proceed(actions = listOf(Action.MoveCard(issue = TASK_NUMBER, status = status)))
}

fun makeNote(text: String): Decision {
    return Decision.Proceed(actions = emptyList(), notes = listOf(text))
}

fun makeRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}
```
`scripts/core/src/test/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycleSpec.kt`:
```kotlin
package io.github.nakulov.standards.lifecycle

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class TaskLifecycleSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "groomed из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.GROOMED), arg2 = Status.BACKLOG),
        case(arg1 = makeNote(text = "#163 уже в «Groomed»"), arg2 = Status.GROOMED),
        case(arg1 = makeNote(text = "#163 уже в «In progress»"), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeNote(text = "#163 уже в «In review»"), arg2 = Status.IN_REVIEW),
        case(arg1 = makeNote(text = "#163 уже в «Done»"), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnGroomed(TASK_NUMBER, status)
        }
    }

    withGivens(
        nameFn = { case -> "start из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.IN_PROGRESS), arg2 = Status.GROOMED),
        case(arg1 = makeNote(text = "#163 уже In progress"), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeRefusal(text = "#163 в статусе «Backlog» — сначала груминг"), arg2 = Status.BACKLOG),
        case(arg1 = makeRefusal(text = "#163 в статусе «In review» — сначала груминг"), arg2 = Status.IN_REVIEW),
        case(arg1 = makeRefusal(text = "#163 в статусе «Done» — сначала груминг"), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnStart(TASK_NUMBER, status)
        }
    }

    withGivens(
        nameFn = { case -> "pr --ready из ${case.arg2.title}, последний PR: ${case.arg3}" },
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.IN_PROGRESS,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.BACKLOG,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.DONE,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 — PR не последний (Part of), статус остаётся"),
            arg2 = Status.IN_PROGRESS,
            arg3 = false,
        ),
    ) { expected, status, isLastPart ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnPullRequestReady(
                TASK_NUMBER,
                status,
                isLastPart,
            )
        }
    }

    withGivens(
        nameFn = { case -> "final из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.BACKLOG),
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnFinal(TASK_NUMBER, status)
        }
    }

    withGivens(
        nameFn = { case -> "done из ${case.arg2.title}, задача закрыта: ${case.arg3}" },
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.IN_REVIEW,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.BACKLOG,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.GROOMED,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.IN_PROGRESS,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 → Done"),
            arg2 = Status.DONE,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 открыта — не последний PR задачи, статус остаётся"),
            arg2 = Status.IN_REVIEW,
            arg3 = false,
        ),
        case(
            arg1 = makeNote(text = "#163 открыта — не последний PR задачи, статус остаётся"),
            arg2 = Status.DONE,
            arg3 = false,
        ),
    ) { expected, status, isLastPart ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnDone(
                TASK_NUMBER,
                status,
                isLastPart,
            )
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*TaskLifecycleSpec*'` — падает: `Unresolved reference: Decision` (и `TaskLifecycle`)
- [x] 3. Минимальный код.

`scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Decision.kt`:
```kotlin
package io.github.nakulov.standards.action

/**
 * Итог решения команды: отказ или действия. Сбой (код 2) решением не бывает — его бросают адаптеры.
 */
sealed interface Decision {

    /** Процесс не пускает — код 1; [text] — одна строка «что не так — что делать». */
    data class Refused(
        val text: String,
    ) : Decision

    /** [actions] выполняются по порядку; [notes] — сообщения без действия, например «статус остаётся». */
    data class Proceed(
        val actions: List<Action>,
        val notes: List<String> = emptyList(),
    ) : Decision
}
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TransitionRow.kt`:
```kotlin
package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.Decision

private const val ISSUE_TOKEN = "<N>"
private const val STATUS_TOKEN = "<статус>"

private fun fill(
    template: String,
    issue: Int,
    status: Status,
): String {
    return template.replace(oldValue = ISSUE_TOKEN, newValue = "$issue")
        .replace(oldValue = STATUS_TOKEN, newValue = status.title)
}

/**
 * Строка таблицы переходов: из статусов [from] при условии [isLastPart] (`null` — без условия) — исход. В текстах
 * `<N>` и `<статус>` заменяются номером и текущим статусом задачи.
 */
internal sealed interface TransitionRow {

    val from: Set<Status>
    val isLastPart: Boolean?

    fun toDecision(issue: Int, status: Status): Decision

    /** Перевести в [to]. */
    data class Move(
        override val from: Set<Status>,
        val to: Status,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            return Decision.Proceed(actions = listOf(Action.MoveCard(issue = issue, status = to)))
        }
    }

    /** Оставить статус, напечатать [note]. */
    data class Stay(
        override val from: Set<Status>,
        val note: String,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            val text = fill(
                note,
                issue,
                status,
            )
            return Decision.Proceed(actions = emptyList(), notes = listOf(text))
        }
    }

    /** Отказать с [text]. */
    data class Refuse(
        override val from: Set<Status>,
        val text: String,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            val refusal = fill(
                text,
                issue,
                status,
            )
            return Decision.Refused(text = refusal)
        }
    }
}
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/TaskLifecycle.kt`:
```kotlin
package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Decision

private const val ALREADY_IN = "#<N> уже в «<статус>»"
private const val ALREADY_IN_PROGRESS = "#<N> уже <статус>"
private const val NOT_GROOMED = "#<N> в статусе «<статус>» — сначала груминг"
private const val NOT_LAST_PULL_REQUEST = "#<N> — PR не последний (Part of), статус остаётся"
private const val ALREADY_DONE = "#<N> → <статус>"
private const val STILL_OPEN = "#<N> открыта — не последний PR задачи, статус остаётся"

/**
 * Жизненный цикл задачи — таблица переходов статуса доски по командам `task`. Строка: исходные статусы, условие
 * «PR последний» и исход — перевести, оставить с сообщением или отказать. Машина проверяет переход, а не владеет
 * состоянием: статус — факт на входе. Таблица записана по документам команд в `docs/commands/`.
 */
object TaskLifecycle {

    private val anyStatus = Status.entries.toSet()
    private val groomedRows = listOf(
        TransitionRow.Move(from = setOf(Status.BACKLOG), to = Status.GROOMED),
        TransitionRow.Stay(from = anyStatus - Status.BACKLOG, note = ALREADY_IN),
    )

    private val startRows = listOf(
        TransitionRow.Move(from = setOf(Status.GROOMED), to = Status.IN_PROGRESS),
        TransitionRow.Stay(from = setOf(Status.IN_PROGRESS), note = ALREADY_IN_PROGRESS),
        TransitionRow.Refuse(from = setOf(Status.BACKLOG, Status.IN_REVIEW, Status.DONE), text = NOT_GROOMED),
    )
    private val pullRequestReadyRows = listOf(
        TransitionRow.Move(
            from = anyStatus,
            to = Status.IN_REVIEW,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = anyStatus,
            note = NOT_LAST_PULL_REQUEST,
            isLastPart = false,
        ),
    )
    private val finalRows = listOf(
        TransitionRow.Move(from = anyStatus, to = Status.IN_REVIEW),
    )
    private val doneRows = listOf(
        TransitionRow.Move(
            from = anyStatus - Status.DONE,
            to = Status.DONE,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = setOf(Status.DONE),
            note = ALREADY_DONE,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = anyStatus,
            note = STILL_OPEN,
            isLastPart = false,
        ),
    )

    fun decideOnGroomed(issue: Int, status: Status): Decision {
        return decide(
            rows = groomedRows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    fun decideOnStart(issue: Int, status: Status): Decision {
        return decide(
            rows = startRows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    /** [isLastPart] — PR закрывает задачу (`Closes`), а не `Part of`. */
    fun decideOnPullRequestReady(
        issue: Int,
        status: Status,
        isLastPart: Boolean,
    ): Decision {
        return decide(
            rows = pullRequestReadyRows,
            issue = issue,
            status = status,
            isLastPart = isLastPart,
        )
    }

    fun decideOnFinal(issue: Int, status: Status): Decision {
        return decide(
            rows = finalRows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    /** [isLastPart] — задача закрыта: слит её последний PR (`Closes`). */
    fun decideOnDone(
        issue: Int,
        status: Status,
        isLastPart: Boolean,
    ): Decision {
        return decide(
            rows = doneRows,
            issue = issue,
            status = status,
            isLastPart = isLastPart,
        )
    }

    /** [isLastPart] — `null` у команды без условия: её строки условия не имеют. */
    private fun decide(
        rows: List<TransitionRow>,
        issue: Int,
        status: Status,
        isLastPart: Boolean?,
    ): Decision {
        return rows.first { row -> status in row.from && (row.isLastPart == null || row.isLastPart == isLastPart) }
            .toDecision(issue, status)
    }
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*TaskLifecycleSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог 100: каждая строка таблицы и каждый тип `TransitionRow` — в случаях спеки)
- [x] 6. Коммит — тест и код вместе

### Задача 3: `Board` берёт статусы из `Status`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/board/Board.kt:34-42` — константы статусов убрать, `STATUSES` из `Status`
- Изменить: вызовы констант статусов `Board` → `Status.<…>.title` (23 места, 10 файлов; `Board.STATUSES` не трогать):
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/StartCommand.kt:55,56,58,59,92` (в 92 — две константы)
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/NewCommand.kt:53,54,56`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/DoneCommand.kt:117,118,120`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/Grooming.kt:17,20,21`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/FinalCommand.kt:48,49`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/command/PrCommand.kt:69,70`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/PlanCommandSpec.kt:175,204`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/GroomingSpec.kt:33`
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/command/GroomedCommandSpec.kt:43`
  - `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/board/BoardSpec.kt:48`

- [x] 1. Тест: не применим — поведение не меняется, строки статусов те же; прежние `BoardSpec` и спеки `:scripts` — проверка
- [x] 2. Не применим — новой проверки нет
- [x] 3. Код. В `Board.kt` заменить блок `companion object` и добавить импорт `io.github.nakulov.standards.lifecycle.Status`:
```kotlin
    companion object {

        val STATUSES = Status.entries.map { status -> status.title }
    }
```
В каждом файле из списка «Изменить» — замена по месту: `Board.BACKLOG` → `Status.BACKLOG.title`, так же `GROOMED`, `IN_PROGRESS`, `IN_REVIEW`, `DONE`; в шаблонах строк — `${Status.BACKLOG.title}`. Импорт `io.github.nakulov.standards.lifecycle.Status` — в каждый файл; импорт `Board` убрать там, где `Board` больше не используется. После замены `grep -rnE 'Board\.(BACKLOG|GROOMED|IN_PROGRESS|IN_REVIEW|DONE)\b' scripts` — пусто.
- [x] 4. Запустить `./gradlew :adapters:test :scripts:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check` — `BUILD SUCCESSFUL` (порог `:adapters` 99, `:scripts` 97)
- [x] 6. Коммит

### Приёмка
- [x] PR даёт решение статуса по таблице: `TaskLifecycleSpec` — по случаю на строку таблицы «Технических деталей» (11 строк)
- [x] Крайние случаи: `done` из Done, `start` вне Groomed / In progress, `Part of` у `pr --ready` и `done`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: общие правила отказов над кусками фактов
**Объём:** `main/fact/` — куски фактов и порт; `main/rules/` — правила; `ARCHITECTURE.md` — пакет `fact/`; `core/build.gradle.kts` — mockk в тестах; ≈ 10 файлов

### Задача 4: Рабочая папка и порядок правил
- Создать: `main/fact/Workspace.kt` — факты рабочей папки
- Создать: `main/rules/Rules.kt` — `findFirstRefusal`, `findUncommittedRefusal`
- Создать: `test/rules/RulesSpec.kt`, `RulesSpecData.kt` — порядок правил, незакоммиченные изменения
- Изменить: `scripts/core/build.gradle.kts:8-9` — mockk в тестах `:core`: спека проверяет, что правила после отказа не вызываются

- [x] 1. Падающий тест. В `scripts/core/build.gradle.kts` в `dependencies` после `testImplementation(libs.kotestkit)` — строка (как в `scripts/build.gradle.kts:12`; тестовые зависимости в таблицу `ARCHITECTURE.md` не пишутся):
```kotlin
    testImplementation(libs.mockk)
```
`scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpecData.kt`:
```kotlin
package io.github.nakulov.standards.rules

import io.github.nakulov.standards.fact.Workspace

const val BRANCH = "task/163-core-library"
const val ROOT = "/repo"
const val FIRST_REFUSAL = "первый"
private const val CHANGED_FILE = "README.md"

fun makeCleanWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = BRANCH,
    )
}

fun makeDirtyWorkspace(): Workspace {
    return makeWorkspace(
        isClean = false,
        changes = listOf(CHANGED_FILE),
        currentBranch = BRANCH,
    )
}

private fun makeWorkspace(
    isClean: Boolean,
    changes: List<String>,
    currentBranch: String,
): Workspace {
    return Workspace(
        root = ROOT,
        mainRoot = ROOT,
        commonDir = "/repo/.git",
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = currentBranch,
        worktrees = listOf(ROOT),
    )
}
```
`scripts/core/src/test/kotlin/io/github/nakulov/standards/rules/RulesSpec.kt`:
```kotlin
package io.github.nakulov.standards.rules

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.confirmVerified
import io.mockk.mockk

class RulesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    shouldReturnTest(expected = Decision.Refused(text = FIRST_REFUSAL)) {
        Rules.findFirstRefusal(
            { null },
            { Decision.Refused(text = FIRST_REFUSAL) },
            { Decision.Refused(text = "второй") },
        )
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "все правила пройдены — null")) {
        Rules.findFirstRefusal({ null }, { null })
    }

    given(name = "первое правило отказало") {
        val later = mockk<RefusalSupplier>()
        `when` {
            Rules.findFirstRefusal({ Decision.Refused(text = FIRST_REFUSAL) }, later)
            then {
                confirmVerified(later)
            }
        }
    }

    withGivens(
        nameFn = { case -> "изменения: ${case.arg2.changes}" },
        case(
            arg1 = Decision.Refused(text = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"),
            arg2 = makeDirtyWorkspace(),
        ),
        case(arg1 = null, arg2 = makeCleanWorkspace()),
    ) { expected, workspace ->
        shouldReturnTest(expected) {
            Rules.findUncommittedRefusal(workspace)
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference: Workspace` (и `Rules`)
- [x] 3. Минимальный код. `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/Workspace.kt`:
```kotlin
package io.github.nakulov.standards.fact

/**
 * Рабочая папка: [root] — корень текущей копии, [mainRoot] — основной папки проекта, [commonDir] — общий `.git`;
 * [currentBranch] — пустая строка на отсоединённом HEAD; [worktrees] — папки всех копий репозитория.
 */
data class Workspace(
    val root: String,
    val mainRoot: String,
    val commonDir: String,
    val isWorktree: Boolean,
    val isClean: Boolean,
    val changes: List<String>,
    val currentBranch: String,
    val worktrees: List<String>,
)
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/rules/Rules.kt`:
```kotlin
package io.github.nakulov.standards.rules

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.Workspace

typealias RefusalSupplier = () -> Decision.Refused?

private const val UNCOMMITTED = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"

/**
 * Общие правила команд `task`: правило — условие над куском фактов и текст отказа; нарушено — отказ, иначе `null`.
 * Часть текста, которая у команд разная, — параметром `hint`.
 */
object Rules {

    /** Первый отказ из [checks] по порядку; правила после него не проверяются — зависимые отказы не шумят. */
    fun findFirstRefusal(vararg checks: RefusalSupplier): Decision.Refused? {
        return checks.firstNotNullOfOrNull { check -> check() }
    }

    fun findUncommittedRefusal(workspace: Workspace): Decision.Refused? {
        if (workspace.isClean) return null
        return Decision.Refused(text = UNCOMMITTED)
    }
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 5: Правила задачи
- Создать: `main/fact/TaskFacts.kt` — факты задачи
- Изменить: `main/rules/Rules.kt` — `findClosedRefusal`, `findEpicRefusal`
- Изменить: `test/rules/RulesSpec.kt`, `RulesSpecData.kt` — случаи закрытой задачи и эпика

- [x] 1. Падающий тест. В `RulesSpecData.kt` — импорты `io.github.nakulov.standards.fact.TaskFacts`, `io.github.nakulov.standards.lifecycle.Status` и функции:
```kotlin
fun makeOpenTask(): TaskFacts {
    return makeTask(isOpen = true, isEpic = false)
}

fun makeClosedTask(): TaskFacts {
    return makeTask(isOpen = false, isEpic = false)
}

fun makeEpic(): TaskFacts {
    return makeTask(isOpen = true, isEpic = true)
}

private fun makeTask(isOpen: Boolean, isEpic: Boolean): TaskFacts {
    return TaskFacts(
        number = 163,
        isOpen = isOpen,
        isEpic = isEpic,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}
```
В `RulesSpec.kt` — в конец спеки:
```kotlin
    withGivens(
        nameFn = { case -> "задача открыта: ${case.arg2.isOpen}" },
        case(arg1 = Decision.Refused(text = "#163 закрыта"), arg2 = makeClosedTask()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findClosedRefusal(task)
        }
    }

    withGivens(
        nameFn = { case -> "эпик: ${case.arg2.isEpic}" },
        case(arg1 = Decision.Refused(text = "#163 — эпик: план — на подзадачу"), arg2 = makeEpic()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findEpicRefusal(task, hint = "план — на подзадачу")
        }
    }
```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference: TaskFacts`
- [x] 3. Минимальный код. `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/TaskFacts.kt`:
```kotlin
package io.github.nakulov.standards.fact

import io.github.nakulov.standards.lifecycle.Status

/**
 * Задача [number]: открыта ли, эпик ли, номера открытых блокеров и статус на доске.
 */
data class TaskFacts(
    val number: Int,
    val isOpen: Boolean,
    val isEpic: Boolean,
    val openBlockers: List<Int>,
    val status: Status,
)
```
В `Rules.kt` — импорт `io.github.nakulov.standards.fact.TaskFacts` и функции в конец `Rules`:
```kotlin
    fun findClosedRefusal(task: TaskFacts): Decision.Refused? {
        if (task.isOpen) return null
        return Decision.Refused(text = "#${task.number} закрыта")
    }

    /** [hint] — что делать с эпиком в этой команде, например «план — на подзадачу». */
    fun findEpicRefusal(task: TaskFacts, hint: String): Decision.Refused? {
        if (!task.isEpic) return null
        return Decision.Refused(text = "#${task.number} — эпик: $hint")
    }
```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: Правила ветки и PR
- Создать: `main/fact/BranchFacts.kt` — факты ветки
- Создать: `main/fact/PullRequestFacts.kt` — факты PR ветки
- Изменить: `main/rules/Rules.kt` — `findDivergedRefusal`, `findMissingPullRequestRefusal`, `findMergedPullRequestRefusal`
- Изменить: `test/rules/RulesSpec.kt`, `RulesSpecData.kt` — случаи ветки и PR

- [x] 1. Падающий тест. В `RulesSpecData.kt` — импорты `io.github.nakulov.standards.fact.BranchFacts`, `io.github.nakulov.standards.fact.PullRequestFacts`, константа под `ROOT`:
```kotlin
const val DEV = "dev"
```
и функции:
```kotlin
fun makeDivergedBranch(): BranchFacts {
    return makeBranch(isDiverged = true)
}

fun makeSyncedBranch(): BranchFacts {
    return makeBranch(isDiverged = false)
}

fun makeOpenPullRequest(): PullRequestFacts {
    return makePullRequest(isMerged = false)
}

fun makeMergedPullRequest(): PullRequestFacts {
    return makePullRequest(isMerged = true)
}

private fun makeBranch(isDiverged: Boolean): BranchFacts {
    return BranchFacts(
        name = BRANCH,
        hasLocal = true,
        hasRemote = true,
        isMerged = false,
        isDiverged = isDiverged,
        base = DEV,
        openedAt = ROOT,
    )
}

private fun makePullRequest(isMerged: Boolean): PullRequestFacts {
    return PullRequestFacts(
        number = 200,
        isMerged = isMerged,
        isClosingIssue = true,
    )
}
```
В `RulesSpec.kt` — в конец спеки:
```kotlin
    withGivens(
        nameFn = { case -> "ветка расходится с origin: ${case.arg2.isDiverged}" },
        case(
            arg1 = Decision.Refused(
                text = "локальная task/163-core-library расходится с origin/task/163-core-library — сведите вручную",
            ),
            arg2 = makeDivergedBranch(),
        ),
        case(arg1 = null, arg2 = makeSyncedBranch()),
    ) { expected, branch ->
        shouldReturnTest(expected) {
            Rules.findDivergedRefusal(branch)
        }
    }

    withGivens(
        nameFn = { case -> "нет PR — PR ветки: ${case.arg2}" },
        case(arg1 = Decision.Refused(text = "у ветки task/163-core-library нет PR — сначала task pr"), arg2 = null),
        case(arg1 = null, arg2 = makeOpenPullRequest()),
    ) { expected, pullRequest ->
        shouldReturnTest(expected) {
            Rules.findMissingPullRequestRefusal(
                BRANCH,
                pullRequest,
                hint = "сначала task pr",
            )
        }
    }

    withGivens(
        nameFn = { case -> "уже слит — PR ветки: ${case.arg2}" },
        case(arg1 = Decision.Refused(text = "PR #200 уже слит — task done"), arg2 = makeMergedPullRequest()),
        case(arg1 = null, arg2 = makeOpenPullRequest()),
        case(arg1 = null, arg2 = null),
    ) { expected, pullRequest ->
        shouldReturnTest(expected) {
            Rules.findMergedPullRequestRefusal(pullRequest)
        }
    }
```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference: BranchFacts`
- [x] 3. Минимальный код. `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/BranchFacts.kt`:
```kotlin
package io.github.nakulov.standards.fact

/**
 * Ветка [name] после `git fetch`: есть ли локальная и в origin, слита ли, расходится ли локальная с origin;
 * [base] — ветка, от которой начата; [openedAt] — папка копии, где ветка открыта.
 */
data class BranchFacts(
    val name: String,
    val hasLocal: Boolean,
    val hasRemote: Boolean,
    val isMerged: Boolean,
    val isDiverged: Boolean,
    val base: String? = null,
    val openedAt: String? = null,
)
```
`scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/PullRequestFacts.kt`:
```kotlin
package io.github.nakulov.standards.fact

/**
 * PR ветки [number]: слит ли; [isClosingIssue] — PR закрывает задачу (`Closes`), а не `Part of`.
 */
data class PullRequestFacts(
    val number: Int,
    val isMerged: Boolean,
    val isClosingIssue: Boolean,
)
```
В `Rules.kt` — импорты `io.github.nakulov.standards.fact.BranchFacts`, `io.github.nakulov.standards.fact.PullRequestFacts` и функции в конец `Rules`:
```kotlin
    fun findDivergedRefusal(branch: BranchFacts): Decision.Refused? {
        if (!branch.isDiverged) return null
        return Decision.Refused(text = "локальная ${branch.name} расходится с origin/${branch.name} — сведите вручную")
    }

    /** [hint] — как открыть PR в этой команде, например «сначала task pr». */
    fun findMissingPullRequestRefusal(
        branch: String,
        pullRequest: PullRequestFacts?,
        hint: String,
    ): Decision.Refused? {
        if (pullRequest != null) return null
        return Decision.Refused(text = "у ветки $branch нет PR — $hint")
    }

    fun findMergedPullRequestRefusal(pullRequest: PullRequestFacts?): Decision.Refused? {
        if (pullRequest == null || !pullRequest.isMerged) return null
        return Decision.Refused(text = "PR #${pullRequest.number} уже слит — task done")
    }
```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 7: Порт сбора фактов
- Создать: `main/fact/FactSource.kt` — порт сбора кусков фактов
- Изменить: `scripts/ARCHITECTURE.md:10` — пакет `fact/` в строке `:core`

- [x] 1. Тест: не применим — интерфейс без логики, реализация и её спеки — #186
- [x] 2. Не применим
- [x] 3. Код. `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt`:
```kotlin
package io.github.nakulov.standards.fact

/**
 * Сбор фактов для решения команды — только чтение; реализация — в `:adapters`. Кусок собирается целиком, оболочка
 * команды берёт нужные куски.
 */
interface FactSource {

    fun getWorkspace(): Workspace

    fun getTask(number: Int): TaskFacts

    /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
    fun getBranch(name: String): BranchFacts

    /** PR, открытый из ветки [branch], или `null`. */
    fun findPullRequest(branch: String): PullRequestFacts?
}
```
`scripts/ARCHITECTURE.md:10` — было:
```
| `:core` | чистое ядро: решения команд, setup, правил, цикла задачи и действий — пакеты `task/`, `setup/`, `rules/`, `lifecycle/`, `action/` | — | — |
```
стало:
```
| `:core` | чистое ядро: решения команд, setup, правил, цикла задачи и действий, куски фактов — пакеты `task/`, `setup/`, `rules/`, `lifecycle/`, `action/`, `fact/` | — | — |
```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] PR даёт общие правила: по одному правилу на незакоммиченные, закрыта, эпик, расходится с origin, нет PR, уже слит; тексты — как в командах (`Контекст`, копии проверок)
- [x] Крайние случаи: PR нет — правило «уже слит» молчит; первый отказ останавливает проверку следующих
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 3: правило «не ветка задачи» в ядре
**Объём:** `BranchName` и его спека — из `:scripts` в `:core`; `Rules` — правило; ≈ 6 файлов

### Задача 8: `BranchName` переезжает в `:core`
- Переместить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/BranchName.kt` → `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/git/BranchName.kt`
- Переместить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/git/BranchNameSpec.kt`, `BranchNameSpecData.kt` → `scripts/core/src/test/kotlin/io/github/nakulov/standards/task/git/`

- Изменить: `scripts/detekt-baseline-test.xml` — удалить записи `FunctionOnlyReturningConstant:BranchNameSpecData.kt:*` и `NamedLiteralArgument:BranchNameSpec.kt:*`
- Baseline в `:core` нет и не вводится: замечания detekt не подавляются, а исправляются в перенесённых файлах

- [x] 1. Тест: перенос с правкой под detekt — `BranchNameSpec` в `:core`: литералы `shouldReturnTest` с именованным аргументом `expected` (KT-FUN-4). До переноса — замер `./gradlew :scripts:koverLog` (строка `application line coverage: N%`): N − доля строк `BranchName` < 97 — ⚠️ стоп до переноса, порог не снижается (KT-TEST-7), обсудить с пользователем
- [x] 2. Не применим — поведение не меняется
- [x] 3. Перенос, по команде на вызов:
  - `mkdir -p scripts/core/src/main/kotlin/io/github/nakulov/standards/task/git`
  - `mkdir -p scripts/core/src/test/kotlin/io/github/nakulov/standards/task/git`
  - `git mv scripts/src/main/kotlin/io/github/nakulov/standards/task/git/BranchName.kt scripts/core/src/main/kotlin/io/github/nakulov/standards/task/git/BranchName.kt`
  - `git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/git/BranchNameSpec.kt scripts/core/src/test/kotlin/io/github/nakulov/standards/task/git/BranchNameSpec.kt`
  - `git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/git/BranchNameSpecData.kt scripts/core/src/test/kotlin/io/github/nakulov/standards/task/git/BranchNameSpecData.kt`
  - Правки под detekt `:core`: в `BranchNameSpec` — `shouldReturnTest(expected = "task/13-task-scripts")` и `shouldReturnTest(expected = "long/13-task-scripts")`; в `BranchNameSpecData` — `makeBadSlugMessage()` → `const val BAD_SLUG_MESSAGE`, `makeLongSlug()` → `const val LONG_SLUG` (вызовы в спеке заменить)
  - Удалить из `scripts/detekt-baseline-test.xml` записи `FunctionOnlyReturningConstant:BranchNameSpecData.kt:*` и `NamedLiteralArgument:BranchNameSpec.kt:*`
- [x] 4. Запустить `./gradlew :core:test --tests '*BranchNameSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :scripts:check` — `BUILD SUCCESSFUL`. Порог `:scripts` (97) упал из-за ухода покрытого класса — ⚠️ стоп: порог не снижается (KT-TEST-7), обсудить с пользователем
- [x] 6. Коммит

### Задача 9: Правило «не ветка задачи»
- Изменить: `main/rules/Rules.kt` — `findNotTaskBranchRefusal`
- Изменить: `test/rules/RulesSpec.kt`, `RulesSpecData.kt` — ветка задачи, чужая ветка, отсоединённый HEAD

- [x] 1. Падающий тест. В `RulesSpecData.kt` — константа под `FIRST_REFUSAL`:
```kotlin
const val PR_HINT = "task pr запускается из task/<N>-…"
```
и функции:
```kotlin
fun makeDevWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = DEV,
    )
}

fun makeDetachedWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = "",
    )
}
```
В `RulesSpec.kt` — в конец спеки:
```kotlin
    withGivens(
        nameFn = { case -> "текущая ветка: «${case.arg2.currentBranch}»" },
        case(
            arg1 = Decision.Refused(text = "dev — не ветка задачи: task pr запускается из task/<N>-…"),
            arg2 = makeDevWorkspace(),
        ),
        case(
            arg1 = Decision.Refused(text = "HEAD отсоединён — не ветка задачи: task pr запускается из task/<N>-…"),
            arg2 = makeDetachedWorkspace(),
        ),
        case(arg1 = null, arg2 = makeCleanWorkspace()),
    ) { expected, workspace ->
        shouldReturnTest(expected) {
            Rules.findNotTaskBranchRefusal(workspace, hint = PR_HINT)
        }
    }
```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — падает: `Unresolved reference: findNotTaskBranchRefusal`
- [x] 3. Минимальный код. В `Rules.kt` — импорт `io.github.nakulov.standards.task.git.BranchName`, константа над `UNCOMMITTED`:
```kotlin
private const val DETACHED = "HEAD отсоединён"
```
и функция в конец `Rules`:
```kotlin
    /** [hint] — откуда запускается команда, например «task pr запускается из task/<N>-…». */
    fun findNotTaskBranchRefusal(workspace: Workspace, hint: String): Decision.Refused? {
        if (BranchName.parse(workspace.currentBranch) != null) return null
        val shown = workspace.currentBranch.ifEmpty { DETACHED }
        return Decision.Refused(text = "$shown — не ветка задачи: $hint")
    }
```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] PR даёт правило «не ветка задачи» в форме `done`: ветка, чужая ветка, отсоединённый HEAD
- [x] Крайние случаи: пустое имя ветки — «HEAD отсоединён»
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам
- [x] Документация: `scripts/ARCHITECTURE.md` — пакет `fact/` (задача 7); других документов задача не меняет

## Открыто
- нет

## После завершения
- Ручная проверка: `task groomed`, `task start`, `task pr --ready`, `task done` на тестовой задаче — статусы и тексты как раньше (`Board` берёт статусы из `Status`).

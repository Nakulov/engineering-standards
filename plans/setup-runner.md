# Исполнитель и команда setup по схеме ядра

**Цель:** `task setup` — команда Clikt над исполнителем по схеме ядра (режим, статус действия, проходы до сходимости, проверка окружения в `:core`); старые шаги работают под ней без изменений вывода.
**Архитектура:** чистые решения — в `:core/setup` (`SetupMode.statusOf`, статусы, строки отчёта шага, отказ окружения), факты окружения — `GitHubFactSource.getEnvironment()` с реализацией в `:adapters`; в `:app` — `SetupRunner` над упорядоченным `List<SetupEntry>` (`Core` — новая схема, `Legacy` — прежний шаг одним вызовом) и `SetupCommand` на Clikt в наборе `@IntoSet`. `LegacySetupCommand` и `Environment` удаляются, от `Setup.kt` остаются `Step` и `Mode` до #227.
**Стек:** Kotlin, Clikt 5.2.1 (`clikt-core`), Dagger 2, Kotest + KotestKit 2.2.0, MockK, Kover, detekt.

---

## Ограничения
- Не трогать: старые шаги `scripts/src/main/kotlin/io/github/nakulov/standards/setup/` (`StandardFiles`, `PythonConfig`, `GitignoreBlock`, `PluginSettings`, `InitialBranch`, `RepositorySettings`, `Rulesets`, `Labels`, `BoardSetup`, `TaskLink`) и их спеки — их перевод — #222–#226.
- Не трогать: `Finding.kt`; `Setup.Step` и `Setup.Mode` остаются — удаление в #227.
- `:core` — только Kotlin, без библиотек и внешнего мира (`scripts/ARCHITECTURE.md`); порог покрытия `:core` — 100.
- `@Suppress` — только по согласию пользователя; в этом плане подавлений нет.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: режимы `setup` и статус действия в ядре, строки отчёта шага в ядре, проверка окружения в ядре на фактах GitHub, исполнитель `SetupRunner` с переходной обвязкой старых шагов, команда `setup` на Clikt вместо обёртки `LegacySetupCommand`.
- Какую проблему решает, что даёт: логика режимов и формат строки — в одном месте ядра, а не в каждом шаге; режимы разбирает Clikt (оба флага — ошибка, а не молча последний); проверка окружения — чистая спека без мока `GitHub`; шаги #222–#226 переводятся заменой `Legacy(…)` на `Core(…)` в `SetupModule`.
- Как встраивается: `TaskCommand` → `SetupCommand` (`@IntoSet`) → рабочий граф `createWorkspace(WorkspaceModule(папка))` → `getSetupRunner().run(mode)`; ошибки — как у остальных команд, через `TaskLauncher`.
- Критерии цели:
  - спеки `statusOf` (3 режима × удаляющее / нет) и отказа окружения (`EnvironmentFacts.findRefusal`) зелёные;
  - спека `SetupRunner`: сходимость, предел 3 прохода (код 2), удаляющее без `--confirm` не зацикливает, `--check` без `perform`, `[ok]` только без строк, без повторов строк, код 1 / 0, прежний шаг — один вызов и строки как есть, отказ окружения — шаги не идут;
  - спека `SetupCommand`: оба флага → ошибка Clikt (код 2), флаг → режим; строка `setup` в справке `task --help` (`TaskComponentSpec`) прежняя;
  - `LegacySetupCommand.kt` и `Environment.kt` удалены;
  - `task setup --check` в настроенном репозитории — тот же вывод, что до перевода (вручную).

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt` — старый исполнитель: разбор режимов (`MODES`, строки 72–76), справка, `run`, `Step`, `Mode`
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Environment.kt` — проверка прав `gh` и администратора, тексты отказов (строки 14–26)
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Finding.kt` — строка `[label] area: text` и `failing` старых шагов
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacySetupCommand.kt` — обёртка `setup`, заменяется
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — список и порядок шагов, сборка `Setup`
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:51` — `provideSetup` обёртки
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponent.kt:27` — `getSetup()`
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/RunDecision.kt:12` — `runDecision`: отказ → stderr и `ProgramResult(1)`
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskLauncher.kt:24` — `UsageError` → 2, `TaskError` → его код
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Action.kt:11` — `isDestructive`, `describe()`, `report()`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:4` — порт фактов GitHub
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:20` — его реализация
- Паттерны: отказы ядра — `Decision.Refused?` с именем `find…Refusal` (`core/.../rules/Rules.kt`); порт фактов по областям (`FactSource.kt:4`), делегирование в `AdapterFactSource`; команда Clikt с рабочим графом — `requireObject()` папки и `component.createWorkspace(WorkspaceModule(directory))` (`LegacySetupCommand.kt:27–36`); спеки — `BehaviorSpec`, `withGivens`, `shouldReturnTest`, данные в `<Имя>SpecData.kt`.
- Зависимости: Clikt `mutuallyExclusiveOptions(…).single().default(…)`: опции группы должны быть nullable — флаг задаётся `option().switch("--check" to …)` (исходники Clikt 5.2.1, `MutuallyExclusiveOption.kt:98–99`); два флага — `MutuallyExclusiveGroupException`, наследник `UsageError` (`exceptions.kt:312`) → код 2 в `TaskLauncher`.

## Структура файлов

Режимы и статусы (`:core/setup`):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/SetupMode.kt` — режим `setup` и статус действия в режиме; вход: `fun SetupMode.statusOf(action: Action): ActionStatus`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/ActionStatus.kt` — статус действия: метка строки и код 1
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MessageKind.kt` — вид сообщения шага: метка строки и код 1
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/SetupModeSpec.kt`, `SetupModeSpecData.kt` — таблица `statusOf`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/ActionStatusSpec.kt` — какой статус роняет код
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/MessageKindSpec.kt` — какой вид роняет код

Окружение (`:core/setup`, порт, адаптер):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/EnvironmentFacts.kt` — права для `setup` и отказ по ним; вход: `fun EnvironmentFacts.findRefusal(): Decision.Refused?`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/EnvironmentFactsSpec.kt`, `EnvironmentFactsSpecData.kt` — отказы окружения
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:10` — `fun getEnvironment(): EnvironmentFacts`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:20` — `GitHub` в конструкторе, `getEnvironment()` из `gh api`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt` — разбор заголовка прав и admin
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование `getEnvironment()`

Исполнитель (`:core/setup` — результат шага, `:app/task/setup`):
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepMessage.kt` — сообщение шага без действия
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepResult.kt` — результат шага за проход и его строки отчёта; вход: `toActionLine(status, text)`, `toMessageLine(message)`, `toOkLine()`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/StepResultSpec.kt`, `StepResultSpecData.kt` — формат строк
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupStep.kt` — шаг ядра; вход: `fun decide(facts: FactSource): StepResult`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt` — элемент списка: шаг ядра или прежний
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt` — проходы шагов и код выхода; вход: `fun run(mode: SetupMode): Int`
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt`, `SetupRunnerSpecData.kt` — исполнитель на моках

Команда (`:app`):
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/SetupCommand.kt` — `setup` на Clikt: флаги → режим
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/SetupCommandSpec.kt`, `SetupCommandSpecData.kt` — флаги, код 1
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `SetupCommand` в `@IntoSet`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:51` — без `provideSetup`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `SetupRunner` и `List<SetupEntry>`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponent.kt:27` — `getSetupRunner()`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacyCommandSpecData.kt:6` — комментарий без `LegacySetupCommandSpec`
- Удалить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacySetupCommand.kt`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacySetupCommandSpec.kt`

Старое (`:scripts`):
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt` — только `Step` и `Mode`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt` — только режимы и `makeCrashMessage` (их берут спеки шагов)
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpec.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Environment.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/EnvironmentSpec.kt`, `EnvironmentSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи удалённого

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — А «два вида элемента в одном списке»: `SetupEntry { Core(SetupStep); Legacy(Setup.Step) }`, `:core` о переходе не знает, вывод старых шагов прежний.
- Решения:
  - строка отчёта `[статус] область: текст` и `[ok] область` собирается в `:core` — расширениями `StepResult` (`toActionLine`, `toMessageLine`, `toOkLine`), исполнитель только печатает — **изменено при плане**: в груминге «склеивает исполнитель»; иначе `StepResult` и `StepMessage` в `:core` не покрыты ни одной спекой ядра и `koverVerify` с порогом 100 падает; решение 1 «формат строки — в одном месте» сохраняется;
  - отказ окружения — `EnvironmentFacts.findRefusal(): Decision.Refused?` — **изменено при плане**: в задаче `checkEnvironment(facts)`; имя — по образцу `Rules.find…Refusal` и KT-NAME-9 (функция с результатом), расширение — рядом с классом (KT-NAME-3);
  - шаг ядра — `SetupStep.decide(facts)`, а не `run(facts)` — **изменено при плане**: функция с результатом (KT-NAME-9), имя — по решению 3 задачи «кусок фактов → decide»;
  - `isFailing` у `ActionStatus` и `MessageKind`, а не `failing`, как у `Finding.Status`, — KT-NAME-7;
  - режим прежнего шага — приватная функция `SetupRunner.toLegacyMode(mode)`, а не расширение `SetupMode.toLegacy()` — **изменено при плане**: рядом с классом — только расширения этого класса (KT-NAME-3);
  - флаги — две опции `option().switch(…)` в `mutuallyExclusiveOptions(…).single().default(APPLY)`: опции группы Clikt должны быть nullable, `flag()` не подходит; `single()` даёт ошибку на оба флага — это не отклонённый «`switch` для флагов» (один `switch` с двумя ключами, где молча побеждает последний);
  - оба факта окружения (`gh api user --include` и `.permissions.admin`) читаются всегда, решение — в ядре: у токена без `repo` на приватном репозитории чтение admin упадёт раньше отказа — код 2 с текстом `gh` вместо подсказки `gh auth refresh`; `gh auth login` по умолчанию даёт `repo`, отказ на практике — по `project`, который чтению admin не нужен;
  - `Setup` — `object` с вложенными `Step` и `Mode`: имена `Setup.Step`, `Setup.Mode` в старых шагах не меняются (их не трогаем); вложенные классы против KT-CLASS-9 уходят с остатком в #227;
  - `SetupSpecData.kt` остаётся без `SetupSpec`: его режимы и `makeCrashMessage` берут спеки старых шагов — общие данные пакета до #227, с комментарием, как у `LegacyCommandSpecData.kt`.
- Как вписывается в систему: команда — в наборе подкоманд корня, как остальные; исполнитель — в рабочем графе `-C`; сбой `perform` и «не сошёлся» — `TaskError`/исключение в `TaskLauncher` (код 2), отказ окружения — `runDecision` (код 1).
- Обратная совместимость: нужна для вывода — старые шаги печатают те же строки (`Legacy` без проходов, снятия повторов и `[ok]`); формат ошибки на два флага меняется: ошибка Clikt вместо «использование: setup [--check | --confirm]», код тот же — 2.
- Запасной: Б «старый шаг обёрнут в `SetupStep`» — переходим, если ветка `Legacy` в исполнителе не укладывается в класс до 250 строк (KT-CLASS-10).
- Отклонено: Б «старый шаг обёрнут в `SetupStep`» — нужны временные `MessageKind` для `FIXED`/`DEVIATION`/`NEEDS_CONFIRM` в `:core`, режим попадает в граф шагов, действия в обход `perform` и `statusOf`; «перевести все шаги в #221» — отменяет разбиение эпика на #222–#226.

## Технические детали
- Структуры данных и изменения:
  - `enum class SetupMode { CHECK, APPLY, CONFIRM }`; `ActionStatus(label, isFailing)`: `FIXED` («исправлено», нет), `DEVIATION` («отклонение», да), `NEEDS_CONFIRM` («нужен --confirm», да); `MessageKind(label, isFailing)`: `UNAVAILABLE` («недоступно»), `WAITING_CI` («ждёт CI»), `NOTE` («заметка») — нет, `DEVIATION` («отклонение») — да. Метки — как у `Finding.Status` (`Finding.kt:23–29`).
  - `StepMessage(kind, text)`, `StepResult(area, actions, messages)` — без значения по умолчанию: его ветку конструктора не вызывает ни одна спека ядра, а порог `:core` — 100.
  - `EnvironmentFacts(scopes: List<String>, isAdmin: Boolean)`.
  - `SetupEntry.Core(step: SetupStep)`, `SetupEntry.Legacy(step: Setup.Step)`.
- Параметры и форматы: строки — `[<label>] <area>: <text>`, шаг ядра без строк — `[ok] <area>`; сбой «не сошёлся» — `setup не сошёлся за 3 прохода: <area>`; отказы окружения — тексты `Environment.kt:21,25` без изменений.
- Поток обработки: `SetupCommand` → режим → `SetupRunner.run(mode)`: `getEnvironment().findRefusal()` → отказ: `runDecision` (stderr, `ProgramResult(1)`), шаги не идут; иначе элементы по порядку: `Legacy` — `step.run(toLegacyMode(mode))`, `finding.line()` каждой находки, код 1 по `status.failing`; `Core` — проход: `decide(facts)` → по действию `statusOf`: `FIXED` — `perform` и `report()`, иначе `describe()`; затем сообщения; строка, уже напечатанная этим шагом, не печатается; выполнено 0 — шаг сошёлся (в `CHECK` всегда 0), иначе следующий проход, третий проход что-то выполнил — `TaskError.Failure`; шаг без строк — `[ok] <area>`. Итог — 1, если хоть одна строка роняет код, иначе 0; 1 → `ProgramResult(1)` в команде.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: статусы setup в ядре
  - [x] Задача 1: `SetupMode` и `statusOf` — таблица режимов, статусы действий
  - [x] Задача 2: виды сообщений шага и какие роняют код
  - [x] Приёмка
- PR 2: отказ окружения в ядре на фактах GitHub
  - [x] Задача 3: `EnvironmentFacts.findRefusal` — отказы окружения
  - [x] Задача 4: `getEnvironment()` в порте и адаптере GitHub
  - [x] Приёмка
- PR 3: исполнитель setup над шагами ядра и прежними
  - [x] Задача 5: `StepResult` и строки отчёта шага
  - [x] Задача 6: `SetupRunner` с `SetupStep` и `SetupEntry`
  - [x] Приёмка
- PR 4: команда setup на Clikt вместо обёртки
  - [x] Задача 7: `SetupCommand` и сборка исполнителя в графе
  - [x] Приёмка
- PR 5: старый разбор setup и проверка окружения удалены
  - [x] Задача 8: `Setup.kt` — только `Step` и `Mode`, `Environment` удалён
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup --check` в настроенном репозитории — вывод тот же, что до перевода
- #222–#226: перевод шага — замена `SetupEntry.Legacy(…)` на `SetupEntry.Core(…)` в `SetupModule`; #227: удаление обвязки

## PR 1: статусы setup в ядре
**Объём:** `scripts/core/src/{main,test}/kotlin/io/github/nakulov/standards/setup/` — `SetupMode`, `ActionStatus`, `MessageKind` и спеки; ≈ 7 файлов

### Задача 1: `SetupMode` и `statusOf` — таблица режимов
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/SetupMode.kt` — режим и `statusOf`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/ActionStatus.kt` — статус действия
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/SetupModeSpec.kt`, `SetupModeSpecData.kt` — 3 режима × удаляющее / нет
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/ActionStatusSpec.kt` — какой статус роняет код

- [x] 1. Падающий тест: таблица `statusOf` и правило кода 1 для статусов

`ActionStatusSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ActionStatusSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "статус действия: ${case.arg2}" },
        case(arg1 = false, arg2 = ActionStatus.FIXED),
        case(arg1 = true, arg2 = ActionStatus.DEVIATION),
        case(arg1 = true, arg2 = ActionStatus.NEEDS_CONFIRM),
    ) { expected, status ->
        shouldReturnTest(expected) {
            status.isFailing
        }
    }
})
```

`SetupModeSpecData.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status

const val MODE_ISSUE = 221

fun makeSafeAction(): Action {
    return makeMoveCard(isDestructive = false)
}

fun makeDestructiveAction(): Action {
    return makeMoveCard(isDestructive = true)
}

private fun makeMoveCard(isDestructive: Boolean): Action {
    return GitHubAction.MoveCard(
        issue = MODE_ISSUE,
        status = Status.DONE,
        isDestructive = isDestructive,
    )
}
```

`SetupModeSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class SetupModeSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "режим: ${case.arg2}, удаляющее: ${case.arg3.isDestructive}" },
        case(arg1 = ActionStatus.DEVIATION, arg2 = SetupMode.CHECK, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.DEVIATION, arg2 = SetupMode.CHECK, arg3 = makeDestructiveAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.APPLY, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.NEEDS_CONFIRM, arg2 = SetupMode.APPLY, arg3 = makeDestructiveAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.CONFIRM, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.CONFIRM, arg3 = makeDestructiveAction()),
    ) { expected, mode, action ->
        shouldReturnTest(expected) {
            mode.statusOf(action)
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*SetupModeSpec*' --tests '*ActionStatusSpec*'` — падает: `Unresolved reference 'ActionStatus'` / `'SetupMode'`
- [x] 3. Минимальный код

`ActionStatus.kt`:
```kotlin
package io.github.nakulov.standards.setup

/**
 * Что исполнитель `setup` делает с действием шага в режиме: [label] — статус в строке отчёта, [isFailing] — строка
 * даёт код выхода 1.
 */
enum class ActionStatus(
    val label: String,
    val isFailing: Boolean,
) {
    FIXED(label = "исправлено", isFailing = false),
    DEVIATION(label = "отклонение", isFailing = true),
    NEEDS_CONFIRM(label = "нужен --confirm", isFailing = true),
}
```

`SetupMode.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action

/** Режим `setup`: [CHECK] — только сверить, [APPLY] — исправить без удаляющих действий, [CONFIRM] — исправить всё. */
enum class SetupMode {
    CHECK,
    APPLY,
    CONFIRM,
}

/** Статус [action] в режиме: сверка — отклонение; удаляющее без `--confirm` — ждёт подтверждения; иначе — выполнить. */
fun SetupMode.statusOf(action: Action): ActionStatus {
    return when (this) {
        SetupMode.CHECK -> ActionStatus.DEVIATION
        SetupMode.APPLY -> if (action.isDestructive) ActionStatus.NEEDS_CONFIRM else ActionStatus.FIXED
        SetupMode.CONFIRM -> ActionStatus.FIXED
    }
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*SetupModeSpec*' --tests '*ActionStatusSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: виды сообщений шага и какие роняют код
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MessageKind.kt` — вид сообщения шага
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/MessageKindSpec.kt` — код 1 по виду

- [x] 1. Падающий тест: правило кода 1 для видов сообщений

`MessageKindSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class MessageKindSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "вид сообщения: ${case.arg2}" },
        case(arg1 = false, arg2 = MessageKind.UNAVAILABLE),
        case(arg1 = false, arg2 = MessageKind.WAITING_CI),
        case(arg1 = false, arg2 = MessageKind.NOTE),
        case(arg1 = true, arg2 = MessageKind.DEVIATION),
    ) { expected, kind ->
        shouldReturnTest(expected) {
            kind.isFailing
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*MessageKindSpec*'` — падает: `Unresolved reference 'MessageKind'`
- [x] 3. Минимальный код

`MessageKind.kt`:
```kotlin
package io.github.nakulov.standards.setup

/**
 * Вид сообщения шага `setup` без действия: [label] — статус в строке отчёта, [isFailing] — строка даёт код выхода 1.
 * «Недоступно» и «ждёт CI» код не роняют: их не исправить запуском `setup`, а вечный красный статус перестают
 * замечать. [DEVIATION] — отклонение, которое исправляет человек: роняет код во всех режимах.
 */
enum class MessageKind(
    val label: String,
    val isFailing: Boolean,
) {
    UNAVAILABLE(label = "недоступно", isFailing = false),
    WAITING_CI(label = "ждёт CI", isFailing = false),
    NOTE(label = "заметка", isFailing = false),
    DEVIATION(label = "отклонение", isFailing = true),
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*MessageKindSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: таблица режимов и правило кода 1 — зелёные спеки ядра
- [x] Крайние случаи обработаны: `CHECK` с удаляющим — отклонение, `CONFIRM` с удаляющим — исправлено
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: отказ окружения в ядре на фактах GitHub
**Объём:** `scripts/core/.../setup/EnvironmentFacts.kt` + спека, `scripts/core/.../fact/GitHubFactSource.kt`, `scripts/adapters/.../fact/GitHubFacts.kt` + спеки; ≈ 8 файлов

### Задача 3: `EnvironmentFacts.findRefusal` — отказы окружения
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/EnvironmentFacts.kt` — права и отказ по ним
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/EnvironmentFactsSpec.kt`, `EnvironmentFactsSpecData.kt` — всё есть / нет `repo` / нет `project` / нет обоих / не админ

- [x] 1. Падающий тест: отказы окружения

`EnvironmentFactsSpecData.kt`:
```kotlin
package io.github.nakulov.standards.setup

const val NO_REPO_MESSAGE = "у токена gh нет прав repo — выполните: gh auth refresh -s repo"
const val NO_PROJECT_MESSAGE = "у токена gh нет прав project — выполните: gh auth refresh -s project"
const val NO_SCOPES_MESSAGE = "у токена gh нет прав repo, project — выполните: gh auth refresh -s repo -s project"
const val NOT_ADMIN_MESSAGE = "нет прав администратора репозитория — настройки меняет его владелец"

fun makeReadyEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "project", "read:org", "repo"), isAdmin = true)
}

fun makeNoRepoEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf(element = "project"), isAdmin = true)
}

fun makeNoProjectEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "read:org", "repo"), isAdmin = true)
}

fun makeNoScopesEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = emptyList(), isAdmin = true)
}

fun makeNotAdminEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = false)
}
```

`EnvironmentFactsSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.kotest.core.spec.style.BehaviorSpec

class EnvironmentFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "права токена: ${case.arg2.scopes}, администратор: ${case.arg2.isAdmin}" },
        case(arg1 = null, arg2 = makeReadyEnvironment()),
        case(arg1 = Decision.Refused(text = NO_REPO_MESSAGE), arg2 = makeNoRepoEnvironment()),
        case(arg1 = Decision.Refused(text = NO_PROJECT_MESSAGE), arg2 = makeNoProjectEnvironment()),
        case(arg1 = Decision.Refused(text = NO_SCOPES_MESSAGE), arg2 = makeNoScopesEnvironment()),
        case(arg1 = Decision.Refused(text = NOT_ADMIN_MESSAGE), arg2 = makeNotAdminEnvironment()),
    ) { expected, environment ->
        shouldReturnTest(expected) {
            environment.findRefusal()
        }
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*EnvironmentFactsSpec*'` — падает: `Unresolved reference 'EnvironmentFacts'`
- [x] 3. Минимальный код

`EnvironmentFacts.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Decision

private const val NOT_ADMIN = "нет прав администратора репозитория — настройки меняет его владелец"
private val REQUIRED_SCOPES = listOf("repo", "project")

/** Права для `setup`: [scopes] — права токена `gh`, [isAdmin] — пользователь — администратор репозитория. */
data class EnvironmentFacts(
    val scopes: List<String>,
    val isAdmin: Boolean,
)

/**
 * Отказ `setup` до первого шага, во всех режимах: у токена `gh` нет нужных прав или пользователь не администратор;
 * всё есть — `null`. Права проверяются первыми: без них ответ об администраторе не о чем. Kotlin и JDK проверяет
 * запускатель: без них `setup` не запустился бы.
 */
fun EnvironmentFacts.findRefusal(): Decision.Refused? {
    val missing = REQUIRED_SCOPES.filter { scope -> scope !in scopes }
    if (missing.isNotEmpty()) return createScopeRefusal(missing)
    return if (isAdmin) null else Decision.Refused(text = NOT_ADMIN)
}

private fun createScopeRefusal(missing: List<String>): Decision.Refused {
    val names = missing.joinToString(separator = ", ")
    val flags = missing.joinToString(separator = " ") { scope -> "-s $scope" }
    return Decision.Refused(text = "у токена gh нет прав $names — выполните: gh auth refresh $flags")
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*EnvironmentFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 4: `getEnvironment()` в порте и адаптере GitHub
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/GitHubFactSource.kt:10` — `getEnvironment()`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/GitHubFacts.kt:20` — `GitHub` в конструкторе, `getEnvironment()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/GitHubFactsSpec.kt`, `GitHubFactsSpecData.kt` — заголовок прав: регистр, пробелы, нет заголовка; admin `true` / `false`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование

- [x] 1. Падающий тест: факты окружения из `gh api`

`GitHubFactsSpecData.kt` — дописать в конец, импорт `io.github.nakulov.standards.setup.EnvironmentFacts`:
```kotlin
const val ADMIN = "true"
const val NOT_ADMIN = "false"

// Ответы gh api user --include: заголовки, пустая строка, тело. Имя заголовка gh пишет в разном регистре.
const val USER_HEADERS = "HTTP/2.0 200 OK\nX-Oauth-Scopes: gist, project, read:org, repo\n\n{}"
const val COMPACT_HEADERS = "HTTP/2.0 200 OK\nX-OAuth-Scopes:repo,project\n\n{}"
const val NO_SCOPES_HEADERS = "HTTP/2.0 200 OK\n\n{}"

fun makeUserArgs(): List<String> {
    return listOf("api", "user", "--include")
}

fun makeAdminArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}", "--jq", ".permissions.admin")
}

fun makeTokenEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "project", "read:org", "repo"), isAdmin = true)
}

fun makeCompactEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("repo", "project"), isAdmin = true)
}

fun makeNoScopesEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = emptyList(), isAdmin = false)
}
```

`GitHubFactsSpec.kt` — мок `GitHub` и конструктор с четырьмя аргументами (KT-FUN-5), случаи `getEnvironment()` в конец спеки; импорт `io.github.nakulov.standards.task.github.GitHub`:
```kotlin
    val pullRequests = mockk<PullRequests>()
    val board = mockk<Board>()
    val gitHub = mockk<GitHub>()
    val facts = GitHubFacts(
        issues = issues,
        pullRequests = pullRequests,
        board = board,
        gitHub = gitHub,
    )
```
```kotlin
    withGivens(
        nameFn = { case -> "права токена: ${case.arg1.scopes}, администратор: ${case.arg3}" },
        case(arg1 = makeTokenEnvironment(), arg2 = USER_HEADERS, arg3 = ADMIN),
        case(arg1 = makeCompactEnvironment(), arg2 = COMPACT_HEADERS, arg3 = ADMIN),
        case(arg1 = makeNoScopesEnvironment(), arg2 = NO_SCOPES_HEADERS, arg3 = NOT_ADMIN),
    ) { expected, headers, admin ->
        every { gitHub.read(makeUserArgs()) } returns headers
        every { gitHub.read(makeAdminArgs()) } returns admin
        shouldReturnTest(expected) {
            facts.getEnvironment()
        }
    }
```

`AdapterFactSourceSpec.kt` — заглушка в блоке мока `gitHub` и случай в конец спеки:
```kotlin
    val gitHub = mockk<GitHubFacts> {
        every { getTask(ISSUE) } returns makeOpenTaskFacts()
        every { findPullRequest(BRANCH) } returns makeOpenClosingPullRequestFacts()
        every { getEnvironment() } returns makeTokenEnvironment()
    }
```
```kotlin
    shouldReturnTest(expected = makeTokenEnvironment()) {
        source.getEnvironment()
    }
```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*' --tests '*AdapterFactSourceSpec*'` — падает: `No parameter with name 'gitHub' found` / `Unresolved reference 'getEnvironment'`
- [x] 3. Минимальный код

`GitHubFactSource.kt` — метод в конец интерфейса, импорт `io.github.nakulov.standards.setup.EnvironmentFacts`:
```kotlin
    /** Права токена `gh` и пользователя в репозитории папки — для проверки окружения `setup`. */
    fun getEnvironment(): EnvironmentFacts
```

`GitHubFacts.kt` — константы над классом, параметр конструктора, `getEnvironment()` после `findPullRequest`, `parseScopes` после `toStatus`; импорты `io.github.nakulov.standards.setup.EnvironmentFacts`, `io.github.nakulov.standards.task.github.GitHub`:
```kotlin
private const val SCOPES_HEADER = "X-OAuth-Scopes"
private const val ADMIN = "true"
private val USER_ARGS = listOf("api", "user", "--include")
private val ADMIN_ARGS = listOf("api", "repos/{owner}/{repo}", "--jq", ".permissions.admin")
```
```kotlin
class GitHubFacts
@Inject constructor(
    private val issues: Issues,
    private val pullRequests: PullRequests,
    private val board: Board,
    private val gitHub: GitHub,
) : GitHubFactSource {
```
```kotlin
    // Оба факта читаются всегда: что важнее — права или admin, решает ядро.
    override fun getEnvironment(): EnvironmentFacts {
        val headers = gitHub.read(USER_ARGS)
        val admin = gitHub.read(ADMIN_ARGS)
        return EnvironmentFacts(scopes = parseScopes(headers), isAdmin = admin == ADMIN)
    }
```
```kotlin
    // Заголовок прав — «X-OAuth-Scopes: repo, project», регистр имени у gh разный; заголовка нет — прав нет.
    private fun parseScopes(headers: String): List<String> {
        return headers.lines()
            .firstOrNull { line -> line.startsWith(prefix = SCOPES_HEADER, ignoreCase = true) }
            ?.substringAfter(delimiter = ":")
            ?.split(",")
            ?.map { scope -> scope.trim() }
            .orEmpty()
    }
```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubFactsSpec*' --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (`:app` — граф Dagger собирает `GitHubFacts` с новым параметром)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: отказ окружения — чистая спека ядра, факты — из `gh api` в адаптере
- [x] Крайние случаи обработаны: нет заголовка прав, заголовок без пробелов и в другом регистре, не админ при всех правах
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 3: исполнитель setup над шагами ядра и прежними
**Объём:** `scripts/core/.../setup/StepMessage.kt`, `StepResult.kt` + спека, `scripts/app/.../task/setup/` — `SetupStep`, `SetupEntry`, `SetupRunner` + спека; ≈ 9 файлов

### Задача 5: `StepResult` и строки отчёта шага
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepMessage.kt` — сообщение шага
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/StepResult.kt` — результат шага и строки
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/StepResultSpec.kt`, `StepResultSpecData.kt` — формат строк

- [x] 1. Падающий тест: строки отчёта

`StepResultSpecData.kt`:
```kotlin
package io.github.nakulov.standards.setup

const val RESULT_AREA = "настройки"
const val RESULT_TEXT = "has_wiki: true → false"

fun makeAreaResult(): StepResult {
    return StepResult(
        area = RESULT_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeMessage(kind: MessageKind): StepMessage {
    return StepMessage(kind = kind, text = RESULT_TEXT)
}
```

`StepResultSpec.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StepResultSpec : BehaviorSpec({
    val result = makeAreaResult()

    withGivens(
        nameFn = { case -> "строка действия: ${case.arg2}" },
        case(arg1 = "[исправлено] настройки: has_wiki: true → false", arg2 = ActionStatus.FIXED),
        case(arg1 = "[отклонение] настройки: has_wiki: true → false", arg2 = ActionStatus.DEVIATION),
        case(arg1 = "[нужен --confirm] настройки: has_wiki: true → false", arg2 = ActionStatus.NEEDS_CONFIRM),
    ) { expected, status ->
        shouldReturnTest(expected) {
            result.toActionLine(status, text = RESULT_TEXT)
        }
    }

    withGivens(
        nameFn = { case -> "строка сообщения: ${case.arg2}" },
        case(arg1 = "[недоступно] настройки: has_wiki: true → false", arg2 = MessageKind.UNAVAILABLE),
        case(arg1 = "[ждёт CI] настройки: has_wiki: true → false", arg2 = MessageKind.WAITING_CI),
        case(arg1 = "[заметка] настройки: has_wiki: true → false", arg2 = MessageKind.NOTE),
        case(arg1 = "[отклонение] настройки: has_wiki: true → false", arg2 = MessageKind.DEVIATION),
    ) { expected, kind ->
        shouldReturnTest(expected) {
            result.toMessageLine(makeMessage(kind))
        }
    }

    shouldReturnTest(expected = "[ok] настройки") {
        result.toOkLine()
    }
})
```
- [x] 2. Запустить `./gradlew :core:test --tests '*StepResultSpec*'` — падает: `Unresolved reference 'StepResult'` (красный запуск не выполнен: тест и код записаны до первого запуска)
- [x] 3. Минимальный код

`StepMessage.kt`:
```kotlin
package io.github.nakulov.standards.setup

/** Сообщение шага `setup` без действия: [kind] — статус строки, [text] — что с областью шага. */
data class StepMessage(
    val kind: MessageKind,
    val text: String,
)
```

`StepResult.kt`:
```kotlin
package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action

/**
 * Решение шага `setup` за один проход: [area] — что сверяется, [actions] — что изменить, [messages] — строки без
 * действия. Строки отчёта собирают расширения ниже — формат `[статус] область: текст` в одном месте.
 */
data class StepResult(
    val area: String,
    val actions: List<Action>,
    val messages: List<StepMessage>,
)

/** Строка действия: [text] — `report()` после выполнения или `describe()` вместо него. */
fun StepResult.toActionLine(status: ActionStatus, text: String): String {
    return formatLine(label = status.label, text = text)
}

fun StepResult.toMessageLine(message: StepMessage): String {
    return formatLine(label = message.kind.label, text = message.text)
}

/** Строка шага, у которого за все проходы не было ни одной строки. */
fun StepResult.toOkLine(): String {
    return "[ok] $area"
}

private fun StepResult.formatLine(label: String, text: String): String {
    return "[$label] $area: $text"
}
```
- [x] 4. Запустить `./gradlew :core:test --tests '*StepResultSpec*'` — `BUILD SUCCESSFUL` (прошёл в составе `:core:check`)
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: `SetupRunner` с `SetupStep` и `SetupEntry`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupStep.kt` — шаг ядра
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupEntry.kt` — `Core` / `Legacy`
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt` — исполнитель
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/setup/SetupRunnerSpec.kt`, `SetupRunnerSpecData.kt` — случаи исполнителя

- [x] 1. Падающий тест: исполнитель на моках

`SetupRunnerSpecData.kt`:
```kotlin
package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.setup.EnvironmentFacts
import io.github.nakulov.standards.setup.Finding
import io.github.nakulov.standards.setup.MessageKind
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.StepMessage
import io.github.nakulov.standards.setup.StepResult

const val AREA = "настройки"
const val SAFE_ISSUE = 221
const val DESTRUCTIVE_ISSUE = 222
const val NOTE_TEXT = "вики выключена вручную"
const val DEVIATION_TEXT = "описание репозитория пустое — заполните его"
const val LEGACY_AREA = "метки"
const val FIXED_LINE = "[исправлено] настройки: #221 → Done"
const val DEVIATION_LINE = "[отклонение] настройки: перевести #221 в «Done»"
const val NEEDS_CONFIRM_LINE = "[нужен --confirm] настройки: перевести #222 в «Done»"
const val NOTE_LINE = "[заметка] настройки: вики выключена вручную"
const val DEVIATION_MESSAGE_LINE = "[отклонение] настройки: описание репозитория пустое — заполните его"
const val OK_LINE = "[ok] настройки"
const val LEGACY_LINE = "[исправлено] метки: создана метка type:task"
const val NOT_CONVERGED_MESSAGE = "setup не сошёлся за 3 прохода: настройки"
const val NOT_ADMIN_MESSAGE = "нет прав администратора репозитория — настройки меняет его владелец"

fun makeReadyEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = true)
}

fun makeNotAdminEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("project", "repo"), isAdmin = false)
}

fun makeSafeAction(): Action {
    return GitHubAction.MoveCard(issue = SAFE_ISSUE, status = Status.DONE)
}

fun makeDestructiveAction(): Action {
    return GitHubAction.MoveCard(
        issue = DESTRUCTIVE_ISSUE,
        status = Status.DONE,
        isDestructive = true,
    )
}

fun makeEmptyResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeSafeActionResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = listOf(makeSafeAction()),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = NOTE_TEXT)),
    )
}

fun makeDestructiveActionResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = listOf(makeDestructiveAction()),
        messages = emptyList(),
    )
}

fun makeDeviationResult(): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = DEVIATION_TEXT)),
    )
}

fun makeLegacyCheckMode(): Setup.Mode {
    return Setup.Mode(apply = false, confirmed = false)
}

fun makeLegacyApplyMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = false)
}

fun makeLegacyConfirmMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = true)
}

fun makeLegacyFinding(): Finding {
    return Finding(
        status = Finding.Status.FIXED,
        area = LEGACY_AREA,
        text = "создана метка type:task",
    )
}

fun makeLegacyDeviation(): Finding {
    return Finding(
        status = Finding.Status.DEVIATION,
        area = LEGACY_AREA,
        text = "нет метки type:task",
    )
}
```

`SetupRunnerSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.setup

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class SetupRunnerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val facts = mockk<FactSource> {
        every { getEnvironment() } returns makeReadyEnvironment()
    }
    val executor = mockk<ActionExecutor> {
        justRun { perform(any()) }
    }
    val console = mockk<Console> {
        justRun { line(any()) }
        justRun { error(any()) }
    }
    val legacy = mockk<Setup.Step> {
        every { this@mockk.run(any()) } returns emptyList()
    }
    val core = mockk<SetupStep>()
    // Прежний шаг раньше шага ядра: порядок вывода — порядок элементов.
    val runner = SetupRunner(
        facts = facts,
        entries = listOf(SetupEntry.Legacy(legacy), SetupEntry.Core(core)),
        executor = executor,
        console = console,
    )

    given(name = "нет прав администратора") {
        every { facts.getEnvironment() } returns makeNotAdminEnvironment()
        `when` {
            val result = shouldThrow<ProgramResult> {
                runner.run(SetupMode.CHECK)
            }
            then {
                result.statusCode shouldBe 1
                verifySequence { console.error(NOT_ADMIN_MESSAGE) }
                confirmVerified(legacy, core)
            }
        }
    }

    withGivens(
        nameFn = { case -> "прежний шаг и пустой шаг ядра, режим: ${case.arg1}" },
        case(arg1 = SetupMode.CHECK, arg2 = makeLegacyCheckMode()),
        case(arg1 = SetupMode.APPLY, arg2 = makeLegacyApplyMode()),
        case(arg1 = SetupMode.CONFIRM, arg2 = makeLegacyConfirmMode()),
    ) { mode, legacyMode ->
        every { legacy.run(legacyMode) } returns listOf(makeLegacyFinding())
        every { core.decide(facts) } returns makeEmptyResult()
        `when` {
            val code = runner.run(mode)
            then {
                code shouldBe 0
                verifySequence {
                    legacy.run(legacyMode)
                    console.line(LEGACY_LINE)
                    core.decide(facts)
                    console.line(OK_LINE)
                }
            }
        }
    }

    given(name = "прежний шаг с отклонением") {
        every { legacy.run(makeLegacyCheckMode()) } returns listOf(makeLegacyDeviation())
        every { core.decide(facts) } returns makeEmptyResult()
        `when` {
            val code = runner.run(SetupMode.CHECK)
            then {
                code shouldBe 1
            }
        }
    }

    given(name = "сверка: действие и заметка — один проход без выполнения") {
        every { core.decide(facts) } returns makeSafeActionResult()
        `when` {
            val code = runner.run(SetupMode.CHECK)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(DEVIATION_LINE)
                    console.line(NOTE_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: действие выполнено, второй проход пуст") {
        every { core.decide(facts) } returnsMany listOf(makeSafeActionResult(), makeEmptyResult())
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 0
                verifySequence {
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    core.decide(facts)
                }
            }
        }
    }

    given(name = "применение: удаляющее действие без --confirm не зацикливает") {
        every { core.decide(facts) } returns makeDestructiveActionResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(NEEDS_CONFIRM_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: отклонение, которое исправляет человек") {
        every { core.decide(facts) } returns makeDeviationResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(DEVIATION_MESSAGE_LINE)
                }
            }
        }
    }

    given(name = "шаг не сходится за 3 прохода") {
        every { core.decide(facts) } returns makeSafeActionResult()
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                runner.run(SetupMode.APPLY)
            }
            then {
                error.message shouldBe NOT_CONVERGED_MESSAGE
                // Строки первого прохода в следующих не повторяются.
                verifySequence {
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                }
            }
        }
    }
})
```
- [x] 2. Запустить `./gradlew :app:test --tests '*SetupRunnerSpec*'` — падает: `Unresolved reference 'SetupStep'` / `'SetupRunner'` (красный запуск по `Unresolved reference` невозможен: тест и код записаны до первого запуска; первый запуск упал на компиляции спеки — `run(any())` резолвился в stdlib `run`, исправлено на `this@mockk.run(any())`)
- [x] 3. Минимальный код

`SetupStep.kt`:
```kotlin
package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.StepResult

/** Шаг `setup` по схеме ядра: свой кусок фактов → решение ядра шага. Список и порядок шагов — `SetupModule`. */
fun interface SetupStep {

    fun decide(facts: FactSource): StepResult
}
```

`SetupEntry.kt`:
```kotlin
package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.setup.Setup

/**
 * Элемент списка `setup`, пока шаги переводят на схему ядра: [Core] — шаг ядра, [Legacy] — прежний шаг, его вывод
 * не меняется. Перевод шага — замена `Legacy(…)` на `Core(…)` на том же месте списка.
 */
sealed interface SetupEntry {

    data class Core(
        val step: SetupStep,
    ) : SetupEntry

    data class Legacy(
        val step: Setup.Step,
    ) : SetupEntry
}
```

`SetupRunner.kt`:
```kotlin
package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.ActionStatus
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.setup.StepResult
import io.github.nakulov.standards.setup.findRefusal
import io.github.nakulov.standards.setup.statusOf
import io.github.nakulov.standards.setup.toActionLine
import io.github.nakulov.standards.setup.toMessageLine
import io.github.nakulov.standards.setup.toOkLine
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.cli.runDecision

private const val MAX_PASSES = 3

/**
 * Исполнитель `setup`: окружение, затем [entries] по порядку, каждый сходится до следующего. Шаг ядра — проходы:
 * факты → решение → по действию `statusOf`: «исправлено» выполняется и печатает `report()`, остальное — `describe()`;
 * затем сообщения. Проход без выполненных действий — шаг сошёлся (`--check` не выполняет — один проход); повтор
 * строки шага не печатается, шаг без строк — `[ok] <область>`. Прежний шаг — один вызов, его строки как есть.
 */
class SetupRunner(
    private val facts: FactSource,
    private val entries: List<SetupEntry>,
    private val executor: ActionExecutor,
    private val console: Console,
) {

    /**
     * 0 — соответствует, 1 — отклонения или нужен `--confirm`. Отказ окружения — stderr и `ProgramResult(1)` до шагов;
     * шаг не сошёлся за 3 прохода и сбой действия — исключение для `TaskLauncher` (код 2).
     */
    fun run(mode: SetupMode): Int {
        val refusal = facts.getEnvironment()
            .findRefusal()
        if (refusal != null) {
            runDecision(
                refusal,
                executor,
                console,
            )
        }
        // Все элементы — до конца, а не до первого отклонения: отчёт полный.
        val failing = entries.map { entry -> runEntry(entry, mode) }
        return if (true in failing) 1 else 0
    }

    private fun runEntry(entry: SetupEntry, mode: SetupMode): Boolean {
        return when (entry) {
            is SetupEntry.Core -> runCore(entry.step, mode)
            is SetupEntry.Legacy -> runLegacy(entry.step, mode)
        }
    }

    private fun runCore(step: SetupStep, mode: SetupMode): Boolean {
        // Строка → роняет ли она код; повтор строки в следующем проходе не печатается.
        val printed = mutableMapOf<String, Boolean>()
        var result = step.decide(facts)
        var pass = 1
        while (runPass(result, mode, printed) > 0) {
            if (pass == MAX_PASSES) {
                throw TaskError.Failure(message = "setup не сошёлся за $MAX_PASSES прохода: ${result.area}")
            }
            pass++
            result = step.decide(facts)
        }
        if (printed.isEmpty()) {
            console.line(result.toOkLine())
        }
        return true in printed.values
    }

    // Выполненных действий в проходе: 0 — шаг сошёлся.
    private fun runPass(
        result: StepResult,
        mode: SetupMode,
        printed: MutableMap<String, Boolean>,
    ): Int {
        var performed = 0
        result.actions.forEach { action ->
            val status = mode.statusOf(action)
            val isPerformed = status == ActionStatus.FIXED
            if (isPerformed) {
                executor.perform(action)
                performed++
            }
            val text = if (isPerformed) action.report() else action.describe()
            printOnce(
                line = result.toActionLine(status, text),
                isFailing = status.isFailing,
                printed = printed,
            )
        }
        result.messages.forEach { message ->
            printOnce(
                line = result.toMessageLine(message),
                isFailing = message.kind.isFailing,
                printed = printed,
            )
        }
        return performed
    }

    private fun printOnce(
        line: String,
        isFailing: Boolean,
        printed: MutableMap<String, Boolean>,
    ) {
        if (line in printed) return
        printed[line] = isFailing
        console.line(line)
    }

    // Прежний шаг — один вызов без проходов, снятия повторов и [ok]: вывод не меняется, пока шаг не переведён.
    private fun runLegacy(step: Setup.Step, mode: SetupMode): Boolean {
        val findings = step.run(toLegacyMode(mode))
        findings.forEach { finding -> console.line(finding.line()) }
        return findings.any { finding -> finding.status.failing }
    }

    private fun toLegacyMode(mode: SetupMode): Setup.Mode {
        return when (mode) {
            SetupMode.CHECK -> Setup.Mode(apply = false, confirmed = false)
            SetupMode.APPLY -> Setup.Mode(apply = true, confirmed = false)
            SetupMode.CONFIRM -> Setup.Mode(apply = true, confirmed = true)
        }
    }
}
```
- [x] 4. Запустить `./gradlew :app:test --tests '*SetupRunnerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: исполнитель гоняет шаги ядра проходами и прежние шаги одним вызовом
- [x] Крайние случаи обработаны: предел 3 прохода, удаляющее без `--confirm`, `--check` без `perform`, отказ окружения до шагов, `[ok]` только без строк
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 4: команда setup на Clikt вместо обёртки
**Объём:** `scripts/app/.../task/cli/SetupCommand.kt` + спека, `CliModule`, `LegacyCliModule`, `SetupModule`, `WorkspaceComponent`, удаление `LegacySetupCommand` + спеки; ≈ 10 файлов

### Задача 7: `SetupCommand` и сборка исполнителя в графе
- Создать: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/SetupCommand.kt` — `setup` на Clikt
- Создать: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/SetupCommandSpec.kt`, `SetupCommandSpecData.kt` — флаги → режим, код 1, оба флага
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/CliModule.kt` — `provideSetup` `@IntoSet`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/LegacyCliModule.kt:33,51` — без `provideSetup`, KDoc без `setup`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `SetupRunner`, `List<SetupEntry>`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/WorkspaceComponent.kt:27` — `getSetupRunner()`
- Изменить: `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacyCommandSpecData.kt:6` — комментарий
- Удалить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/LegacySetupCommand.kt`, `scripts/app/src/test/kotlin/io/github/nakulov/standards/task/cli/LegacySetupCommandSpec.kt`

- [x] 1. Падающий тест: команда `setup`

`SetupCommandSpecData.kt`:
```kotlin
package io.github.nakulov.standards.task.cli

const val SETUP_DEVIATION = 1

fun makeNoSetupArgs(): List<String> {
    return emptyList()
}

fun makeCheckArgs(): List<String> {
    return listOf(element = "--check")
}

fun makeConfirmArgs(): List<String> {
    return listOf(element = "--confirm")
}

fun makeBothFlagsArgs(): List<String> {
    return listOf("--check", "--confirm")
}
```

`SetupCommandSpec.kt`:
```kotlin
package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.MutuallyExclusiveGroupException
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.github.nakulov.standards.task.setup.SetupRunner
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class SetupCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    val runner = mockk<SetupRunner>()
    val workspace = mockk<WorkspaceComponent> {
        every { getSetupRunner() } returns runner
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = SetupCommand(component)
    command.context { obj = directory }

    withGivens(
        nameFn = { case -> "аргументы setup: ${case.arg1}" },
        case(arg1 = makeNoSetupArgs(), arg2 = SetupMode.APPLY),
        case(arg1 = makeCheckArgs(), arg2 = SetupMode.CHECK),
        case(arg1 = makeConfirmArgs(), arg2 = SetupMode.CONFIRM),
    ) { args, mode ->
        every { runner.run(mode) } returns 0
        `when` {
            command.parse(args)
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getSetupRunner()
                    runner.run(mode)
                }
            }
        }
    }

    given(name = "сверка с отклонениями") {
        every { runner.run(SetupMode.CHECK) } returns SETUP_DEVIATION
        `when` {
            val result = shouldThrow<ProgramResult> {
                command.parse(makeCheckArgs())
            }
            then {
                result.statusCode shouldBe SETUP_DEVIATION
            }
        }
    }

    // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
    shouldThrowExactlyTest<MutuallyExclusiveGroupException> {
        command.parse(makeBothFlagsArgs())
    }
})
```
- [x] 2. Запустить `./gradlew :app:test --tests '*SetupCommandSpec*'` — падает: `Unresolved reference 'SetupCommand'` / `'getSetupRunner'` (красный запуск не выполнен: тест и код записаны до первого запуска; первый запуск упал на неверном импорте `MutuallyExclusiveGroupException`, исправлен на `com.github.ajalt.clikt.core`)
- [x] 3. Минимальный код

`SetupCommand.kt`:
```kotlin
package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.groups.default
import com.github.ajalt.clikt.parameters.groups.mutuallyExclusiveOptions
import com.github.ajalt.clikt.parameters.groups.single
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.switch
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val SETUP_HELP =
    "[--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: " +
        "0 — соответствует, 1 — отклонения"

/**
 * `setup`: приводит репозиторий папки `-C` к стандарту или только сверяет. Режим — из взаимоисключающих флагов: оба
 * сразу — ошибка Clikt (код 2), ни одного — применить. Код 1 исполнителя — через [ProgramResult].
 */
class SetupCommand(
    private val component: TaskComponent,
) : CoreCliktCommand(name = "setup") {

    private val directory: Path by requireObject()

    // Опции группы Clikt — только nullable: флаг — switch с одним ключом; single() не даёт молча взять последний.
    private val mode: SetupMode by mutuallyExclusiveOptions(
        option(help = "только сверить: 0 — соответствует, 1 — отклонения").switch("--check" to SetupMode.CHECK),
        option(help = "применить, включая удаляющие действия").switch("--confirm" to SetupMode.CONFIRM),
    ).single()
        .default(SetupMode.APPLY)

    override fun help(context: Context): String {
        return SETUP_HELP
    }

    override fun run() {
        val code = component.createWorkspace(WorkspaceModule(directory)).getSetupRunner()
            .run(mode)
        if (code != 0) throw ProgramResult(statusCode = code)
    }
}
```

`WorkspaceComponent.kt` — `getSetup()` заменить, импорт `io.github.nakulov.standards.task.setup.SetupRunner` вместо `io.github.nakulov.standards.setup.Setup`:
```kotlin
    fun getSetupRunner(): SetupRunner
```

`SetupModule.kt` — целиком:
```kotlin
package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.BoardSetup
import io.github.nakulov.standards.setup.GitignoreBlock
import io.github.nakulov.standards.setup.InitialBranch
import io.github.nakulov.standards.setup.Labels
import io.github.nakulov.standards.setup.PluginSettings
import io.github.nakulov.standards.setup.PythonConfig
import io.github.nakulov.standards.setup.RepositorySettings
import io.github.nakulov.standards.setup.Rulesets
import io.github.nakulov.standards.setup.StandardFiles
import io.github.nakulov.standards.setup.TaskLink
import io.github.nakulov.standards.setup.findStandardRepository
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.setup.SetupEntry
import io.github.nakulov.standards.task.setup.SetupRunner
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path
import kotlin.io.path.readText

private const val LABELS = "templates/github/labels.yml"
private const val BOARD = "templates/github/board.yml"
private const val GITIGNORE = "templates/project/gitignore"

/**
 * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
 * Порядок списка — порядок шагов; перевод шага на схему ядра — замена `Legacy(…)` на `Core(…)` на том же месте.
 */
@Module
object SetupModule {

    @Provides
    fun provideSetupRunner(
        facts: FactSource,
        entries: List<@JvmSuppressWildcards SetupEntry>,
        executor: ActionExecutor,
        console: Console,
    ): SetupRunner {
        return SetupRunner(
            facts = facts,
            entries = entries,
            executor = executor,
            console = console,
        )
    }

    @Provides
    fun provideEntries(
        gitHub: GitHub,
        git: Git,
        launch: Launch,
        @TaskDirectory directory: Path,
    ): List<@JvmSuppressWildcards SetupEntry> {
        val pluginRoot = launch.pluginRoot
            .toFile()
        val scratch = launch.getScratchDirectory()
            .toFile()
        val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
        val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
        // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его
        // по совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
        val sessionPlugin = findStandardRepository(directory)?.toFile() ?: pluginRoot
        return listOf(
            SetupEntry.Legacy(StandardFiles(git, pluginRoot)),
            SetupEntry.Legacy(PythonConfig(git, pluginRoot)),
            SetupEntry.Legacy(GitignoreBlock(git, block = readTemplate(launch, path = GITIGNORE))),
            SetupEntry.Legacy(PluginSettings(git, pluginRoot = sessionPlugin)),
            SetupEntry.Legacy(
                InitialBranch(
                    gitHub,
                    git,
                    files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
                ),
            ),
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
            SetupEntry.Legacy(TaskLink(home = launch.home, path = launch.path)),
        )
    }

    private fun readTemplate(launch: Launch, path: String): String {
        return launch.pluginRoot
            .resolve(path)
            .readText()
    }
}
```

`CliModule.kt` — функция в конец объекта; импорты `dagger.multibindings.IntoSet`, `io.github.nakulov.standards.task.cli.SetupCommand`:
```kotlin
    @Provides
    @IntoSet
    fun provideSetup(component: TaskComponent): CoreCliktCommand {
        return SetupCommand(component)
    }
```

`LegacyCliModule.kt` — удалить `provideSetup` (строки 51–55) и импорты `IntoSet`, `LegacySetupCommand`; KDoc строки 33:
```kotlin
/** Прежние команды в наборе подкоманд корня — обёртками, пока их не перевели подзадачи эпика #107. */
```

`LegacyCommandSpecData.kt:6–7` — комментарий:
```kotlin
// Общие данные спек пакета cli: makeWorkDirectory берут и SetupCommandSpec, TaskCommandSpec; START — и
// TaskCommandSpec.
```

Удалить `LegacySetupCommand.kt` и `LegacySetupCommandSpec.kt` (`git rm`).
- [x] 4. Запустить `./gradlew :app:test --tests '*SetupCommandSpec*' --tests '*TaskComponentSpec*'` — `BUILD SUCCESSFUL` (`TaskComponentSpec` — строка `setup` в `TASK_HELP` прежняя: справка команды — тот же `SETUP_HELP`)
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `task setup` идёт через `SetupCommand` и `SetupRunner`; `./gradlew :app:installDist`, затем `task setup --check --confirm` — одна строка ошибки Clikt в stderr, код 2
- [x] Крайние случаи обработаны: без флагов — `APPLY`, код 1 исполнителя — `ProgramResult(1)`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 5: старый разбор setup и проверка окружения удалены
**Объём:** `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt`, `Environment.kt`, их спеки и данные, бейзлайны `:scripts`; ≈ 8 файлов

### Задача 8: `Setup.kt` — только `Step` и `Mode`, `Environment` удалён
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Setup.kt` — `object Setup` со `Step` и `Mode`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt` — только режимы и `makeCrashMessage`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpec.kt` — все случаи — на удаляемые `run`, справку, разбор
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Environment.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/EnvironmentSpec.kt`, `EnvironmentSpecData.kt`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи удалённого

- [x] 1. Тест: не применим — удаляется код вместе с его спеками; поведение `setup` покрывают `SetupRunnerSpec` и `SetupCommandSpec`, режимы старых шагов — их спеки на `makeCheckMode()` и других (`PythonConfigSpec.kt:28` и ещё 9 спек)
- [x] 2. Запустить `./gradlew :scripts:test` до правки — `BUILD SUCCESSFUL` (исходная точка)
- [x] 3. Код

`Setup.kt` — целиком:
```kotlin
package io.github.nakulov.standards.setup

/**
 * Прежние шаги `setup` до перевода на схему ядра: шаг и его режим. Выполняет их исполнитель `SetupRunner` в `:app`
 * одним вызовом; переведённый шаг становится шагом ядра и уходит отсюда.
 */
object Setup {

    /** Шаг стандарта: сверяет свою часть репозитория и, если [Mode.apply], исправляет. */
    fun interface Step {

        fun run(mode: Mode): List<Finding>
    }

    /** [apply] — исправлять, иначе только сверять; [confirmed] — разрешены удаляющие шаги. */
    data class Mode(
        val apply: Boolean,
        val confirmed: Boolean,
    )
}
```

`SetupSpecData.kt` — целиком:
```kotlin
package io.github.nakulov.standards.setup

// Общие данные спек старых шагов setup: режимы и строку сбоя берут их спеки (PythonConfigSpec, StandardCopiesSpec и
// другие); своей спеки у Setup больше нет.
fun makeCheckMode(): Setup.Mode {
    return Setup.Mode(apply = false, confirmed = false)
}

fun makeApplyMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = false)
}

fun makeConfirmedMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = true)
}

fun makeCrashMessage(): String {
    return "сбой скрипта: java.lang.IllegalStateException: нет ответа — подробности: TASK_DEBUG=1"
}
```

Удалить `SetupSpec.kt`, `Environment.kt`, `EnvironmentSpec.kt`, `EnvironmentSpecData.kt` (`git rm`).

`scripts/detekt-baseline-main.xml` — удалить строки:
```xml
    <ID>FunctionSignature:Setup.kt:Setup$private fun report</ID>
    <ID>NamedLiteralArgument:Setup.kt:Setup.Companion$"--check"</ID>
    <ID>NamedLiteralArgument:Setup.kt:Setup.Companion$"--confirm"</ID>
```
`scripts/detekt-baseline-test.xml` — удалить строки с `EnvironmentSpecData.kt`, `EnvironmentSpec.kt`, `SetupSpec.kt` и `SetupSpecData.kt:fun makeUsageError` — найти `grep -n -e 'EnvironmentSpec' -e 'SetupSpec.kt' -e 'makeUsageError' scripts/detekt-baseline-test.xml`; ожидается 20 строк: 3 `FunctionOnlyReturningConstant:EnvironmentSpecData.kt`, 1 `FunctionOnlyReturningConstant:SetupSpecData.kt:fun makeUsageError`, 12 `NamedLiteralArgument:SetupSpec.kt`, 1 `StubsInMockBlock:EnvironmentSpec.kt`, 3 `StubsInMockBlock:SetupSpec.kt`. Строку `FunctionOnlyReturningConstant:SetupSpecData.kt:fun makeCrashMessage` — оставить.
- [x] 4. Запустить `./gradlew :scripts:test :app:test` — `BUILD SUCCESSFUL`; `grep -rnE '(^|[^A-Za-z])(Environment|Setup)\(' scripts --include='*.kt'` — пусто: конструкторов `Environment` и `Setup` никто не вызывает
- [x] 5. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — удаление и бейзлайны вместе

### Приёмка
- [ ] Что даёт этот PR — проверено: `LegacySetupCommand.kt` (PR 4) и `Environment.kt` удалены, от `Setup.kt` — `Step` и `Mode`
- [ ] Крайние случаи обработаны: спеки старых шагов на режимах `SetupSpecData` зелёные
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам: спеки `statusOf`, `findRefusal`, `SetupRunner`, `SetupCommand` зелёные; `TaskComponentSpec` — строка `setup` прежняя; `LegacySetupCommand.kt` и `Environment.kt` удалены

## Открыто
- нет

## После завершения
- Ручная проверка: `./gradlew :app:installDist`; в настроенном репозитории `task setup --check` до слияния (установка с `dev`) и после — вывод совпадает построчно, код тот же; `task setup --check --confirm` — одна строка ошибки Clikt, код 2.

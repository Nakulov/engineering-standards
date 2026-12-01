# Внешний мир scripts/ за адаптерами

**Цель:** перенести код внешнего мира `scripts/` (процессы, git, GitHub, доска, скачивание, консоль) в `:adapters`, окружение JVM — в `Launch` ядра, и запретить detekt-ом обход адаптеров в `:core`, `:adapters`, `:app`.
**Архитектура:** перенос, а не копия — файлы уходят из `:scripts`, `:scripts` зависит от `:core` и `:adapters`; пакеты сохраняются, импорты команд не меняются. `Git` делится на чистые части в `:adapters`, в `:scripts` остаётся фасад с прежними методами — команды и setup не меняются. Окружение читает одна функция `readLaunch()` точки входа.
**Стек:** Kotlin, Gradle (модули `:core`, `:adapters`, `:app`, `:scripts`), Kotest + KotestKit, mockk, Jimfs, detekt 2 (`ForbiddenMethodCall`), Kover.

---

## Ограничения
- Не трогать: команды (`scripts/src/main/.../task/command/`) и шаги setup (`scripts/src/main/.../setup/`) — их переводят на факты и действия #164/#165 (груминг п. 4); исключение — тестовые данные, которые брали чужие `make…` из переносимых спек (`UpdateCommandSpecData.kt`).
- Не трогать: общий конфиг стандарта `gradle-plugin/conventions/src/main/resources/standards/detekt.yml` — он для всех проектов; запрет внешнего мира — конфигом модулей `scripts/detekt.yml`.
- Без аннотаций Dagger (`@Inject`, квалификаторы, `@Component`) — их ставит #164; до #164 `:adapters` расходится с `scripts/ARCHITECTURE.md:25` (груминг п. 6).
- Бейзлайн `:scripts` только уменьшается, порог покрытия `:scripts` (97) не снижается; `:adapters`, `:core`, `:app` — без бейзлайна (`ARCHITECTURE.md:27`).
- В тестах `:adapters` и `:core` — без `System.*`, без файлов на диске и процессов: свои интерфейсы и `mockk`, файлы — Jimfs (решение 6); исключение — `ProcessShellSpec`: безвредные `echo` и `sh` во временной папке, папка — `makeWorkDirectory()` под `@Suppress` (решение 6, изменено при выполнении).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: `TaskError` и `Launch` — в `:core`; `Shell`, `ProcessShell`, `ShellResult`, `GitHub`, `Issues`, `IssueInfo`, `PullRequests`, `PullRequest`, `Board`, `BoardItem`, `Download`, `UrlDownload`, `Console`, `SystemConsole` — в `:adapters`; пауза — интерфейс `Pause` и `ThreadPause`; `Git` — части `GitCommand`, `GitRepository`, `GitBranches`, `GitBranchBase`, `GitRemote`, `GitCommits`, `GitWorktrees` в `:adapters` и фасад `Git` в `:scripts`; `scripts/detekt.yml` с запретом внешнего мира.
- Какую проблему решает, что даёт: код обращается к внешнему миру напрямую, тесты пишут на реальный диск и запускают git — нарушение KT-TEST-6. После задачи внешний мир — только в `:adapters` и точке входа, их спеки — на моках и Jimfs, обход ловит сборка.
- Как встраивается: `:scripts` → `implementation(projects.core)`, `implementation(projects.adapters)`; `Main.kt` собирает адаптеры вручную (компонент Dagger — #164); сборщик фактов и исполнитель — #186.
- Критерии цели:
  - detekt `ForbiddenMethodCall` зелёный в `:core`, `:adapters`, `:app` с запретом `File(…)`, `Path.of`, `Paths.get`, `FileSystems.getDefault`, `Path(…)`, `System.getenv`, `System.getProperty`, `Thread.sleep`;
  - спеки адаптеров зелёные, без `System.*`, файлов на диске и процессов — кроме `ProcessShellSpec` (`echo` и `sh` во временной папке, `System.getProperty` в `ProcessShellSpecData` под `@Suppress`); `ProcessShell`, `SystemConsole`, `ThreadPause` покрыты спеками; порог покрытия `:adapters` задан по замеру с округлением вниз;
  - `:scripts` без переносимых классов, зависит от `:core` и `:adapters`; бейзлайн `:scripts` не вырос, порог 97 держится;
  - `task` работает после слияния (ручная проверка).

## Контекст
- Сокращения путей: `<main>` = `scripts/src/main/kotlin/io/github/nakulov/standards`, `<test>` = `scripts/src/test/kotlin/io/github/nakulov/standards`, `<core>` / `<core-test>`, `<adapters>` / `<adapters-test>` = `scripts/<модуль>/src/main|test/kotlin/io/github/nakulov/standards`, `<app>` = `scripts/app/src/main/kotlin/io/github/nakulov/standards`.
- Задействованные файлы:
  - `<app>/task/cli/Main.kt` — точка входа: окружение `:55`, `:82`, `:103`, `:114`, `:140–141`, `:241`; пауза-лямбда `:93`, `:149`; сборка объектов `:87–247`
  - `<main>/task/git/Git.kt` — 386 строк, 44 публичные функции; в бейзлайне `LargeClass`, `TooManyFunctions`, 14 `FunctionSignature`
  - `<main>/task/github/GitHub.kt`, `Issues.kt`, `PullRequests.kt`, `<main>/task/board/Board.kt` — находки бейзлайна: `FunctionSignature`, `NamedLiteralArgument`, `DestructuringDeclarationWithTooManyEntries`
  - `<main>/task/shell/ProcessShell.kt` — `File`, находка `SwallowedException`
  - `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — находки переносимых файлов и их спек
  - `scripts/ARCHITECTURE.md:14` — строка `:scripts`; `:27–29` — бейзлайн и пороги
  - `gradle-plugin/conventions/.../StandardsKotlinPlugin.kt:72` — `detekt.config.from(конфиг стандарта)`; `standards/detekt.yml:2` — «проект сужает правила своим файлом поверх (detekt.config.from)»
- Паттерны: Jimfs в тестовых данных — `<test>/task/install/UpdateCommandSpecData.kt`; `withGivens` — `<test>/task/command/StartCommandSpec.kt:271`; мок своих интерфейсов — `GitHubSpec`.
- Зависимости: `libs.jimfs`, `libs.mockk`, `libs.kotestkit` — `gradle/libs.versions.toml:21`, `:25`; detekt `CompositeConfig.valueOrNull` берёт значение ключа из первого конфига целиком — список `methods` заменяется, а не сливается.

## Структура файлов
Отвечает за ядро — ошибка и окружение запуска:
- Перенести: `<main>/task/cli/TaskError.kt` → `<core>/task/cli/TaskError.kt` — ожидаемая ошибка команды
- Создать: `<core>/task/cli/Launch.kt` — окружение запуска; вход: `Launch(directory, debug, home, path, tempDirectory, pluginRoot)`, `getScratchDirectory(): Path`
- Создать: `<core-test>/task/cli/TaskErrorSpec.kt`, `LaunchSpec.kt`, `LaunchSpecData.kt` — коды выхода, папка черновиков
- Изменить: `scripts/core/build.gradle.kts` — тестовые зависимости и запуск Kotest (`useJUnitPlatform`)

Отвечает за процессы:
- Перенести: `<main>/task/shell/Shell.kt`, `ShellResult.kt`, `ProcessShell.kt` → `<adapters>/task/shell/` — причина сбоя в `cause`; на `Path` — в PR 8, когда `GitSpec` уже без `ProcessShell`
- Изменить: `<test>/plugin/FindRuffOutput.kt:24`, `<test>/plugin/FindPytestFailure.kt:32` — `ProcessShell(directory = project.toPath())` (PR 8)
- Удалить: `<test>/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — из `:scripts` (PR 2)
- Создать: `<adapters-test>/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — безвредные `echo` и `sh` во временной папке (PR 8)

Отвечает за паузу:
- Создать: `<adapters>/task/pause/Pause.kt` — интерфейс паузы; вход: `sleep(millis: Long)`
- Создать: `<adapters>/task/pause/ThreadPause.kt` — пауза потоком
- Создать: `<adapters-test>/task/pause/ThreadPauseSpec.kt`, `ThreadPauseSpecData.kt` — пауза ждёт не меньше заданного

Отвечает за GitHub:
- Перенести: `<main>/task/github/GitHub.kt`, `Issues.kt`, `IssueInfo.kt`, `PullRequests.kt`, `PullRequest.kt` → `<adapters>/task/github/`
- Перенести: `<test>/task/github/GitHubSpec.kt`, `GitHubSpecData.kt`, `IssuesSpec.kt`, `IssuesSpecData.kt`, `PullRequestsSpec.kt`, `PullRequestsSpecData.kt` → `<adapters-test>/task/github/` — находки detekt исправлены

Отвечает за доску:
- Перенести: `<main>/task/board/Board.kt`, `BoardItem.kt` → `<adapters>/task/board/`; `Board` — с `Pause`
- Перенести: `<test>/task/board/BoardSpec.kt`, `BoardSpecData.kt` → `<adapters-test>/task/board/`

Отвечает за git:
- Создать: `<adapters>/task/git/GitCommand.kt` — запуск `git` и ошибка; вход: `read(args)`, `readIn(path, args)`, `readLines(args)`, `readLinesIn(path, args)`, `execute(args): ShellResult`, `hasRef(ref)`
- Создать: `<adapters>/task/git/GitRepository.kt` — чтение репозитория
- Создать: `<adapters>/task/git/GitBranches.kt` — локальные ветки
- Создать: `<adapters>/task/git/GitBranchBase.kt` — база ветки и родство коммитов
- Создать: `<adapters>/task/git/GitRemote.kt` — обмен с `origin`
- Создать: `<adapters>/task/git/GitCommits.kt` — изменения и коммиты
- Создать: `<adapters>/task/git/GitWorktrees.kt` — копии репозитория
- Создать: `<adapters-test>/task/git/GitCommandSpec.kt`, `GitRepositorySpec.kt`, `GitBranchesSpec.kt`, `GitBranchBaseSpec.kt`, `GitRemoteSpec.kt`, `GitCommitsSpec.kt`, `GitCommitsSpecData.kt`, `GitWorktreesSpec.kt`, `GitWorktreesSpecData.kt`
- Изменить: `<main>/task/git/Git.kt` — фасад частей с прежними методами
- Изменить: `<test>/task/git/GitSpec.kt` — спека пересылок; удалить `GitSpecData.kt`

Отвечает за скачивание и консоль:
- Перенести: `<main>/task/install/Download.kt`, `UrlDownload.kt` → `<adapters>/task/install/`; `<test>/task/install/UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt` → `<adapters-test>/task/install/`; `scripts/src/test/resources/download/sample.txt` → `scripts/adapters/src/test/resources/download/sample.txt`
- Изменить: `<test>/task/install/UpdateCommandSpecData.kt` — своя `makeSampleBytes()`
- Перенести: `<main>/task/cli/Console.kt`, `SystemConsole.kt` → `<adapters>/task/cli/`; `SystemConsole` — класс на `PrintStream` из конструктора
- Создать: `<adapters-test>/task/cli/SystemConsoleSpec.kt`, `SystemConsoleSpecData.kt` — строка в `out`, ошибка в `err`

Отвечает за сборку и запрет обхода:
- Изменить: `<app>/task/cli/Main.kt` — `readLaunch()`, сборка адаптеров
- Изменить: `scripts/build.gradle.kts` — `:scripts` → `:core`, `:adapters`
- Изменить: `scripts/adapters/build.gradle.kts` — тестовые зависимости, запуск Kotest, конфиг detekt, порог покрытия
- Изменить: `scripts/app/build.gradle.kts` — конфиг detekt
- Создать: `scripts/detekt.yml` — запрет внешнего мира поверх конфига стандарта
- Изменить: `scripts/ARCHITECTURE.md` — строка `:scripts`, правило запрета, порог `:adapters`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — без находок перенесённых файлов

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — интерфейсы ядра = входы функционального ядра (#186); #162 — только перенос адаптеров с точечными заменами `File`/`System`.
- Решения:
  - пакеты переносимых классов не меняются — импорты 39 файлов `:scripts` остаются; модули Gradle делят пакет без конфликта;
  - `IssueInfo`, `PullRequest` — в `:adapters` рядом с `Issues`: форма ответа GitHub, «внешний мир: … GitHub» (`ARCHITECTURE.md:11`), не решение ядра (`:10`);
  - `Git` — части в `:adapters` (каждая < 250 строк, ≤ 10 функций) и фасад в `:scripts` с прежними 44 методами: команды и setup не меняются, находка бейзлайна `TooManyFunctions:Git.kt:Git` та же — бейзлайн не растёт; фасад уходит в #164/#165/#166 — изменено при плане (выбор пользователя);
  - `FileSystem` у `GitRepository`, `GitCommits`, `GitWorktrees` — от `Launch.directory.fileSystem`, без `FileSystems.getDefault()`;
  - `UrlDownload` — без `FileSystem`: с диском не работает, читает `URLConnection` (`UrlDownload.kt:21–36`) — изменено при плане (груминг п. 4 давал `FileSystem`);
  - запрет detekt — шесть вызовов решения 5 и ещё `FileSystems.getDefault`, `kotlin.io.path.Path` — обход того же запрета (`Main.kt:139`) — изменено при плане;
  - конфиг `scripts/detekt.yml` повторяет пять запретов стандарта (`with`, `also`, `run`, `apply`, `TODO`): detekt заменяет список `methods` целиком — дублирование вместо правки общего плагина (выбор пользователя);
  - `readLaunch()` и `ThreadPause.sleep` — `@Suppress("ForbiddenMethodCall")` с причиной (KT-DOC-7, согласовано в плане): единственные места, где программа обязана читать окружение и ждать; в тестах — `ProcessShellSpecData.makeWorkDirectory()`: процессу нужна настоящая папка на диске (выбор пользователя, ревью PR 3);
  - `ProcessShell`, `SystemConsole`, `ThreadPause` покрыты спеками (KT-TEST-7: из покрытия исключается только точка входа) — изменено при выполнении (выбор пользователя, ревью PR 3); `ProcessShellSpec` возвращается в `:adapters` — безвредные `echo` и `sh` во временной папке, папка — `makeWorkDirectory()` с `@Suppress("ForbiddenMethodCall")` и причиной; `SystemConsole` получает `PrintStream` из конструктора, точка входа передаёт `System.out` и `System.err`;
  - `Launch.getScratchDirectory()` — папка черновиков `setup` из `Main.kt:114` в ядро: одна строка логики с проверкой вместо литерала точки входа.
- Как вписывается в систему: `:scripts` → `:core`, `:adapters`; `:app` уже зависит от трёх (`scripts/app/build.gradle.kts`).
- Обратная совместимость: не нужна — внешний API `task` не меняется; внутренние сигнатуры меняются вместе с `Main.kt`.
- Запасной: нет — порядок конфигов detekt (конфиг модуля перекрывает список `methods` стандарта) проверяет проба в начале задачи 21, до полного `scripts/detekt.yml`; не перекрывает — стоп, к пользователю: порядок задаёт плагин стандарта, его правка — отдельное решение.
- Отклонено:
  - разбить `Git` и перевести 15 команд и шагов setup — работу выбросят #164/#165, ≈ +30 файлов;
  - оставить `Git` в `:scripts` до #186 — расходится с п. 1 груминга, `:scripts` дольше держит внешний мир;
  - копия в `:adapters` до #164/#165 — два `Git` до #166, долг остаётся (груминг п. 3);
  - `@Inject` при переносе — непроверяемые аннотации (груминг п. 6);
  - проверка `ProcessShell`, `SystemConsole`, `ThreadPause` только запуском `task` — KT-TEST-7 исключает из покрытия только точку входа (ревью PR 3);
  - запрет в общем `standards/detekt.yml` — ломает чужие проекты.

## Технические детали
- Структуры данных: `data class Launch(directory: Path, debug: Boolean, home: Path, path: String, tempDirectory: Path, pluginRoot: Path)` в `:core`; `interface Pause { fun sleep(millis: Long) }` в `:adapters`.
- Разделение `Git` (44 публичные функции):
  - `GitRepository` (9): `isWorktree`, `isClean`, `root`, `currentBranch`, `commonDir`, `mainRoot`, `hasCommits`, `addedPaths`, `trackedPaths`
  - `GitBranches` (10): `hasLocalBranch`, `hasRemoteBranch`, `createBranch`, `switchTo`, `detach`, `updateDev`, `deleteBranch`, `moveBranch`, `longBranch`, `merge`
  - `GitBranchBase` (3): `setBase`, `base`, `isAncestor`
  - `GitRemote` (6): `fetch`, `push`, `deleteRemoteBranch`, `pushHead`, `fastForward`, `fastForwardIn`
  - `GitCommits` (6): `firstCommit`, `changedPaths`, `commitPaths`, `removeAndCommit`, `commitAll`, `hasChanges`
  - `GitWorktrees` (10): `openedAt`, `addWorktree`, `removeWorktree`, `addBranchWorktree`, `addWorktreeOn`, `copyPath`, `includedPaths`, `worktrees`, `switchIn`, `head`
- Параметры и форматы: имена параметров фасада — прежние: команды вызывают `git.copyPath(slug = slug)` с именами.
- Поток обработки: `main` → `readLaunch()` → `WorkingDirectory(launch.directory.toFile())` → `makeCommands(launch, directory)` / `runSetup(launch, directory, args)` → адаптеры с `ProcessShell(directory.toPath())`, `ThreadPause()`, `directory.toPath().fileSystem`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: ошибка и окружение запуска в ядре
  - [x] Задача 1: `TaskError` в `:core`
  - [x] Задача 2: `Launch` в `:core`
  - [x] Задача 3: `readLaunch()` в точке входа
  - [x] Приёмка
- PR 2: процессы в `:adapters`
  - [x] Задача 4: `Shell`, `ShellResult`, `ProcessShell` в `:adapters`
  - [x] Приёмка
- PR 3: GitHub с интерфейсом паузы
  - [x] Задача 5: `Pause` и `ThreadPause`
  - [x] Задача 6: `GitHub` в `:adapters`
  - [x] Задача 6а: спека `ThreadPause`
  - [x] Приёмка
- PR 4: задачи и PR в `:adapters`
  - [x] Задача 7: `Issues`, `IssueInfo`, `PullRequest` в `:adapters`
  - [x] Задача 8: `PullRequests` в `:adapters`
  - [x] Приёмка
- PR 5: доска в `:adapters`
  - [x] Задача 9: `Board`, `BoardItem` в `:adapters`
  - [x] Приёмка
- PR 6: чтение репозитория и ветки git
  - [x] Задача 10: `GitCommand`
  - [x] Задача 11: `GitRepository`
  - [x] Задача 12: `GitBranches`
  - [x] Задача 13: `GitBranchBase`
  - [x] Приёмка
- PR 7: обмен, коммиты и копии git
  - [x] Задача 14: `GitRemote`
  - [x] Задача 15: `GitCommits`
  - [x] Задача 16: `GitWorktrees`
  - [x] Приёмка
- PR 8: фасад `Git` поверх частей
  - [x] Задача 17: фасад `Git` и его спека
  - [x] Задача 18: сборка частей в точке входа, `ProcessShell` на `Path`
  - [x] Приёмка
- PR 9: скачивание и консоль в `:adapters`
  - [x] Задача 19: `Download`, `UrlDownload` в `:adapters`
  - [x] Задача 20: `Console`, `SystemConsole` в `:adapters`
  - [x] Приёмка
- PR 10: запрет обхода адаптеров
  - [x] Задача 21: `scripts/detekt.yml` в `:core`, `:adapters`, `:app`
  - [x] Задача 22: подавления в точке входа, паузе и данных спеки процессов
  - [x] Задача 23: бейзлайн `:scripts` без перенесённых файлов
  - [x] Задача 24: порог покрытия `:adapters` и правило в ARCHITECTURE.md
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка установленного `task` — раздел «После завершения»;
- задача #162: «Решение» — строки «изменено при плане» (фасад `Git`, `UrlDownload` без `FileSystem`, расширенный запрет, `scripts/detekt.yml`), «Не входит» — сборщик и исполнитель → #186, аннотации Dagger → #164 (через `task plan --issue-parts`).

## PR 1: ошибка и окружение запуска в ядре
**Объём:** `TaskError`, `Launch` в `:core` и их спеки, `readLaunch()` в `Main.kt`, `:scripts` → `:core`; ≈ 9 файлов

### Задача 1: `TaskError` в `:core`
- Перенести: `<main>/task/cli/TaskError.kt` → `<core>/task/cli/TaskError.kt`
- Изменить: `scripts/core/build.gradle.kts` — тестовые зависимости
- Изменить: `scripts/build.gradle.kts` — `implementation(projects.core)`
- Изменить: `scripts/ARCHITECTURE.md:14` — у `:scripts` модуль `:core`
- Создать: `<core-test>/task/cli/TaskErrorSpec.kt` — коды выхода

- [x] 1. Падающий тест: `scripts/core/build.gradle.kts` — блок `dependencies` после `plugins`:
  ```kotlin
  dependencies {
      testImplementation(libs.jimfs)
      testImplementation(libs.kotestkit)
  }

  // Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
  tasks.test {
      useJUnitPlatform()
  }
  ```
  `<core-test>/task/cli/TaskErrorSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class TaskErrorSpec : BehaviorSpec({
      withGivens(
          nameFn = { given -> "код выхода ${given.arg1}" },
          case(arg1 = 1, arg2 = TaskError.Refusal(message = "задача не Groomed")),
          case(arg1 = 2, arg2 = TaskError.Failure(message = "gh: HTTP 502")),
      ) { expected, error ->
          shouldReturnTest(expected) {
              error.exitCode
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*TaskErrorSpec*'` — падает: `Unresolved reference 'TaskError'`
- [x] 3. Минимальный код: `git mv scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskError.kt scripts/core/src/main/kotlin/io/github/nakulov/standards/task/cli/TaskError.kt` — содержимое не меняется. `scripts/build.gradle.kts` — первой строкой блока `dependencies`:
  ```kotlin
      // Код, перенесённый по слоям: :scripts пользуется им, пока сам не уйдёт.
      implementation(projects.core)
  ```
  `scripts/ARCHITECTURE.md:14`:
  ```
  | `:scripts` | прежний код до переноса по слоям; уходит, когда код перенесён | `:core` | — |
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*TaskErrorSpec*' :scripts:test :repo-checks:test` — зелёный (`FindArchitectureErrorsSpec` сверил строку `:scripts`)
- [x] 5. Запустить `./gradlew :core:check :scripts:check :repo-checks:check` — `BUILD SUCCESSFUL`; порог `:core` 100, `:scripts` 97 держится (не держится — ⚠️ стоп, к пользователю: порог не снижаем)
- [x] 6. Коммит — тест и код вместе

### Задача 2: `Launch` в `:core`
- Создать: `<core>/task/cli/Launch.kt` — окружение запуска
- Создать: `<core-test>/task/cli/LaunchSpec.kt`, `LaunchSpecData.kt` — папка черновиков

- [x] 1. Падающий тест: `<core-test>/task/cli/LaunchSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.nio.file.FileSystem
  import java.nio.file.Path

  fun makeLaunch(fileSystem: FileSystem): Launch {
      return Launch(
          directory = fileSystem.getPath(/* first = */ "/work"),
          debug = false,
          home = fileSystem.getPath(/* first = */ "/home/user"),
          path = "/usr/bin:/bin",
          tempDirectory = fileSystem.getPath(/* first = */ "/tmp"),
          pluginRoot = fileSystem.getPath(/* first = */ "/home/user/.local/share/engineering-standards/task"),
      )
  }

  fun makeScratchDirectory(fileSystem: FileSystem): Path {
      return fileSystem.getPath(/* first = */ "/tmp/engineering-standards")
  }
  ```
  `<core-test>/task/cli/LaunchSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class LaunchSpec : BehaviorSpec({
      val fileSystem = Jimfs.newFileSystem(Configuration.unix())

      shouldReturnTest(expected = makeScratchDirectory(fileSystem)) {
          makeLaunch(fileSystem).getScratchDirectory()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*LaunchSpec*'` — падает: `Unresolved reference 'Launch'`
- [x] 3. Минимальный код: `<core>/task/cli/Launch.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.nio.file.Path

  private const val SCRATCH = "engineering-standards"

  /**
   * Окружение запуска `task`: точка входа читает его один раз, дальше программа видит только его, а не `System`.
   * [directory] — текущая папка, [path] — переменная `PATH`, [pluginRoot] — папка установки с шаблонами.
   */
  data class Launch(
      val directory: Path,
      val debug: Boolean,
      val home: Path,
      val path: String,
      val tempDirectory: Path,
      val pluginRoot: Path,
  ) {

      /** Папка черновиков `setup` во временной папке: файлы запросов `gh`, которые нельзя передать аргументом. */
      fun getScratchDirectory(): Path {
          return tempDirectory.resolve(SCRATCH)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*LaunchSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`, порог 100
- [x] 6. Коммит — тест и код вместе

### Задача 3: `readLaunch()` в точке входа
- Изменить: `<app>/task/cli/Main.kt:53–247` — окружение из `Launch`, без `File(…)`, `FileSystems`, `System.*` вне `readLaunch()`

- [x] 1. Тест: не применим — точка входа исключена из покрытия (`scripts/app/build.gradle.kts`, KT-TEST-7), проверяется запуском установленного `task`; проверка — сборка `:app`
- [x] 2. —
- [x] 3. Код: `Main.kt` — импорты: убрать `java.io.File` нельзя — тип `File` остаётся у `Invocation.directory`; убрать `java.nio.file.FileSystems`; добавить `java.nio.file.Path`, `kotlin.io.path.readText`. Константы — добавить к `:44–47`:
  ```kotlin
  private const val STAGE = "templates/github/stage.md"
  private const val DEBUG_ON = "1"
  ```
  `main` и новые функции вместо `:53–106`:
  ```kotlin
  fun main(args: Array<String>) {
      val launch = readLaunch()
      val invocation = try {
          WorkingDirectory(current = launch.directory.toFile()).split(args.toList())
      } catch (error: TaskError) {
          val message = error.message
              .orEmpty()
          SystemConsole.error(message)
          exitProcess(error.exitCode)
      }
      // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
      val command = invocation.args
          .firstOrNull()
      if (command == SETUP) {
          val code = runSetup(
              launch,
              directory = invocation.directory,
              args = invocation.args
                  .drop(n = 1),
          )
          exitProcess(code)
      }
      val task = Task(
          commands = makeCommands(launch, invocation.directory),
          console = SystemConsole,
          debug = launch.debug,
      )
      exitProcess(task.run(invocation.args))
  }

  // Точка входа — единственное место, где программа читает окружение JVM: дальше она видит только Launch.
  private fun readLaunch(): Launch {
      val jar = Task::class.java
          .protectionDomain
          .codeSource
          .location
          .toURI()
      val jarPath = Path.of(jar)
      return Launch(
          directory = Path.of(System.getProperty(/* key = */ "user.dir")),
          debug = System.getenv(/* name = */ "TASK_DEBUG") == DEBUG_ON,
          home = Path.of(System.getProperty(/* key = */ "user.home")),
          path = System.getenv(/* name = */ "PATH")
              .orEmpty(),
          tempDirectory = Path.of(System.getProperty(/* key = */ "java.io.tmpdir")),
          pluginRoot = Path.of(findPluginRoot(jarPath.toString())),
      )
  }

  private fun readTemplate(launch: Launch, path: String): String {
      return launch.pluginRoot
          .resolve(path)
          .readText()
  }

  private fun runSetup(
      launch: Launch,
      directory: File,
      args: List<String>,
  ): Int {
      val shell = ProcessShell(directory)
      val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
      val setup = Setup(
          environment = Environment(gitHub),
          steps = makeSteps(
              gitHub = gitHub,
              git = Git(shell),
              launch = launch,
              directory = directory,
          ),
          console = SystemConsole,
          debug = launch.debug,
      )
      return setup.run(args)
  }
  ```
  `makeSteps` вместо `:108–145`:
  ```kotlin
  private fun makeSteps(
      gitHub: GitHub,
      git: Git,
      launch: Launch,
      directory: File,
  ): List<Setup.Step> {
      val pluginRoot = launch.pluginRoot
          .toFile()
      val scratch = launch.getScratchDirectory()
          .toFile()
      val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
      val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
      // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его по
      // совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
      val sessionPlugin = findStandardRepository(directory.toPath())?.toFile() ?: pluginRoot
      return listOf(
          StandardFiles(git, pluginRoot),
          PythonConfig(git, pluginRoot),
          GitignoreBlock(git, block = readTemplate(launch, path = GITIGNORE)),
          PluginSettings(git, pluginRoot = sessionPlugin),
          InitialBranch(
              gitHub,
              git,
              files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
          ),
          RepositorySettings(gitHub),
          Rulesets(gitHub, scratch),
          Labels(gitHub, standard = labels),
          BoardSetup(
              gitHub,
              template = board,
              scratch,
          ),
          TaskLink(home = launch.home, path = launch.path),
      )
  }
  ```
  `makeCommands` — сигнатура вместо `:147`, строка `:161` удаляется, строки `:170` и `:184`:
  ```kotlin
  private fun makeCommands(launch: Launch, directory: File): Map<String, Command> {
  ```
  ```kotlin
          "stage" to makeStageCommand(gitHub, launch.pluginRoot),
  ```
  ```kotlin
          "update" to makeUpdateCommand(shell, launch.home),
  ```
  Шаблон этапа — в своей функции: `.resolve(STAGE)` и `.toFile()` в `makeCommands` удлинили бы её до 42 строк (KT-FUN-7, detekt `LongMethod`, предел 40). `makeStageCommand` и `makeUpdateCommand` вместо `:239–247`:
  ```kotlin
  private fun makeStageCommand(gitHub: GitHub, pluginRoot: Path): StageCommand {
      val template = pluginRoot
          .resolve(STAGE)
          .toFile()
      return StageCommand(gitHub, template)
  }

  private fun makeUpdateCommand(shell: Shell, home: Path): UpdateCommand {
      return UpdateCommand(
          installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY)),
          token = GitHubToken(home, shell),
          download = UrlDownload(),
      )
  }
  ```
- [x] 4. Запустить `./gradlew :app:installDist` — `BUILD SUCCESSFUL`; из корня репозитория `~/.local/share/engineering-standards/task/bin/task -C . groomed` — сообщение «использование…», код 2 (окружение прочитано, `-C` разобран)
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] `TaskError` и `Launch` в `:core`, `Main.kt` читает окружение только в `readLaunch()` (`grep -n "System\." scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — только строки `readLaunch`)
- [x] Крайние случаи: `-C` с относительной папкой — `task -C scripts ...` из корня работает как раньше
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: процессы в `:adapters`
**Объём:** `Shell`, `ShellResult`, `ProcessShell` в `:adapters`, удаление `ProcessShellSpec`, `:scripts` → `:adapters`; ≈ 8 файлов

### Задача 4: `Shell`, `ShellResult`, `ProcessShell` в `:adapters`
- Перенести: `<main>/task/shell/Shell.kt`, `ShellResult.kt`, `ProcessShell.kt` → `<adapters>/task/shell/`
- Удалить: `<test>/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt`
- Изменить: `scripts/build.gradle.kts`, `scripts/ARCHITECTURE.md:14`

`ProcessShell` остаётся на `File`: на `Path` его переводит задача 18 — до PR 8 `GitSpec` строит `ProcessShell(directory = File)` десятки раз, правка ради файла, который PR 8 перепишет, не нужна.

- [x] 1. Тест: не применим — `ProcessShell` запускает процессы, в тестах они запрещены (решение 6); `Shell` и `ShellResult` без логики; проверка — сборка и ручной запуск `task`
- [x] 2. —
- [x] 3. Код: перенос:
  ```
  git mv scripts/src/main/kotlin/io/github/nakulov/standards/task/shell scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell
  git rm scripts/src/test/kotlin/io/github/nakulov/standards/task/shell/ProcessShellSpec.kt scripts/src/test/kotlin/io/github/nakulov/standards/task/shell/ProcessShellSpecData.kt
  ```
  `<adapters>/task/shell/ProcessShell.kt` целиком (причина сбоя — в `cause`, находка `SwallowedException`; цепочки по KT-FMT-2):
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import io.github.nakulov.standards.task.cli.TaskError
  import java.io.File
  import java.io.IOException
  import java.io.InputStream
  import java.util.concurrent.CompletableFuture

  /**
   * Запуск команды процессом в [directory]. Нет программы — [TaskError.Failure] с подсказкой.
   */
  class ProcessShell(
      private val directory: File,
  ) : Shell {

      override fun run(command: List<String>): ShellResult {
          val program = command.first()
          val process = try {
              ProcessBuilder(command).directory(directory)
                  .start()
          } catch (error: IOException) {
              throw TaskError.Failure(
                  message = "не найдена команда $program — установите: brew install $program",
                  cause = error,
              )
          }
          // stderr читается параллельно: большой вывод в один поток не заблокирует процесс.
          val err = CompletableFuture.supplyAsync { readText(process.errorStream) }
          val out = readText(process.inputStream)
          return ShellResult(code = process.waitFor(), out = out, err = err.get())
      }

      private fun readText(stream: InputStream): String {
          return stream.bufferedReader()
              .readText()
      }
  }
  ```
  `scripts/build.gradle.kts` — в `dependencies` после `implementation(projects.core)`:
  ```kotlin
      implementation(projects.adapters)
  ```
  `scripts/ARCHITECTURE.md:14`:
  ```
  | `:scripts` | прежний код до переноса по слоям; уходит, когда код перенесён | `:core`, `:adapters` | — |
  ```
- [x] 4. Запустить `./gradlew :adapters:check :scripts:check :app:check :repo-checks:test` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится (иначе ⚠️ стоп)
- [x] 5. Запустить `./gradlew :app:installDist` и из корня репозитория `~/.local/share/engineering-standards/task/bin/task -C . groomed` — сообщение «использование…», не «не найдена команда»
- [x] 6. Коммит

### Приёмка
- [x] В `:scripts` нет `task/shell/`; `:adapters` собирается без бейзлайна
- [x] Крайний случай: нет программы — `TaskError.Failure` с подсказкой `brew install`, исходная ошибка в `cause` (стектрейс при `TASK_DEBUG=1`)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: GitHub с интерфейсом паузы
**Объём:** `Pause`, `ThreadPause`, `GitHub` и его спека в `:adapters`, тестовые зависимости `:adapters`, `IssuesSpec` — без данных `GitHubSpecData`, спека `ThreadPause`; ≈ 12 файлов

### Задача 5: `Pause` и `ThreadPause`
- Создать: `<adapters>/task/pause/Pause.kt`, `ThreadPause.kt`

- [x] 1. Тест: не применим — интерфейс без логики, `ThreadPause` ждёт по-настоящему (проверка запуском `task`); `Pause` проверяется в спеке `GitHub` (задача 6)
- [x] 2. —
- [x] 3. Код: `<adapters>/task/pause/Pause.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pause

  /**
   * Пауза перед повтором запроса: в спеках подменяется, тест не ждёт.
   */
  interface Pause {

      fun sleep(millis: Long)
  }
  ```
  `<adapters>/task/pause/ThreadPause.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pause

  /**
   * Пауза потоком — настоящее ожидание; проверяется запуском `task`, не спекой.
   */
  class ThreadPause : Pause {

      override fun sleep(millis: Long) {
          Thread.sleep(millis)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:compileKotlin` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Задача 6: `GitHub` в `:adapters`
- Перенести: `<main>/task/github/GitHub.kt` → `<adapters>/task/github/GitHub.kt` — `Pause`, константы файла, `listRest` одной строкой
- Перенести: `<test>/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` → `<adapters-test>/task/github/` — находки detekt
- Изменить: `scripts/adapters/build.gradle.kts` — тестовые зависимости
- Изменить: `<test>/task/github/IssuesSpec.kt`, `IssuesSpecData.kt` — своя константа сообщения 502
- Изменить: `<app>/task/cli/Main.kt` — `ThreadPause`

- [x] 1. Падающий тест: перенос спеки
  ```
  git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt
  git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpecData.kt scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpecData.kt
  ```
  `scripts/adapters/build.gradle.kts` — в `dependencies`:
  ```kotlin
      testImplementation(libs.jimfs)
      testImplementation(libs.kotestkit)
      testImplementation(libs.mockk)
  ```
  и после `dependencies`:
  ```kotlin
  // Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
  tasks.test {
      useJUnitPlatform()
  }
  ```
  `<adapters-test>/task/github/GitHubSpecData.kt` — пять функций-констант (`FunctionOnlyReturningConstant`) становятся константами, остальное без изменений:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.shell.ShellResult

  const val TITLE = "Скрипты задачи"
  const val BAD_GATEWAY_MESSAGE = "gh: HTTP 502: 502 Bad Gateway (https://api.github.com/graphql) — повторите позже"
  const val NOT_FOUND_MESSAGE = "gh: GraphQL: Could not resolve to an issue with the number of 13."
  const val UNPAGED_QUERY = "query{user(login:\"owner\"){projectV2(number:10){items(first:100){nodes{id}}}}}"
  const val UNPAGED_QUERY_MESSAGE = "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
  const val RETRY_PAUSE = 1000L
  const val OPEN_ISSUES_PATH = "repos/owner/repo/issues?state=open"
  const val NUMBERS_JQ = ".[].number"

  fun makeViewArgs(): List<String> {
      return listOf("issue", "view", "13", "--json", "title", "--jq", ".title")
  }

  fun makeViewCommand(): List<String> {
      return listOf("gh", "issue", "view", "13", "--json", "title", "--jq", ".title")
  }

  fun makeEditArgs(): List<String> {
      return listOf("issue", "edit", "13", "--add-label", "type:task")
  }

  fun makeEditCommand(): List<String> {
      return listOf("gh", "issue", "edit", "13", "--add-label", "type:task")
  }

  fun makeTitleResult(): ShellResult {
      return ShellResult(code = 0, out = "Скрипты задачи\n", err = "")
  }

  fun makeBadGateway(): ShellResult {
      return ShellResult(code = 1, out = "", err = "HTTP 502: 502 Bad Gateway (https://api.github.com/graphql)\n")
  }

  fun makeNotFound(): ShellResult {
      return ShellResult(code = 1, out = "", err = "GraphQL: Could not resolve to an issue with the number of 13.\n")
  }

  fun makeRestListCommand(): List<String> {
      return listOf("gh", "api", "--paginate", "repos/owner/repo/issues?state=open&per_page=100", "--jq", ".[].number")
  }

  fun makePagedQuery(): String {
      return "query(\$n:Int!,\$endCursor:String){user(login:\"owner\"){projectV2(number:\$n){" +
          "items(first:100,after:\$endCursor){nodes{id} pageInfo{hasNextPage endCursor}}}}}"
  }

  fun makeGraphqlListCommand(): List<String> {
      return listOf(
          "gh",
          "api",
          "graphql",
          "--paginate",
          "-f",
          "query=${makePagedQuery()}",
          "-F",
          "n=10",
          "--jq",
          ".data.user.projectV2.items.nodes[].id",
      )
  }

  /** Вывод `--paginate` по двум страницам — строки идут подряд, в конце перевод строки. */
  fun makeIdsResult(): ShellResult {
      return ShellResult(code = 0, out = "PVTI_1\nPVTI_2\nPVTI_101\n", err = "")
  }

  fun makeIds(): List<String> {
      return listOf("PVTI_1", "PVTI_2", "PVTI_101")
  }

  fun makeEmptyResult(): ShellResult {
      return ShellResult(code = 0, out = "", err = "")
  }
  ```
  `<adapters-test>/task/github/GitHubSpec.kt` целиком — `Pause` вместо лямбды (заглушка в блоке мока, KT-KIT-13), имена у литералов:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.pause.Pause
  import io.github.nakulov.standards.task.shell.Shell
  import io.kotest.assertions.throwables.shouldThrow
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitHubSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val shell = mockk<Shell>()
      val pause = mockk<Pause> {
          justRun { sleep(millis = any()) }
      }
      val gitHub = GitHub(shell, pause)

      given(name = "чтение без сбоя") {
          every { shell.run(command = makeViewCommand()) } returns makeTitleResult()
          `when` {
              val out = gitHub.read(makeViewArgs())
              then {
                  out shouldBe TITLE
                  verifySequence { shell.run(command = makeViewCommand()) }
              }
          }
      }

      given(name = "чтение: 502, повтор успешен") {
          every { shell.run(command = makeViewCommand()) } returnsMany listOf(makeBadGateway(), makeTitleResult())
          `when` {
              val out = gitHub.read(makeViewArgs())
              then {
                  out shouldBe TITLE
                  verifySequence {
                      shell.run(command = makeViewCommand())
                      pause.sleep(millis = RETRY_PAUSE)
                      shell.run(command = makeViewCommand())
                  }
              }
          }
      }

      given(name = "чтение: 502 дважды") {
          every { shell.run(command = makeViewCommand()) } returns makeBadGateway()
          `when` {
              val error = shouldThrow<TaskError.Failure> { gitHub.read(makeViewArgs()) }
              then {
                  error.message shouldBe BAD_GATEWAY_MESSAGE
                  verifySequence {
                      shell.run(command = makeViewCommand())
                      pause.sleep(millis = RETRY_PAUSE)
                      shell.run(command = makeViewCommand())
                  }
              }
          }
      }

      given(name = "чтение: 404 не повторяется") {
          every { shell.run(command = makeViewCommand()) } returns makeNotFound()
          `when` {
              val error = shouldThrow<TaskError.Failure> { gitHub.read(makeViewArgs()) }
              then {
                  error.message shouldBe NOT_FOUND_MESSAGE
                  verifySequence { shell.run(command = makeViewCommand()) }
              }
          }
      }

      given(name = "запись: 502 не повторяется") {
          every { shell.run(command = makeEditCommand()) } returns makeBadGateway()
          `when` {
              val error = shouldThrow<TaskError.Failure> { gitHub.write(makeEditArgs()) }
              then {
                  error.message shouldBe BAD_GATEWAY_MESSAGE
                  verifySequence { shell.run(command = makeEditCommand()) }
              }
          }
      }

      given(name = "REST-список") {
          every { shell.run(command = makeRestListCommand()) } returns makeIdsResult()
          `when` {
              val ids = gitHub.listRest(path = OPEN_ISSUES_PATH, jq = NUMBERS_JQ)
              then {
                  ids shouldBe makeIds()
                  verifySequence { shell.run(command = makeRestListCommand()) }
              }
          }
      }

      given(name = "GraphQL-список") {
          every { shell.run(command = makeGraphqlListCommand()) } returns makeIdsResult()
          `when` {
              val ids = gitHub.listGraphql(
                  query = makePagedQuery(),
                  jq = ".data.user.projectV2.items.nodes[].id",
                  variables = mapOf("n" to "10"),
              )
              then {
                  ids shouldBe makeIds()
                  verifySequence { shell.run(command = makeGraphqlListCommand()) }
              }
          }
      }

      shouldThrowWithMessageTest<IllegalArgumentException>(message = UNPAGED_QUERY_MESSAGE) {
          gitHub.listGraphql(query = UNPAGED_QUERY, jq = ".", variables = emptyMap())
      }

      shouldReturnTest(emptyList<String>()) {
          every { shell.run(command = makeRestListCommand()) } returns makeEmptyResult()
          gitHub.listRest(path = OPEN_ISSUES_PATH, jq = NUMBERS_JQ)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает: `Unresolved reference 'GitHub'`
- [x] 3. Минимальный код: `git mv scripts/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt`, содержимое целиком:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.pause.Pause
  import io.github.nakulov.standards.task.shell.Shell

  private const val GH = "gh"
  private const val RETRY_PAUSE_MS = 1000L
  private const val PAGE = "per_page=100"
  private val TRANSIENT = Regex(
      pattern = "HTTP 5\\d\\d|timeout|timed out|connection reset|unexpected EOF|TLS handshake",
      option = RegexOption.IGNORE_CASE,
  )

  /**
   * Вызовы `gh`. Чтение при временном сбое (`5xx`, сеть) повторяется один раз, запись — нет: она могла пройти. Списки
   * читаются только [listRest] и [listGraphql] — целиком, постранично: доска бывает больше 100 элементов, а у
   * `gh … list` по умолчанию 30.
   */
  class GitHub(
      private val shell: Shell,
      private val pause: Pause,
  ) {

      fun read(args: List<String>): String {
          val first = shell.run(command = listOf(GH) + args)
          val result = if (first.code != 0 && isTransient(err = first.err)) {
              pause.sleep(RETRY_PAUSE_MS)
              shell.run(command = listOf(GH) + args)
          } else {
              first
          }
          return output(code = result.code, out = result.out, err = result.err)
      }

      fun write(args: List<String>): String {
          val result = shell.run(command = listOf(GH) + args)
          return output(code = result.code, out = result.out, err = result.err)
      }

      /** Строки `--jq` по всем страницам REST-списка [path]. */
      fun listRest(path: String, jq: String): List<String> {
          val separator = if ("?" in path) "&" else "?"
          return lines(text = read(args = listOf("api", "--paginate", "$path$separator$PAGE", "--jq", jq)))
      }

      /**
       * Строки `--jq` по всем страницам GraphQL-списка. [query] обязан принимать `$endCursor` и запрашивать `pageInfo`:
       * иначе `--paginate` прочитает только первую страницу.
       */
      fun listGraphql(
          query: String,
          jq: String,
          variables: Map<String, String>,
      ): List<String> {
          require("\$endCursor" in query && "pageInfo" in query) {
              "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
          }
          val fields = variables.flatMap { (name, value) -> listOf("-F", "$name=$value") }
          val args = listOf("api", "graphql", "--paginate", "-f", "query=$query") + fields + listOf("--jq", jq)
          return lines(text = read(args))
      }

      private fun output(
          code: Int,
          out: String,
          err: String,
      ): String {
          if (code != 0) {
              val hint = if (isTransient(err)) " — повторите позже" else ""
              val reason = err.trim()
                  .lineSequence()
                  .first()
              throw TaskError.Failure(message = "gh: $reason$hint")
          }
          return out.trim()
      }

      private fun isTransient(err: String): Boolean {
          return TRANSIENT.containsMatchIn(input = err)
      }

      private fun lines(text: String): List<String> {
          return text.lines()
              .filter { line -> line.isNotBlank() }
      }
  }
  ```
  `<test>/task/github/IssuesSpecData.kt` — константа вместо `makeBadGatewayMessage()` из `GitHubSpecData` (ушла в `:adapters`); имя другое: в задаче 7 обе спеки окажутся в одном пакете:
  ```kotlin
  const val PULL_REQUEST_BAD_GATEWAY_MESSAGE =
      "gh: HTTP 502: 502 Bad Gateway (https://api.github.com/graphql) — повторите позже"
  ```
  и `makeBadGatewayFailure()` — `return TaskError.Failure(message = PULL_REQUEST_BAD_GATEWAY_MESSAGE)`; `<test>/task/github/IssuesSpec.kt:75` — `shouldThrowWithMessageTest<TaskError.Failure>(PULL_REQUEST_BAD_GATEWAY_MESSAGE) {`.
  `Main.kt` — импорт `io.github.nakulov.standards.task.pause.ThreadPause`; в `runSetup`: `val gitHub = GitHub(shell, pause = ThreadPause())`; в `makeCommands` вместо `:149–150` и `:153`:
  ```kotlin
      val pause = ThreadPause()
      val gitHub = GitHub(shell, pause)
  ```
  ```kotlin
      val board = Board(gitHub, pause = { millis: Long -> pause.sleep(millis) })
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*' :scripts:test --tests '*IssuesSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится (иначе ⚠️ стоп)
- [x] 6. Коммит — тест и код вместе

### Задача 6а: спека `ThreadPause`
- Создать: `<adapters-test>/task/pause/ThreadPauseSpec.kt`, `ThreadPauseSpecData.kt`
- Изменить: `<adapters>/task/pause/ThreadPause.kt` — KDoc без «проверяется запуском `task`, не спекой»

- [x] 1. Тест: `<adapters-test>/task/pause/ThreadPauseSpecData.kt` (константа и ожидаемое — в данных, KT-TEST-2, KT-TEST-5, KT-TEST-6):
  ```kotlin
  package io.github.nakulov.standards.task.pause

  import kotlin.time.Duration
  import kotlin.time.Duration.Companion.milliseconds

  const val PAUSE_MILLIS = 50L

  fun makePauseDuration(): Duration {
      return PAUSE_MILLIS.milliseconds
  }
  ```
  `<adapters-test>/task/pause/ThreadPauseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pause

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
  import kotlin.time.TimeSource

  class ThreadPauseSpec : BehaviorSpec({
      given(name = "пауза потоком") {
          `when` {
              val mark = TimeSource.Monotonic.markNow()
              ThreadPause().sleep(millis = PAUSE_MILLIS)
              val elapsed = mark.elapsedNow()
              then {
                  elapsed shouldBeGreaterThanOrEqualTo makePauseDuration()
              }
          }
      }
  })
  ```
- [x] 2. Тест ловит поломку: временно сделать тело `ThreadPause.sleep` пустым — `./gradlew :adapters:test --tests '*ThreadPauseSpec*'` падает; вернуть тело
- [x] 3. Код: логика не нужна — класс есть (задача 5); `<adapters>/task/pause/ThreadPause.kt` — KDoc, класс теперь проверяется спекой:
  ```kotlin
  /**
   * Пауза потоком — настоящее ожидание.
   */
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*ThreadPauseSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] `GitHub` в `:adapters`, пауза — `Pause`; спека не ждёт
- [x] Крайние случаи: 502 дважды, 404 без повтора, запись без повтора, пустой список, запрос без `$endCursor` — в спеке
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: задачи и PR в `:adapters`
**Объём:** `Issues`, `IssueInfo`, `PullRequests`, `PullRequest` и их спеки в `:adapters`; ≈ 8 файлов

### Задача 7: `Issues`, `IssueInfo`, `PullRequest` в `:adapters`
- Перенести: `<main>/task/github/Issues.kt`, `IssueInfo.kt`, `PullRequest.kt` → `<adapters>/task/github/` — `Issues.pullRequest()` возвращает `PullRequest`, без него `:adapters` не соберётся (`:adapters` от `:scripts` не зависит)
- Перенести: `<test>/task/github/IssuesSpec.kt`, `IssuesSpecData.kt` → `<adapters-test>/task/github/`

- [x] 1. Падающий тест: `git mv` обеих спек в `<adapters-test>/task/github/`; `IssuesSpecData.kt` целиком (функции-константы — константы, числа — константы, `PULL_REQUEST_BAD_GATEWAY_MESSAGE` удалена — в пакете есть `BAD_GATEWAY_MESSAGE` из `GitHubSpecData`):
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.cli.TaskError

  const val ISSUE = 13
  const val PARENT = 14
  const val BLOCKER = 8
  const val OPEN_BLOCKER = 3
  const val CREATED_ISSUE = 40
  const val CREATED_PLAIN_ISSUE = 41
  const val STATE_JQ = "[.state, ([.labels[].name] | join(\",\"))] | @tsv"
  const val BLOCKERS_PATH = "repos/{owner}/{repo}/issues/13/dependencies/blocked_by"
  const val BLOCKERS_JQ = ".[] | select(.state == \"open\") | .number"
  const val BRANCH = "task/13-x"

  fun makeStateArgs(): List<String> {
      return listOf("issue", "view", "13", "--json", "state,labels", "--jq", STATE_JQ)
  }

  fun makeNodeIdArgs(): List<String> {
      return listOf("issue", "view", "13", "--json", "id", "--jq", ".id")
  }

  fun makeDatabaseIdArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/issues/13", "--jq", ".id")
  }

  fun makePullRequestArgs(): List<String> {
      return listOf("pr", "view", "task/13-x", "--json", "number,state", "--jq", "[.number, .state] | @tsv")
  }

  fun makeOpenTaskInfo(): IssueInfo {
      return IssueInfo(number = ISSUE, open = true, type = "type:task", openBlockers = listOf(OPEN_BLOCKER, BLOCKER))
  }

  fun makeClosedUntypedInfo(): IssueInfo {
      return IssueInfo(number = ISSUE, open = false, type = null, openBlockers = emptyList())
  }

  fun makeBlockedBy(): List<Int> {
      return listOf(ISSUE, BLOCKER)
  }

  fun makeNoPullRequestFailure(): TaskError.Failure {
      return TaskError.Failure(message = "gh: no pull requests found for branch \"task/13-x\"")
  }

  fun makeBadGatewayFailure(): TaskError.Failure {
      return TaskError.Failure(message = BAD_GATEWAY_MESSAGE)
  }

  fun makeCreateIssueArgs(): List<String> {
      return listOf(
          "issue",
          "create",
          "--title",
          "Задача",
          "--body",
          "Тело",
          "--label",
          "type:task",
          "--parent",
          "14",
          "--blocked-by",
          "13,8",
      )
  }

  fun makeCreatePlainIssueArgs(): List<String> {
      return listOf("issue", "create", "--title", "Задача", "--body", "Тело", "--label", "type:bug")
  }

  fun makeBodyArgs(): List<String> {
      return listOf("issue", "view", "13", "--json", "body", "--jq", ".body")
  }

  fun makeEditBodyArgs(): List<String> {
      return listOf("issue", "edit", "13", "--body", "Новое тело")
  }
  ```
  `IssuesSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class IssuesSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val issues = Issues(gitHub)

      shouldReturnTest(makeOpenTaskInfo()) {
          every { gitHub.read(makeStateArgs()) } returns "OPEN\tprocess,type:task"
          every { gitHub.listRest(path = BLOCKERS_PATH, jq = BLOCKERS_JQ) } returns listOf("3", "8")
          issues.info(number = ISSUE)
      }

      shouldReturnTest(makeClosedUntypedInfo()) {
          every { gitHub.read(makeStateArgs()) } returns "CLOSED\t"
          every { gitHub.listRest(path = BLOCKERS_PATH, jq = BLOCKERS_JQ) } returns emptyList()
          issues.info(number = ISSUE)
      }

      shouldReturnTest(expected = CREATED_ISSUE) {
          every { gitHub.write(makeCreateIssueArgs()) } returns "https://github.com/owner/repo/issues/40"
          issues.create(
              title = "Задача",
              body = "Тело",
              label = "type:task",
              parent = PARENT,
              blockedBy = makeBlockedBy(),
          )
      }

      shouldReturnTest(expected = CREATED_PLAIN_ISSUE) {
          every { gitHub.write(makeCreatePlainIssueArgs()) } returns "https://github.com/owner/repo/issues/41"
          issues.create(
              title = "Задача",
              body = "Тело",
              label = "type:bug",
              parent = null,
              blockedBy = emptyList(),
          )
      }

      shouldReturnTest(expected = "9013") {
          every { gitHub.read(makeDatabaseIdArgs()) } returns "9013"
          issues.databaseId(number = ISSUE)
      }

      shouldReturnTest(expected = "I_kwDOissue13") {
          every { gitHub.read(makeNodeIdArgs()) } returns "I_kwDOissue13"
          issues.nodeId(number = ISSUE)
      }

      shouldReturnTest(expected = "Тело задачи") {
          every { gitHub.read(makeBodyArgs()) } returns "Тело задачи"
          issues.body(number = ISSUE)
      }

      shouldReturnTest(Unit) {
          every { gitHub.write(makeEditBodyArgs()) } returns "https://github.com/owner/repo/issues/13"
          issues.editBody(number = ISSUE, body = "Новое тело")
      }

      shouldReturnTest(PullRequest(number = 30, merged = true)) {
          every { gitHub.read(makePullRequestArgs()) } returns "30\tMERGED"
          issues.pullRequest(BRANCH)
      }

      shouldReturnTest(PullRequest(number = 31, merged = false)) {
          every { gitHub.read(makePullRequestArgs()) } returns "31\tOPEN"
          issues.pullRequest(BRANCH)
      }

      shouldReturnTest(expected = null) {
          every { gitHub.read(makePullRequestArgs()) } throws makeNoPullRequestFailure()
          issues.pullRequest(BRANCH)
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = BAD_GATEWAY_MESSAGE) {
          every { gitHub.read(makePullRequestArgs()) } throws makeBadGatewayFailure()
          issues.pullRequest(BRANCH)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — падает: `Unresolved reference 'Issues'`, `'IssueInfo'`, `'PullRequest'` (код ещё в `:scripts`, а `:adapters` от него не зависит)
- [x] 3. Минимальный код: `git mv` `Issues.kt`, `IssueInfo.kt`, `PullRequest.kt` в `<adapters>/task/github/`; `IssueInfo.kt` и `PullRequest.kt` без изменений; `Issues.kt` целиком (константы — на верхний уровень файла, KT-CLASS-1; `editBody` одной строкой; цепочки по KT-FMT-2):
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.standards.task.cli.TaskError

  private const val STATE_AND_LABELS = "[.state, ([.labels[].name] | join(\",\"))] | @tsv"
  private const val NUMBER_AND_STATE = "[.number, .state] | @tsv"
  private const val NO_PR = "no pull requests found"
  private const val TAB = "\t"

  /**
   * Чтение задач и PR текущего репозитория через `gh` (`{owner}/{repo}` подставляет сам `gh`).
   */
  class Issues(
      private val gitHub: GitHub,
  ) {

      fun info(number: Int): IssueInfo {
          val fields = gitHub.read(
              args = listOf("issue", "view", "$number", "--json", "state,labels", "--jq", STATE_AND_LABELS),
          ).split(TAB)
          val blockers = gitHub.listRest(
              path = "repos/{owner}/{repo}/issues/$number/dependencies/blocked_by",
              jq = ".[] | select(.state == \"open\") | .number",
          )
          val type = fields.last()
              .split(",")
              .firstOrNull { label -> label.startsWith(prefix = "type:") }
          return IssueInfo(
              number = number,
              open = fields.first() == "OPEN",
              type = type,
              openBlockers = blockers.map { blocker -> blocker.toInt() },
          )
      }

      /**
       * Новая задача с меткой типа: `gh issue create --template` нельзя сочетать с готовым телом, поэтому метка ставится
       * явно. Возвращает номер задачи.
       */
      fun create(
          title: String,
          body: String,
          label: String,
          parent: Int?,
          blockedBy: List<Int>,
      ): Int {
          val parentLink = if (parent == null) emptyList() else listOf("--parent", "$parent")
          val blockers = blockedBy.joinToString(separator = ",")
          val blockerLinks = if (blockedBy.isEmpty()) emptyList() else listOf("--blocked-by", blockers)
          val args = listOf("issue", "create", "--title", title, "--body", body, "--label", label)
          val url = gitHub.write(args = args + parentLink + blockerLinks)
          return url.lines()
              .last()
              .substringAfterLast(delimiter = "/")
              .toInt()
      }

      /** Числовой id задачи — для REST-добавления на доску. */
      fun databaseId(number: Int): String {
          return gitHub.read(args = listOf("api", "repos/{owner}/{repo}/issues/$number", "--jq", ".id"))
      }

      /** Глобальный id задачи — для GraphQL-запросов доски. */
      fun nodeId(number: Int): String {
          return gitHub.read(args = listOf("issue", "view", "$number", "--json", "id", "--jq", ".id"))
      }

      /** Тело задачи — для частей плана. */
      fun body(number: Int): String {
          return gitHub.read(args = listOf("issue", "view", "$number", "--json", "body", "--jq", ".body"))
      }

      fun editBody(number: Int, body: String) {
          gitHub.write(args = listOf("issue", "edit", "$number", "--body", body))
      }

      /** Последний PR ветки или `null`, если PR нет. */
      fun pullRequest(branch: String): PullRequest? {
          val fields = readPullRequest(branch) ?: return null
          return PullRequest(number = fields.first().toInt(), merged = fields.last() == "MERGED")
      }

      private fun readPullRequest(branch: String): List<String>? {
          val args = listOf("pr", "view", branch, "--json", "number,state", "--jq", NUMBER_AND_STATE)
          return try {
              gitHub.read(args)
                  .split(TAB)
          } catch (error: TaskError.Failure) {
              if (NO_PR !in error.message.orEmpty()) throw error
              null
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*IssuesSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 8: `PullRequests` в `:adapters`
- Перенести: `<main>/task/github/PullRequests.kt` → `<adapters>/task/github/` — `PullRequest.kt` уже перенесён задачей 7
- Перенести: `<test>/task/github/PullRequestsSpec.kt`, `PullRequestsSpecData.kt` → `<adapters-test>/task/github/`

- [x] 1. Падающий тест: `git mv` обеих спек; `PullRequestsSpecData.kt` — функции-константы `makePullUrl`, `makeCreateOutput` → константы:
  ```kotlin
  package io.github.nakulov.standards.task.github

  const val PULL_URL = "https://github.com/owner/repo/pull/32"
  const val PR_LINK_JQ = ".body | split(\"\\n\") | map(sub(\"\\r$\"; \"\")) | " +
      "map(select(test(\"^(Closes|Part of) #[0-9]+$\"))) | .[0] // \"\""

  /** `gh pr create` перед ссылкой может напечатать служебные строки. */
  const val CREATE_OUTPUT = "Warning: 1 uncommitted change\nhttps://github.com/owner/repo/pull/32"

  fun makeCreateDraftArgs(): List<String> {
      return listOf(
          "pr",
          "create",
          "--base",
          "dev",
          "--head",
          "task/13-x",
          "--title",
          "Заголовок",
          "--body",
          "Тело",
          "--draft",
      )
  }

  fun makeCreateArgs(): List<String> {
      return listOf("pr", "create", "--base", "dev", "--head", "long/13-x", "--title", "Заголовок", "--body", "Тело")
  }

  fun makePrEditArgs(): List<String> {
      return listOf("pr", "edit", "task/13-x", "--title", "Заголовок", "--body", "Тело")
  }

  fun makeReadyArgs(): List<String> {
      return listOf("pr", "ready", "task/13-x")
  }

  fun makeLinkArgs(): List<String> {
      return listOf("pr", "view", "task/13-x", "--json", "body", "--jq", PR_LINK_JQ)
  }
  ```
  Константы данных спек не повторяют имена приватных констант рабочего кода того же пакета (`LINK_JQ` в `PullRequests.kt`, `RETRY_PAUSE_MS` в `GitHub.kt`, `VISIBILITY_PAUSE_MS` в `Board.kt`): одно имя в двух местах читается как одно значение.
  `PullRequestsSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class PullRequestsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub>()
      val pullRequests = PullRequests(gitHub)

      shouldReturnTest(expected = PULL_URL) {
          every { gitHub.write(makeCreateDraftArgs()) } returns CREATE_OUTPUT
          pullRequests.create(
              base = "dev",
              head = "task/13-x",
              title = "Заголовок",
              body = "Тело",
              draft = true,
          )
      }

      shouldReturnTest(expected = PULL_URL) {
          every { gitHub.write(makeCreateArgs()) } returns PULL_URL
          pullRequests.create(
              base = "dev",
              head = "long/13-x",
              title = "Заголовок",
              body = "Тело",
              draft = false,
          )
      }

      shouldReturnTest(expected = PULL_URL) {
          every { gitHub.write(makePrEditArgs()) } returns PULL_URL
          pullRequests.edit(head = "task/13-x", title = "Заголовок", body = "Тело")
      }

      shouldReturnTest(expected = "Part of #13") {
          every { gitHub.read(makeLinkArgs()) } returns "Part of #13"
          pullRequests.link(head = "task/13-x")
      }

      given(name = "из черновика") {
          every { gitHub.write(makeReadyArgs()) } returns ""
          `when` {
              pullRequests.ready(head = "task/13-x")
              then {
                  verifySequence { gitHub.write(makeReadyArgs()) }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PullRequestsSpec*'` — падает: `Unresolved reference 'PullRequests'`
- [x] 3. Минимальный код: `git mv` `PullRequests.kt` в `<adapters>/task/github/`; `PullRequests.kt` — константа на верхний уровень файла (KT-CLASS-1), остальное без изменений:
  ```kotlin
  package io.github.nakulov.standards.task.github

  private const val LINK_JQ = ".body | split(\"\\n\") | map(sub(\"\\r$\"; \"\")) | " +
      "map(select(test(\"^(Closes|Part of) #[0-9]+$\"))) | .[0] // \"\""

  /**
   * Запись PR через `gh`: создать, обновить, перевести из черновика. Ссылку на PR `gh` печатает сам.
   */
  class PullRequests(
      private val gitHub: GitHub,
  ) {

      fun create(
          base: String,
          head: String,
          title: String,
          body: String,
          draft: Boolean,
      ): String {
          val args = listOf("pr", "create", "--base", base, "--head", head, "--title", title, "--body", body)
          return url(output = gitHub.write(args = if (draft) args + "--draft" else args))
      }

      fun edit(
          head: String,
          title: String,
          body: String,
      ): String {
          return url(output = gitHub.write(args = listOf("pr", "edit", head, "--title", title, "--body", body)))
      }

      fun ready(head: String) {
          gitHub.write(args = listOf("pr", "ready", head))
      }

      /**
       * Связь с задачей из тела PR — строка `Closes #N` или `Part of #N` в любом месте: первой строкой мог быть
       * комментарий шаблона, тело правят и в вебе; нет связи — пустая строка.
       */
      fun link(head: String): String {
          return gitHub.read(args = listOf("pr", "view", head, "--json", "body", "--jq", LINK_JQ))
      }

      private fun url(output: String): String {
          return output.lines()
              .last()
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PullRequestsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится (иначе ⚠️ стоп)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] `Issues`, `PullRequests`, `IssueInfo`, `PullRequest` и данные их спек в `:adapters`; команды `:scripts` не менялись (`git diff --stat dev -- scripts/src/main/kotlin/io/github/nakulov/standards/task/command` пуст)
- [x] Крайние случаи: нет PR — `null`; сбой `gh` — ошибка дальше; задача без типа и блокеров — в спеке
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: доска в `:adapters`
**Объём:** `Board`, `BoardItem` и спека в `:adapters`, `Board` с `Pause`; ≈ 5 файлов

### Задача 9: `Board`, `BoardItem` в `:adapters`
- Перенести: `<main>/task/board/Board.kt`, `BoardItem.kt` → `<adapters>/task/board/`
- Перенести: `<test>/task/board/BoardSpec.kt`, `BoardSpecData.kt` → `<adapters-test>/task/board/`
- Изменить: `<app>/task/cli/Main.kt` — `Board(gitHub, pause)`

- [x] 1. Падающий тест: `git mv` обеих спек; `BoardSpecData.kt` целиком (функции-константы — константы; одиночный `listOf` — с именем `element`):
  ```kotlin
  package io.github.nakulov.standards.task.board

  const val ISSUE = 13
  const val NODE_ID = "I_issue13"
  const val DATABASE_ID = "9013"
  const val ITEMS_PATH = "users/owner/projectsV2/10/items"
  const val NODE_IDS_JQ = ".[].node_id"
  const val VISIBILITY_PAUSE = 2000L
  const val MISSING_STATUS_MESSAGE =
      "на доске нет статуса «Testing» — статусы по стандарту: Backlog, Groomed, In progress, In review, Done"
  const val INVISIBLE_MESSAGE = "#13 добавлена, но не видна в списке доски — проверьте доску вручную"
  const val NO_BOARD_MESSAGE = "у репозитория нет связанной доски — свяжите с репозиторием одну доску"
  const val NOT_ON_BOARD_MESSAGE = "#13 не на доске — добавьте её на доску проекта"
  const val SEVERAL_BOARDS_MESSAGE = "#13 на нескольких досках"
  const val FORBIDDEN_MESSAGE = "gh: HTTP 403"

  fun makeVariables(): Map<String, String> {
      return mapOf("id" to "I_issue13")
  }

  fun makeItemRows(): List<String> {
      return listOf(
          element = "PVTI_13\tPVT_10\tPVTSSF_status\tGroomed\tBacklog=b1;Groomed=g1;In progress=p1;In review=r1;Done=d1",
      )
  }

  fun makeTwoRows(): List<String> {
      return listOf(
          "PVTI_13\tPVT_10\tPVTSSF_status\tGroomed\tGroomed=g1",
          "PVTI_13b\tPVT_8\tPVTSSF_other\tBacklog\tBacklog=b2",
      )
  }

  fun makeProjectRows(): List<String> {
      return listOf(element = "users/owner\t10")
  }

  fun makeHiddenItems(): List<String> {
      return listOf(element = "PVTI_1")
  }

  fun makeVisibleItems(): List<String> {
      return listOf("PVTI_1", "PVTI_13")
  }

  fun makeItem(): BoardItem {
      return BoardItem(
          id = "PVTI_13",
          projectId = "PVT_10",
          fieldId = "PVTSSF_status",
          status = "Groomed",
          options = mapOf(
              "Backlog" to "b1",
              "Groomed" to "g1",
              "In progress" to "p1",
              "In review" to "r1",
              "Done" to "d1",
          ),
      )
  }

  fun makeMoveArgs(): List<String> {
      return listOf(
          "project",
          "item-edit",
          "--id",
          "PVTI_13",
          "--project-id",
          "PVT_10",
          "--field-id",
          "PVTSSF_status",
          "--single-select-option-id",
          "p1",
      )
  }

  fun makeRepoArgs(): List<String> {
      return listOf("repo", "view", "--json", "owner,name", "--jq", ".owner.login + \"\\t\" + .name")
  }

  fun makeRepoVariables(): Map<String, String> {
      return mapOf("owner" to "owner", "name" to "repo")
  }

  fun makeAddArgs(): List<String> {
      return listOf("api", "--method", "POST", "users/owner/projectsV2/10/items", "-f", "type=Issue", "-F", "id=9013")
  }
  ```
  `BoardSpec.kt` целиком (заглушки верхнего уровня — в блоке мока, KT-KIT-13; `Pause`):
  ```kotlin
  package io.github.nakulov.standards.task.board

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.pause.Pause
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.justRun
  import io.mockk.mockk
  import io.mockk.verifySequence

  class BoardSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val gitHub = mockk<GitHub> {
          every { read(makeRepoArgs()) } returns "owner\trepo"
          every { listGraphql(query = any(), jq = any(), variables = makeRepoVariables()) } returns makeProjectRows()
      }
      val pause = mockk<Pause> {
          justRun { sleep(millis = any()) }
      }
      val board = Board(gitHub, pause)

      shouldReturnTest(makeItem()) {
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
          board.item(issue = ISSUE, nodeId = NODE_ID)
      }

      shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns emptyList()
          board.item(issue = ISSUE, nodeId = NODE_ID)
      }

      shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_BOARDS_MESSAGE) {
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeTwoRows()
          board.item(issue = ISSUE, nodeId = NODE_ID)
      }

      given(name = "смена статуса по имени") {
          every { gitHub.write(makeMoveArgs()) } returns ""
          `when` {
              board.move(item = makeItem(), status = Board.IN_PROGRESS)
              then {
                  verifySequence { gitHub.write(makeMoveArgs()) }
              }
          }
      }

      given(name = "добавление: видна с первой проверки") {
          every { gitHub.write(makeAddArgs()) } returns ""
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
          every { gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ) } returns makeVisibleItems()
          `when` {
              val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
              then {
                  item shouldBe makeItem()
                  verifySequence {
                      gitHub.read(makeRepoArgs())
                      gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables())
                      gitHub.write(makeAddArgs())
                      gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables())
                      gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                  }
              }
          }
      }

      given(name = "добавление: задача уже на доске, видна с третьей проверки") {
          every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = "gh: HTTP 422")
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
          every {
              gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
          } returnsMany listOf(makeHiddenItems(), makeHiddenItems(), makeVisibleItems())
          `when` {
              val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
              then {
                  item shouldBe makeItem()
                  verifySequence {
                      gitHub.read(makeRepoArgs())
                      gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables())
                      gitHub.write(makeAddArgs())
                      gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables())
                      gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                      pause.sleep(millis = VISIBILITY_PAUSE)
                      gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                      pause.sleep(millis = VISIBILITY_PAUSE)
                      gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                  }
              }
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = INVISIBLE_MESSAGE) {
          every { gitHub.write(makeAddArgs()) } returns ""
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
          every { gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ) } returns makeHiddenItems()
          board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = FORBIDDEN_MESSAGE) {
          every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = FORBIDDEN_MESSAGE)
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns emptyList()
          board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
      }

      shouldThrowWithMessageTest<TaskError.Refusal>(message = NO_BOARD_MESSAGE) {
          every { gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables()) } returns emptyList()
          board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = MISSING_STATUS_MESSAGE) {
          board.move(item = makeItem(), status = "Testing")
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — падает: `Unresolved reference 'Board'` — пропущен в попытке 1: код записан до красного прогона
- [x] 3. Минимальный код: `git mv` `Board.kt`, `BoardItem.kt` в `<adapters>/task/board/`; `BoardItem.kt` без изменений; `Board.kt` целиком (`Pause`; разбор строки без деструктуризации на пять; сигнатуры с двумя параметрами — одной строкой; `companion object` первым, `move` до приватных функций — KT-CLASS-4/5; приватные константы — на верхний уровень):
  ```kotlin
  package io.github.nakulov.standards.task.board

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.pause.Pause

  private const val VISIBILITY_CHECKS = 3
  private const val VISIBILITY_PAUSE_MS = 2000L
  private const val ITEM_IDS = 3
  private const val TAB = "\t"
  private const val OPTION_SEPARATOR = "="
  private const val REPO_JQ = ".owner.login + \"\\t\" + .name"
  private const val PROJECTS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
      "repository(owner:\$owner,name:\$name){projectsV2(first:20,after:\$endCursor){nodes{number " +
      "owner{__typename ... on User{login} ... on Organization{login}}} pageInfo{hasNextPage endCursor}}}}"
  private const val PROJECTS_JQ = ".data.repository.projectsV2.nodes[] | [(if .owner.__typename == " +
      "\"Organization\" then \"orgs\" else \"users\" end) + \"/\" + .owner.login, (.number | tostring)] | @tsv"
  private const val ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
      "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
      "... on ProjectV2SingleSelectField{id options{id name}}}} fieldValueByName(name:\"Status\"){" +
      "... on ProjectV2ItemFieldSingleSelectValue{name}}} pageInfo{hasNextPage endCursor}}}}}"
  private const val ITEMS_JQ = ".data.node.projectItems.nodes[] | [.id, .project.id, .project.field.id, " +
      "(.fieldValueByName.name // \"\"), ([.project.field.options[] | .name + \"=\" + .id] | join(\";\"))] | @tsv"

  /**
   * Доска задачи. Поле Status и его варианты ищутся по именам из стандарта, id нигде не хранятся. Доска новой задачи —
   * единственная доска, связанная с репозиторием.
   */
  class Board(
      private val gitHub: GitHub,
      private val pause: Pause,
  ) {

      companion object {

          const val BACKLOG = "Backlog"
          const val GROOMED = "Groomed"
          const val IN_PROGRESS = "In progress"
          const val IN_REVIEW = "In review"
          const val DONE = "Done"
          val STATUSES = listOf(BACKLOG, GROOMED, IN_PROGRESS, IN_REVIEW, DONE)
      }

      /** Элемент задачи [issue] с глобальным id [nodeId]; задача должна быть ровно на одной доске. */
      fun item(issue: Int, nodeId: String): BoardItem {
          val rows = gitHub.listGraphql(query = ITEMS_QUERY, jq = ITEMS_JQ, variables = mapOf("id" to nodeId))
          if (rows.size != 1) {
              val reason = if (rows.isEmpty()) "не на доске — добавьте её на доску проекта" else "на нескольких досках"
              throw TaskError.Refusal(message = "#$issue $reason")
          }
          val fields = rows.first()
              .split(TAB)
          val (id, projectId, fieldId) = fields.take(n = ITEM_IDS)
          val (status, options) = fields.drop(n = ITEM_IDS)
          return BoardItem(
              id = id,
              projectId = projectId,
              fieldId = fieldId,
              status = status,
              options = parseOptions(text = options),
          )
      }

      /**
       * Добавить задачу на доску репозитория через REST — GraphQL-добавление оставляло элемент невидимым в списке доски —
       * и убедиться, что она видна в списке. Задача уже на доске (автодобавление подзадач) — не ошибка.
       */
      fun add(
          issue: Int,
          databaseId: String,
          nodeId: String,
      ): BoardItem {
          val items = itemsPath()
          val addError = try {
              gitHub.write(args = listOf("api", "--method", "POST", items, "-f", "type=Issue", "-F", "id=$databaseId"))
              null
          } catch (error: TaskError.Failure) {
              error
          }
          val item = try {
              item(issue, nodeId)
          } catch (refusal: TaskError.Refusal) {
              throw addError ?: refusal
          }
          if (!isVisible(items, itemId = item.id)) {
              throw TaskError.Failure(message = "#$issue добавлена, но не видна в списке доски — проверьте доску вручную")
          }
          return item
      }

      fun move(item: BoardItem, status: String) {
          val standard = STATUSES.joinToString(separator = ", ")
          val option = item.options[status]
              ?: throw TaskError.Failure(message = "на доске нет статуса «$status» — статусы по стандарту: $standard")
          gitHub.write(
              args = listOf(
                  "project",
                  "item-edit",
                  "--id",
                  item.id,
                  "--project-id",
                  item.projectId,
                  "--field-id",
                  item.fieldId,
                  "--single-select-option-id",
                  option,
              ),
          )
      }

      private fun itemsPath(): String {
          val repository = gitHub.read(args = listOf("repo", "view", "--json", "owner,name", "--jq", REPO_JQ))
          val (owner, name) = repository.split(TAB)
          val rows = gitHub.listGraphql(
              query = PROJECTS_QUERY,
              jq = PROJECTS_JQ,
              variables = mapOf("owner" to owner, "name" to name),
          )
          if (rows.size != 1) {
              val reason = if (rows.isEmpty()) "нет связанной доски" else "несколько связанных досок"
              throw TaskError.Refusal(message = "у репозитория $reason — свяжите с репозиторием одну доску")
          }
          val (ownerPath, number) = rows.first()
              .split(TAB)
          return "$ownerPath/projectsV2/$number/items"
      }

      private fun isVisible(items: String, itemId: String): Boolean {
          repeat(times = VISIBILITY_CHECKS) { attempt ->
              if (itemId in gitHub.listRest(path = items, jq = ".[].node_id")) {
                  return true
              }
              if (attempt < VISIBILITY_CHECKS - 1) {
                  pause.sleep(VISIBILITY_PAUSE_MS)
              }
          }
          return false
      }

      private fun parseOptions(text: String): Map<String, String> {
          return text.split(";")
              .associate { option ->
                  option.substringBefore(OPTION_SEPARATOR) to option.substringAfter(OPTION_SEPARATOR)
              }
      }
  }
  ```
  `Main.kt` — в `makeCommands`: `val board = Board(gitHub, pause)`.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*BoardSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится (иначе ⚠️ стоп)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] `Board` в `:adapters`, пауза — `Pause`; `StartCommandSpecData` своя `makeItem(status)` не задета
- [x] Крайние случаи: не на доске, на нескольких досках, нет связанной доски, нет статуса, видна с третьей проверки, не видна — в спеке
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 6: чтение репозитория и ветки git
**Объём:** `GitCommand`, `GitRepository`, `GitBranches`, `GitBranchBase` и их спеки в `:adapters`; `Git.kt` в `:scripts` не меняется; ≈ 8 файлов

### Задача 10: `GitCommand`
- Создать: `<adapters>/task/git/GitCommand.kt` — запуск `git` и ошибка
- Создать: `<adapters-test>/task/git/GitCommandSpec.kt`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitCommandSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import io.github.nakulov.standards.task.shell.ShellResult
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class GitCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val shell = mockk<Shell>()
      val command = GitCommand(shell)

      shouldReturnTest(expected = "abc123") {
          every { shell.run(command = listOf("git", "rev-parse", "HEAD")) } returns
              ShellResult(code = 0, out = "abc123\n", err = "")
          command.read(args = listOf("rev-parse", "HEAD"))
      }

      shouldReturnTest(expected = "abc123") {
          every { shell.run(command = listOf("git", "-C", "/repo/.worktrees/x", "rev-parse", "HEAD")) } returns
              ShellResult(code = 0, out = "abc123\n", err = "")
          command.readIn(path = "/repo/.worktrees/x", args = listOf("rev-parse", "HEAD"))
      }

      shouldReturnTest(expected = listOf("a.txt", "b.txt")) {
          every { shell.run(command = listOf("git", "ls-files")) } returns
              ShellResult(code = 0, out = "a.txt\n\nb.txt\n", err = "")
          command.readLines(args = listOf(element = "ls-files"))
      }

      shouldReturnTest(expected = listOf(element = "local.properties")) {
          every { shell.run(command = listOf("git", "-C", "/copy", "ls-files")) } returns
              ShellResult(code = 0, out = "local.properties\n", err = "")
          command.readLinesIn(path = "/copy", args = listOf(element = "ls-files"))
      }

      shouldReturnTest(expected = ShellResult(code = 1, out = "", err = "")) {
          every { shell.run(command = listOf("git", "merge", "dev")) } returns ShellResult(code = 1, out = "", err = "")
          command.execute(args = listOf("merge", "dev"))
      }

      withGivens(
          nameFn = { given -> "ссылка ${given.arg1}" },
          case(arg1 = "refs/heads/dev", arg2 = 0, arg3 = true),
          case(arg1 = "refs/heads/gone", arg2 = 1, arg3 = false),
      ) { ref, code, expected ->
          shouldReturnTest(expected) {
              every { shell.run(command = listOf("git", "rev-parse", "--verify", "--quiet", ref)) } returns
                  ShellResult(code = code, out = "", err = "")
              command.hasRef(ref)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = "git switch: fatal: invalid reference: dev") {
          every { shell.run(command = listOf("git", "switch", "dev")) } returns
              ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\nhint: …\n")
          command.read(args = listOf("switch", "dev"))
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = "git switch: fatal: invalid reference: dev") {
          every { shell.run(command = listOf("git", "-C", "/copy", "switch", "dev")) } returns
              ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\n")
          command.readIn(path = "/copy", args = listOf("switch", "dev"))
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitCommandSpec*'` — падает: `Unresolved reference 'GitCommand'`
- [x] 3. Минимальный код: `<adapters>/task/git/GitCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import io.github.nakulov.standards.task.shell.ShellResult

  private const val GIT = "git"
  private const val IN_DIRECTORY = "-C"

  /**
   * Запуск `git` для частей git: ошибка — [TaskError.Failure] с именем команды и первой строкой stderr.
   */
  class GitCommand(
      private val shell: Shell,
  ) {

      /** Вывод `git [args]` без пробелов по краям; код не 0 — [TaskError.Failure]. */
      fun read(args: List<String>): String {
          return output(args, result = execute(args))
      }

      /** `git -C [path]`: ошибка называет команду, а не `-C`. */
      fun readIn(path: String, args: List<String>): String {
          return output(args, result = execute(args = listOf(IN_DIRECTORY, path) + args))
      }

      /** Непустые строки вывода [read]. */
      fun readLines(args: List<String>): List<String> {
          return lines(text = read(args))
      }

      /** Непустые строки вывода [readIn]. */
      fun readLinesIn(path: String, args: List<String>): List<String> {
          return lines(text = readIn(path, args))
      }

      /** Результат как есть — для команд, у которых код не 0 — ответ, а не сбой. */
      fun execute(args: List<String>): ShellResult {
          return shell.run(command = listOf(GIT) + args)
      }

      fun hasRef(ref: String): Boolean {
          return execute(args = listOf("rev-parse", "--verify", "--quiet", ref)).code == 0
      }

      private fun output(args: List<String>, result: ShellResult): String {
          if (result.code != 0) {
              val reason = result.err
                  .trim()
                  .lineSequence()
                  .first()
              throw TaskError.Failure(message = "$GIT ${args.first()}: $reason")
          }
          return result.out
              .trim()
      }

      private fun lines(text: String): List<String> {
          return text.lines()
              .filter { line -> line.isNotBlank() }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitCommandSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 11: `GitRepository`
- Создать: `<adapters>/task/git/GitRepository.kt` — чтение репозитория
- Создать: `<adapters-test>/task/git/GitRepositorySpec.kt`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitRepositorySpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class GitRepositorySpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val repository = GitRepository(command, fileSystem = Jimfs.newFileSystem(Configuration.unix()))

      withGivens(
          nameFn = { given -> "git-dir ${given.arg1}" },
          case(arg1 = "/repo/.git\n/repo/.git", arg2 = false),
          case(arg1 = "/repo/.git/worktrees/x\n/repo/.git", arg2 = true),
      ) { dirs, expected ->
          shouldReturnTest(expected) {
              every {
                  command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-dir", "--git-common-dir"))
              } returns dirs
              repository.isWorktree()
          }
      }

      withGivens(
          nameFn = { given -> "status «${given.arg1}»" },
          case(arg1 = "", arg2 = true),
          case(arg1 = "M a.txt", arg2 = false),
      ) { status, expected ->
          shouldReturnTest(expected) {
              every { command.read(args = listOf("status", "--porcelain")) } returns status
              repository.isClean()
          }
      }

      shouldReturnTest(expected = "/repo") {
          every { command.read(args = listOf("rev-parse", "--show-toplevel")) } returns "/repo"
          repository.root()
      }

      shouldReturnTest(expected = "task/1-x") {
          every { command.read(args = listOf("branch", "--show-current")) } returns "task/1-x"
          repository.currentBranch()
      }

      shouldReturnTest(expected = "/repo/.git") {
          every { command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir")) } returns
              "/repo/.git"
          repository.commonDir()
      }

      shouldReturnTest(expected = "/repo") {
          every { command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir")) } returns
              "/repo/.git"
          repository.mainRoot()
      }

      shouldReturnTest(expected = true) {
          every { command.hasRef(ref = "HEAD") } returns true
          repository.hasCommits()
      }

      shouldReturnTest(expected = listOf(element = "plans/p.md")) {
          every {
              command.readLines(args = listOf("diff", "--name-only", "--diff-filter=A", "origin/dev...HEAD"))
          } returns listOf(element = "plans/p.md")
          repository.addedPaths(base = "origin/dev")
      }

      shouldReturnTest(expected = listOf(element = "src/a.py")) {
          every { command.readLines(args = listOf("ls-files", "--", "*.py")) } returns
              listOf(element = "src/a.py")
          repository.trackedPaths(pattern = "*.py")
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitRepositorySpec*'` — падает: `Unresolved reference 'GitRepository'` — пропущен в попытке 1: код записан до красного прогона
- [x] 3. Минимальный код: `<adapters>/task/git/GitRepository.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import java.nio.file.FileSystem

  /**
   * Чтение репозитория: где он лежит, чистый ли, какая ветка открыта, какие файлы в нём.
   */
  class GitRepository(
      private val command: GitCommand,
      private val fileSystem: FileSystem,
  ) {

      /** Папка — worktree, а не основной клон: `dev` здесь не переключается. */
      fun isWorktree(): Boolean {
          val dirs = command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-dir", "--git-common-dir"))
              .lines()
          return dirs.first() != dirs.last()
      }

      fun isClean(): Boolean {
          return command.read(args = listOf("status", "--porcelain"))
              .isEmpty()
      }

      /** Корень репозитория — от него ищутся шаблоны задач `.github/ISSUE_TEMPLATE/`. */
      fun root(): String {
          return command.read(args = listOf("rev-parse", "--show-toplevel"))
      }

      fun currentBranch(): String {
          return command.read(args = listOf("branch", "--show-current"))
      }

      /** Общий `.git` — у основной папки и всех её worktree один. */
      fun commonDir(): String {
          return command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir"))
      }

      /** Основная папка проекта — и из worktree: там лежат `plans/done/` и `plans/journal/`. */
      fun mainRoot(): String {
          return fileSystem.getPath(commonDir())
              .parent
              .toString()
      }

      /** В репозитории есть хотя бы один коммит (`HEAD` указывает на коммит, а не на нерождённую ветку). */
      fun hasCommits(): Boolean {
          return command.hasRef(ref = "HEAD")
      }

      /** Файлы, добавленные в ветке относительно общего предка с [base]. */
      fun addedPaths(base: String): List<String> {
          return command.readLines(args = listOf("diff", "--name-only", "--diff-filter=A", "$base...HEAD"))
      }

      /** Отслеживаемые файлы по шаблону [pattern] (`*` проходит и через папки) — по ним `setup` узнаёт язык проекта. */
      fun trackedPaths(pattern: String): List<String> {
          return command.readLines(args = listOf("ls-files", "--", pattern))
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitRepositorySpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 12: `GitBranches`
- Создать: `<adapters>/task/git/GitBranches.kt` — локальные ветки
- Создать: `<adapters-test>/task/git/GitBranchesSpec.kt`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitBranchesSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.shell.ShellResult
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitBranchesSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val branches = GitBranches(command)

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "новая ветка от базы без отслеживания",
              arg2 = { git: GitBranches -> git.createBranch(name = "task/1-x", base = "origin/dev") },
              arg3 = listOf("switch", "--quiet", "--create", "task/1-x", "--no-track", "origin/dev"),
          ),
          case(
              arg1 = "переключение на ветку",
              arg2 = { git: GitBranches -> git.switchTo(name = "task/1-x") },
              arg3 = listOf("switch", "--quiet", "task/1-x"),
          ),
          case(
              arg1 = "отсоединение на ссылке",
              arg2 = { git: GitBranches -> git.detach(ref = "origin/dev") },
              arg3 = listOf("switch", "--quiet", "--detach", "origin/dev"),
          ),
          case(
              arg1 = "удаление ветки",
              arg2 = { git: GitBranches -> git.deleteBranch(name = "task/1-x") },
              arg3 = listOf("branch", "--quiet", "-D", "task/1-x"),
          ),
          case(
              arg1 = "ветка на коммит",
              arg2 = { git: GitBranches -> git.moveBranch(branch = "long/7-big", commit = "abc123") },
              arg3 = listOf("update-ref", "refs/heads/long/7-big", "abc123"),
          ),
      ) { _, call, args ->
          every { command.read(args) } returns ""
          `when` {
              call(branches)
              then {
                  verifySequence { command.read(args) }
              }
          }
      }

      given(name = "dev до origin/dev") {
          every { command.read(args = any()) } returns ""
          `when` {
              branches.updateDev()
              then {
                  verifySequence {
                      command.read(args = listOf("switch", "--quiet", "dev"))
                      command.read(args = listOf("merge", "--quiet", "--ff-only", "origin/dev"))
                  }
              }
          }
      }

      shouldReturnTest(expected = true) {
          every { command.hasRef(ref = "refs/heads/dev") } returns true
          branches.hasLocalBranch(name = "dev")
      }

      shouldReturnTest(expected = false) {
          every { command.hasRef(ref = "refs/remotes/origin/task/1-x") } returns false
          branches.hasRemoteBranch(name = "task/1-x")
      }

      withGivens(
          nameFn = { given -> "long-ветка из «${given.arg1}»" },
          case(arg1 = listOf(element = "refs/heads/long/7-big"), arg2 = "long/7-big"),
          case(arg1 = listOf(element = "refs/remotes/origin/long/7-big"), arg2 = "long/7-big"),
          case(arg1 = emptyList(), arg2 = null),
      ) { refs, expected ->
          shouldReturnTest(expected) {
              every {
                  command.readLines(
                      args = listOf(
                          "for-each-ref",
                          "--format=%(refname)",
                          "refs/heads/long/7-*",
                          "refs/remotes/origin/long/7-*",
                      ),
                  )
              } returns refs
              branches.longBranch(issue = 7)
          }
      }

      withGivens(
          nameFn = { given -> "слияние с кодом ${given.arg1}" },
          case(arg1 = 0, arg2 = true),
          case(arg1 = 1, arg2 = false),
      ) { code, expected ->
          shouldReturnTest(expected) {
              every { command.execute(args = listOf("merge", "--quiet", "--no-edit", "origin/dev")) } returns
                  ShellResult(code = code, out = "", err = "")
              branches.merge(ref = "origin/dev")
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitBranchesSpec*'` — падает: `Unresolved reference 'GitBranches'`
- [x] 3. Минимальный код: `<adapters>/task/git/GitBranches.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  private const val HEADS = "refs/heads/"
  private const val REMOTES = "refs/remotes/origin/"
  private const val LONG = "long/"
  private const val SWITCH = "switch"
  private const val QUIET = "--quiet"

  /**
   * Локальные ветки: создать, переключить, удалить, найти long-ветку задачи, слить.
   */
  class GitBranches(
      private val command: GitCommand,
  ) {

      fun hasLocalBranch(name: String): Boolean {
          return command.hasRef(ref = "$HEADS$name")
      }

      fun hasRemoteBranch(name: String): Boolean {
          return command.hasRef(ref = "$REMOTES$name")
      }

      /** Новая ветка от [base] без отслеживания: `push -u` при PR задаст её `origin`. */
      fun createBranch(name: String, base: String) {
          command.read(args = listOf(SWITCH, QUIET, "--create", name, "--no-track", base))
      }

      /** Переключение на существующую ветку; есть только в `origin` — создаётся локальная с отслеживанием. */
      fun switchTo(name: String) {
          command.read(args = listOf(SWITCH, QUIET, name))
      }

      /** Отсоединиться на [ref] — так worktree уходит со своей ветки, не трогая `dev`. */
      fun detach(ref: String) {
          command.read(args = listOf(SWITCH, QUIET, "--detach", ref))
      }

      /** `dev` основного клона — до `origin/dev`, только перемоткой. */
      fun updateDev() {
          command.read(args = listOf(SWITCH, QUIET, "dev"))
          command.read(args = listOf("merge", QUIET, "--ff-only", "origin/dev"))
      }

      /** Удаление с `-D`: после squash ветка не считается слитой, слияние PR проверяет вызывающий. */
      fun deleteBranch(name: String) {
          command.read(args = listOf("branch", QUIET, "-D", name))
      }

      /**
       * Локальная ветка — на [commit] (хеш или ссылка); вызывающий проверил, что это перемотка и ветка нигде не
       * открыта.
       */
      fun moveBranch(branch: String, commit: String) {
          command.read(args = listOf("update-ref", "$HEADS$branch", commit))
      }

      /**
       * Long-ветка задачи [issue] — локальная или только в `origin`; нет — `null`. Нужна `task final` и `task done` из
       * ветки итогового PR `task/<N>-final`.
       */
      fun longBranch(issue: Int): String? {
          val refs = listOf("$HEADS$LONG$issue-*", "$REMOTES$LONG$issue-*")
          return command.readLines(args = listOf("for-each-ref", "--format=%(refname)") + refs)
              .map { line ->
                  line.removePrefix(prefix = HEADS)
                      .removePrefix(prefix = REMOTES)
              }
              .firstOrNull()
      }

      /** Слияние [ref] в текущую ветку; не прошло (конфликт) — `false`, незавершённое слияние остаётся пользователю. */
      fun merge(ref: String): Boolean {
          return command.execute(args = listOf("merge", QUIET, "--no-edit", ref)).code == 0
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitBranchesSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 13: `GitBranchBase`
- Создать: `<adapters>/task/git/GitBranchBase.kt` — база ветки и родство коммитов
- Создать: `<adapters-test>/task/git/GitBranchBaseSpec.kt`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitBranchBaseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.shell.ShellResult
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitBranchBaseSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val base = GitBranchBase(command)

      given(name = "база ветки") {
          every { command.read(args = listOf("config", "branch.task/5-v.task-base", "long/5-v")) } returns ""
          `when` {
              base.setBase(branch = "task/5-v", base = "long/5-v")
              then {
                  verifySequence { command.read(args = listOf("config", "branch.task/5-v.task-base", "long/5-v")) }
              }
          }
      }

      withGivens(
          nameFn = { given -> "config с кодом ${given.arg1}" },
          case(arg1 = 0, arg2 = "long/5-v\n", arg3 = "long/5-v"),
          case(arg1 = 1, arg2 = "", arg3 = null),
      ) { code, out, expected ->
          shouldReturnTest(expected) {
              every { command.execute(args = listOf("config", "--get", "branch.task/5-v.task-base")) } returns
                  ShellResult(code = code, out = out, err = "")
              base.base(branch = "task/5-v")
          }
      }

      withGivens(
          nameFn = { given -> "merge-base с кодом ${given.arg1}" },
          case(arg1 = 0, arg2 = true),
          case(arg1 = 1, arg2 = false),
      ) { code, expected ->
          shouldReturnTest(expected) {
              every { command.execute(args = listOf("merge-base", "--is-ancestor", "task/1-x", "origin/dev")) } returns
                  ShellResult(code = code, out = "", err = "")
              base.isAncestor(ancestor = "task/1-x", descendant = "origin/dev")
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitBranchBaseSpec*'` — падает: `Unresolved reference 'GitBranchBase'` — пропущен: тест и код записаны подряд, красный прогон не выполнен
- [x] 3. Минимальный код: `<adapters>/task/git/GitBranchBase.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  private const val BASE_KEY = "task-base"

  /**
   * База ветки — long-ветка, от которой её начали (`task start --from`), и родство коммитов: куда открывать PR и слита
   * ли ветка.
   */
  class GitBranchBase(
      private val command: GitCommand,
  ) {

      fun setBase(branch: String, base: String) {
          command.read(args = listOf("config", "branch.$branch.$BASE_KEY", base))
      }

      /** База ветки или `null` — тогда PR идёт в `dev`. */
      fun base(branch: String): String? {
          val result = command.execute(args = listOf("config", "--get", "branch.$branch.$BASE_KEY"))
          return result.out
              .trim()
              .takeIf { result.code == 0 }
      }

      fun isAncestor(ancestor: String, descendant: String): Boolean {
          return command.execute(args = listOf("merge-base", "--is-ancestor", ancestor, descendant)).code == 0
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitBranchBaseSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Четыре части git в `:adapters`, каждая ≤ 10 функций и < 250 строк; `Git.kt` `:scripts` не менялся
- [x] Крайние случаи: ошибка `git` с многострочным stderr — первая строка; `-C` не попадает в сообщение; нет long-ветки — `null`; нет базы — `null`
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 7: обмен, коммиты и копии git
**Объём:** `GitRemote`, `GitCommits`, `GitWorktrees` и их спеки в `:adapters`; ≈ 8 файлов

### Задача 14: `GitRemote`
- Создать: `<adapters>/task/git/GitRemote.kt` — обмен с `origin`
- Создать: `<adapters-test>/task/git/GitRemoteSpec.kt`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitRemoteSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitRemoteSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val remote = GitRemote(command)

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "свежий origin",
              arg2 = { git: GitRemote -> git.fetch() },
              arg3 = listOf("fetch", "--prune", "origin"),
          ),
          case(
              arg1 = "ветка в origin с отслеживанием",
              arg2 = { git: GitRemote -> git.push(name = "task/1-x") },
              arg3 = listOf("push", "--quiet", "--set-upstream", "origin", "task/1-x"),
          ),
          case(
              arg1 = "удаление ветки в origin",
              arg2 = { git: GitRemote -> git.deleteRemoteBranch(name = "long/7-big") },
              arg3 = listOf("push", "--quiet", "origin", "--delete", "long/7-big"),
          ),
          case(
              arg1 = "перемотка открытой ветки",
              arg2 = { git: GitRemote -> git.fastForward(name = "dev") },
              arg3 = listOf("merge", "--quiet", "--ff-only", "origin/dev"),
          ),
      ) { _, call, args ->
          every { command.read(args) } returns ""
          `when` {
              call(remote)
              then {
                  verifySequence { command.read(args) }
              }
          }
      }

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "коммит копии в ветку origin",
              arg2 = { git: GitRemote -> git.pushHead(path = "/copy", branch = "task/1-x") },
              arg3 = listOf("push", "--quiet", "origin", "HEAD:refs/heads/task/1-x"),
          ),
          case(
              arg1 = "перемотка в копии",
              arg2 = { git: GitRemote -> git.fastForwardIn(path = "/copy", name = "long/7-big") },
              arg3 = listOf("merge", "--quiet", "--ff-only", "origin/long/7-big"),
          ),
      ) { _, call, args ->
          every { command.readIn(path = "/copy", args) } returns ""
          `when` {
              call(remote)
              then {
                  verifySequence { command.readIn(path = "/copy", args) }
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitRemoteSpec*'` — падает: `Unresolved reference 'GitRemote'` — пропущено: тест и код записаны до первого запуска, красный прогон не делался
- [x] 3. Минимальный код: `<adapters>/task/git/GitRemote.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  private const val ORIGIN = "origin"
  private const val QUIET = "--quiet"

  /**
   * Обмен с `origin`: получить, отправить, удалить ветку, перемотать до `origin`.
   */
  class GitRemote(
      private val command: GitCommand,
  ) {

      /** Свежий `origin` — база веток всегда `origin/dev`, а не локальный `dev`. */
      fun fetch() {
          command.read(args = listOf("fetch", "--prune", ORIGIN))
      }

      /** Отправка ветки в `origin` с отслеживанием. */
      fun push(name: String) {
          command.read(args = listOf("push", QUIET, "--set-upstream", ORIGIN, name))
      }

      /** Удаление ветки в `origin`: long-ветку после итогового PR из `task/<N>-final`. */
      fun deleteRemoteBranch(name: String) {
          command.read(args = listOf("push", QUIET, ORIGIN, "--delete", name))
      }

      /** Коммит worktree [path] — в ветку [branch] в `origin`, без локальной ветки. */
      fun pushHead(path: String, branch: String) {
          command.readIn(path, args = listOf("push", QUIET, ORIGIN, "HEAD:refs/heads/$branch"))
      }

      /**
       * Открытая ветка [name] — до `origin/[name]`, только перемоткой: обновляются и ссылка, и файлы. Отставание
       * проверяет вызывающий; не перематывается — ошибка `git`.
       */
      fun fastForward(name: String) {
          command.read(args = listOf("merge", QUIET, "--ff-only", "$ORIGIN/$name"))
      }

      /** [fastForward] в копии [path]: ветка открыта там, а не в текущей папке. */
      fun fastForwardIn(path: String, name: String) {
          command.readIn(path, args = listOf("merge", QUIET, "--ff-only", "$ORIGIN/$name"))
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitRemoteSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 15: `GitCommits`
- Создать: `<adapters>/task/git/GitCommits.kt` — изменения и коммиты
- Создать: `<adapters-test>/task/git/GitCommitsSpec.kt`, `GitCommitsSpecData.kt` — файловая система репозитория в Jimfs

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitCommitsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.task.shell.ShellResult
  import java.nio.file.FileSystem
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val ROOT = "/repo"
  const val MESSAGE_FILE = "/tmp/message.txt"

  // Репозиторий в памяти: a.txt есть в рабочей папке, gone.txt удалён — commitPaths добавляет в индекс только a.txt.
  fun makeRepositoryFileSystem(): FileSystem {
      val fileSystem = Jimfs.newFileSystem(Configuration.unix())
      fileSystem.getPath(/* first = */ ROOT)
          .createDirectories()
          .resolve(/* other = */ "a.txt")
          .writeText(text = "a\n")
      return fileSystem
  }

  fun makeCommitArgs(): List<String> {
      return listOf("commit", "--quiet", "--file", MESSAGE_FILE, "--", ":/a.txt", ":/gone.txt")
  }

  fun makeStatusArgs(): List<String> {
      return listOf("status", "--porcelain", "-z", "--no-renames", "--untracked-files=all")
  }

  // Вывод -z: изменён a.txt, переименование new.txt ← old.txt (две записи), новый c.txt.
  fun makeStatusResult(): ShellResult {
      return ShellResult(code = 0, out = " M a.txt\u0000R  new.txt\u0000old.txt\u0000?? c.txt\u0000", err = "")
  }

  fun makeStatusFailure(): ShellResult {
      return ShellResult(code = 128, out = "", err = "fatal: not a git repository\n")
  }
  ```
  `<adapters-test>/task/git/GitCommitsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class GitCommitsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val repository = mockk<GitRepository> {
          every { root() } returns ROOT
      }
      val commits = GitCommits(
          command,
          repository,
          fileSystem = makeRepositoryFileSystem(),
      )

      given(name = "коммит путей: удалённый файл в индекс не добавляется") {
          every { command.read(args = any()) } returns ""
          `when` {
              commits.commitPaths(paths = listOf("a.txt", "gone.txt"), messageFile = MESSAGE_FILE)
              then {
                  verifySequence {
                      repository.root()
                      command.read(args = listOf("add", "--", ":/a.txt"))
                      command.read(makeCommitArgs())
                  }
              }
          }
      }

      given(name = "коммит только удалённых путей: без add") {
          every { command.read(args = any()) } returns ""
          `when` {
              commits.commitPaths(paths = listOf(element = "gone.txt"), messageFile = MESSAGE_FILE)
              then {
                  verifySequence {
                      repository.root()
                      command.read(args = listOf("commit", "--quiet", "--file", MESSAGE_FILE, "--", ":/gone.txt"))
                  }
              }
          }
      }

      given(name = "первый коммит пустого репозитория") {
          every { command.read(args = any()) } returns ""
          `when` {
              commits.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(".github", ".gitignore"))
              then {
                  verifySequence {
                      command.read(args = listOf("symbolic-ref", "HEAD", "refs/heads/dev"))
                      command.read(args = listOf("add", "--", ".github", ".gitignore"))
                      command.read(args = listOf("commit", "--quiet", "--message", "Стандарт"))
                  }
              }
          }
      }

      given(name = "удаление путей с коммитом") {
          every { command.read(args = any()) } returns ""
          `when` {
              commits.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П")
              then {
                  verifySequence {
                      command.read(args = listOf("rm", "--quiet", "--", "plans/p.md"))
                      command.read(args = listOf("commit", "--quiet", "--message", "Убрать план: П"))
                  }
              }
          }
      }

      given(name = "коммит всего в копии") {
          every { command.readIn(path = "/copy", args = any()) } returns ""
          `when` {
              commits.commitAll(path = "/copy", message = "Добавить план: Q")
              then {
                  verifySequence {
                      command.readIn(path = "/copy", args = listOf("add", "--all"))
                      command.readIn(path = "/copy", args = listOf("commit", "--quiet", "--message", "Добавить план: Q"))
                  }
              }
          }
      }

      shouldReturnTest(expected = listOf("a.txt", "new.txt", "c.txt")) {
          every { command.execute(makeStatusArgs()) } returns makeStatusResult()
          commits.changedPaths()
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = "git status: fatal: not a git repository") {
          every { command.execute(makeStatusArgs()) } returns makeStatusFailure()
          commits.changedPaths()
      }

      withGivens(
          nameFn = { given -> "status копии «${given.arg1}»" },
          case(arg1 = "M a.txt", arg2 = true),
          case(arg1 = "", arg2 = false),
      ) { status, expected ->
          shouldReturnTest(expected) {
              every { command.readIn(path = "/copy", args = listOf("status", "--porcelain")) } returns status
              commits.hasChanges(path = "/copy")
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitCommitsSpec*'` — падает: `Unresolved reference 'GitCommits'`
- [x] 3. Минимальный код: `<adapters>/task/git/GitCommits.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import io.github.nakulov.standards.task.cli.TaskError
  import java.nio.file.FileSystem
  import kotlin.io.path.exists

  private const val NUL = '\u0000'
  private const val STATUS_PREFIX = 3
  private const val RENAMED = 'R'
  private const val COPIED = 'C'
  private const val FROM_ROOT = ":/"
  private const val QUIET = "--quiet"

  /**
   * Изменения рабочей папки и коммиты: что изменено, коммит путей, первый коммит, удаление с коммитом.
   */
  class GitCommits(
      private val command: GitCommand,
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
  ) {

      /** Первый коммит пустого репозитория — в ветку [branch], только [paths]. */
      fun firstCommit(
          branch: String,
          message: String,
          paths: List<String>,
      ) {
          command.read(args = listOf("symbolic-ref", "HEAD", "refs/heads/$branch"))
          command.read(args = listOf("add", "--") + paths)
          command.read(args = listOf("commit", QUIET, "--message", message))
      }

      /**
       * Изменённые пути рабочей папки: изменённые, удалённые, новые; переименование — двумя путями: старый удалён,
       * новый добавлен. Вывод не обрезается: пробел в начале — часть статуса.
       */
      fun changedPaths(): List<String> {
          val result = command.execute(
              args = listOf("status", "--porcelain", "-z", "--no-renames", "--untracked-files=all"),
          )
          if (result.code != 0) {
              val reason = result.err
                  .trim()
                  .lineSequence()
                  .first()
              throw TaskError.Failure(message = "git status: $reason")
          }
          val entries = result.out
              .split(NUL)
              .filter { entry -> entry.isNotEmpty() }
          val paths = mutableListOf<String>()
          var index = 0
          while (index < entries.size) {
              val entry = entries[index]
              paths += entry.substring(startIndex = STATUS_PREFIX)
              index += if (entry.first() == RENAMED || entry.first() == COPIED) 2 else 1
          }
          return paths
      }

      /**
       * Коммит только [paths] с сообщением из [messageFile]: чужое из индекса в коммит не попадает. Пути — от корня
       * репозитория (`:/`, как в `git status --porcelain`): команда работает и из подпапки. В индекс добавляются только
       * пути, которые есть в рабочей папке; удалённые (и через `git rm`) коммит берёт сам.
       */
      fun commitPaths(paths: List<String>, messageFile: String) {
          val root = fileSystem.getPath(repository.root())
          val present = paths.filter { path ->
              root.resolve(path)
                  .exists()
          }
          if (present.isNotEmpty()) {
              command.read(args = listOf("add", "--") + fromRoot(paths = present))
          }
          command.read(args = listOf("commit", QUIET, "--file", messageFile, "--") + fromRoot(paths))
      }

      /** Удалить [paths] из ветки и закоммитить с [message]. */
      fun removeAndCommit(paths: List<String>, message: String) {
          command.read(args = listOf("rm", QUIET, "--") + paths)
          command.read(args = listOf("commit", QUIET, "--message", message))
      }

      fun commitAll(path: String, message: String) {
          command.readIn(path, args = listOf("add", "--all"))
          command.readIn(path, args = listOf("commit", QUIET, "--message", message))
      }

      fun hasChanges(path: String): Boolean {
          return command.readIn(path, args = listOf("status", "--porcelain"))
              .isNotEmpty()
      }

      private fun fromRoot(paths: List<String>): List<String> {
          return paths.map { path -> "$FROM_ROOT$path" }
      }
  }
  ```
  Ожидаемое в спеке: `" M a.txt"` → `a.txt` (с `--no-renames` git переименований не даёт, но разбор `R`/`C` сохранён как в `Git.kt:157`).
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitCommitsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 16: `GitWorktrees`
- Создать: `<adapters>/task/git/GitWorktrees.kt` — копии репозитория
- Создать: `<adapters-test>/task/git/GitWorktreesSpec.kt`, `GitWorktreesSpecData.kt` — вывод `worktree list`

- [x] 1. Падающий тест: `<adapters-test>/task/git/GitWorktreesSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  // Две копии: основная на dev, .worktrees/x на task/1-x.
  const val WORKTREE_LIST = "worktree /repo\nHEAD abc\nbranch refs/heads/dev\n\n" +
      "worktree /repo/.worktrees/x\nHEAD def\nbranch refs/heads/task/1-x"
  ```
  `<adapters-test>/task/git/GitWorktreesSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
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

  class GitWorktreesSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val command = mockk<GitCommand>()
      val repository = mockk<GitRepository> {
          every { mainRoot() } returns "/repo"
      }
      val worktrees = GitWorktrees(
          command,
          repository,
          fileSystem = Jimfs.newFileSystem(Configuration.unix()),
      )

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "временная копия без ветки",
              arg2 = { git: GitWorktrees -> git.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
              arg3 = listOf("worktree", "add", "--quiet", "--detach", "/tmp/plan", "origin/task/1-x"),
          ),
          case(
              arg1 = "удаление копии",
              arg2 = { git: GitWorktrees -> git.removeWorktree(path = "/tmp/plan") },
              arg3 = listOf("worktree", "remove", "--force", "/tmp/plan"),
          ),
          case(
              arg1 = "копия на новой ветке",
              arg2 = { git: GitWorktrees ->
                  git.addBranchWorktree(path = "/repo/.worktrees/x", name = "task/1-x", base = "origin/dev")
              },
              arg3 = listOf(
                  "worktree",
                  "add",
                  "--quiet",
                  "--no-track",
                  "-b",
                  "task/1-x",
                  "/repo/.worktrees/x",
                  "origin/dev",
              ),
          ),
          case(
              arg1 = "копия на существующей ветке",
              arg2 = { git: GitWorktrees -> git.addWorktreeOn(path = "/repo/.worktrees/x", name = "task/1-x") },
              arg3 = listOf("worktree", "add", "--quiet", "/repo/.worktrees/x", "task/1-x"),
          ),
      ) { _, call, args ->
          every { command.read(args) } returns ""
          `when` {
              call(worktrees)
              then {
                  verifySequence { command.read(args) }
              }
          }
      }

      given(name = "копия на ветку") {
          every {
              command.readIn(path = "/repo/.worktrees/x", args = listOf("switch", "--quiet", "long/7-big"))
          } returns ""
          `when` {
              worktrees.switchIn(path = "/repo/.worktrees/x", name = "long/7-big")
              then {
                  verifySequence {
                      command.readIn(path = "/repo/.worktrees/x", args = listOf("switch", "--quiet", "long/7-big"))
                  }
              }
          }
      }

      withGivens(
          nameFn = { given -> "открыта ли ${given.arg1}" },
          case(arg1 = "task/1-x", arg2 = "/repo/.worktrees/x"),
          case(arg1 = "dev", arg2 = "/repo"),
          case(arg1 = "task/9-none", arg2 = null),
      ) { branch, expected ->
          shouldReturnTest(expected) {
              every { command.read(args = listOf("worktree", "list", "--porcelain")) } returns WORKTREE_LIST
              worktrees.openedAt(branch)
          }
      }

      shouldReturnTest(expected = listOf("/repo", "/repo/.worktrees/x")) {
          every { command.read(args = listOf("worktree", "list", "--porcelain")) } returns WORKTREE_LIST
          worktrees.worktrees()
      }

      shouldReturnTest(expected = "/repo/.worktrees/x") {
          worktrees.copyPath(slug = "x")
      }

      shouldReturnTest(expected = "def456") {
          every { command.readIn(path = "/repo/.worktrees/x", args = listOf("rev-parse", "HEAD")) } returns "def456"
          worktrees.head(path = "/repo/.worktrees/x")
      }

      shouldReturnTest(expected = listOf(element = "local.properties")) {
          every {
              command.readLinesIn(
                  path = "/copy",
                  args = listOf("ls-files", "--others", "--ignored", "--exclude-from=/repo/.worktreeinclude"),
              )
          } returns listOf("local.properties", "build/out.txt")
          every {
              command.readLinesIn(
                  path = "/copy",
                  args = listOf(
                      "ls-files",
                      "--others",
                      "--ignored",
                      "--exclude-standard",
                      "--",
                      "local.properties",
                      "build/out.txt",
                  ),
              )
          } returns listOf(element = "local.properties")
          worktrees.includedPaths(path = "/copy", listFile = "/repo/.worktreeinclude")
      }

      shouldReturnTest(expected = emptyList<String>()) {
          every {
              command.readLinesIn(
                  path = "/copy",
                  args = listOf("ls-files", "--others", "--ignored", "--exclude-from=/repo/.worktreeinclude"),
              )
          } returns emptyList()
          worktrees.includedPaths(path = "/copy", listFile = "/repo/.worktreeinclude")
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitWorktreesSpec*'` — падает: `Unresolved reference 'GitWorktrees'`
- [x] 3. Минимальный код: `<adapters>/task/git/GitWorktrees.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.git

  import java.nio.file.FileSystem

  private const val WORKTREE = "worktree "
  private const val WORKTREES = ".worktrees"
  private const val QUIET = "--quiet"

  /**
   * Копии репозитория (worktree): создать, удалить, найти, где открыта ветка, отобрать файлы для копии.
   */
  class GitWorktrees(
      private val command: GitCommand,
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
  ) {

      /** Папка, где открыта ветка [branch] — основная или worktree; не открыта — `null`. */
      fun openedAt(branch: String): String? {
          var path: String? = null
          for (line in command.read(args = listOf("worktree", "list", "--porcelain")).lines()) {
              if (line.startsWith(prefix = WORKTREE)) {
                  path = line.removePrefix(prefix = WORKTREE)
              } else if (line == "branch refs/heads/$branch") {
                  return path
              }
          }
          return null
      }

      /** Временный worktree без ветки на [ref]: в нём `task plan` коммитит, не трогая рабочую папку. */
      fun addWorktree(path: String, ref: String) {
          command.read(args = listOf("worktree", "add", QUIET, "--detach", path, ref))
      }

      fun removeWorktree(path: String) {
          command.read(args = listOf("worktree", "remove", "--force", path))
      }

      /** Копия [path] на новой ветке [name] от [base] без отслеживания. */
      fun addBranchWorktree(
          path: String,
          name: String,
          base: String,
      ) {
          command.read(args = listOf("worktree", "add", QUIET, "--no-track", "-b", name, path, base))
      }

      /** Копия [path] на существующей ветке [name]; есть только в `origin` — создаётся локальная с отслеживанием. */
      fun addWorktreeOn(path: String, name: String) {
          command.read(args = listOf("worktree", "add", QUIET, path, name))
      }

      /** Копия задачи со [slug] — `.worktrees/<slug>` основной папки, и при запуске из другой копии. */
      fun copyPath(slug: String): String {
          return fileSystem.getPath(repository.mainRoot(), WORKTREES, slug)
              .toString()
      }

      /**
       * Неотслеживаемые файлы папки [path], которые игнорирует git и которые подходят под шаблоны файла [listFile] — так
       * отбирает `.worktreeinclude` Claude Code. Шаблоны разбирает git.
       */
      fun includedPaths(path: String, listFile: String): List<String> {
          val listed = command.readLinesIn(
              path,
              args = listOf("ls-files", "--others", "--ignored", "--exclude-from=$listFile"),
          )
          if (listed.isEmpty()) {
              return emptyList()
          }
          val ignoredArgs = listOf("ls-files", "--others", "--ignored", "--exclude-standard", "--")
          return command.readLinesIn(path, args = ignoredArgs + listed)
      }

      /** Папки всех копий репозитория, с основной. */
      fun worktrees(): List<String> {
          return command.read(args = listOf("worktree", "list", "--porcelain"))
              .lines()
              .filter { line -> line.startsWith(prefix = WORKTREE) }
              .map { line -> line.removePrefix(prefix = WORKTREE) }
      }

      /** Копию [path] — на существующую ветку [name]: копия long-ветки отсоединена после `task done` ветки блока. */
      fun switchIn(path: String, name: String) {
          command.readIn(path, args = listOf("switch", QUIET, name))
      }

      fun head(path: String): String {
          return command.readIn(path, args = listOf("rev-parse", "HEAD"))
      }
  }
  ```
  `fileSystem.getPath(first, vararg more)` — у Java-вызова литералов нет, `WORKTREES` — константа.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitWorktreesSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Шесть частей git в `:adapters` покрывают все 44 функции `Git.kt` (сверка со списком «Технические детали»)
- [x] Крайние случаи: удалённый путь не в `add`; статус с пробелом в начале не обрезан; ветка нигде не открыта — `null`; пустой `.worktreeinclude` — без второго вызова
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 8: фасад `Git` поверх частей
**Объём:** `Git.kt` `:scripts` — фасад, `GitSpec` — спека пересылок, `GitSpecData` удалён, `Main.kt` собирает части, `ProcessShell` на `Path` с `FindRuffOutput`, `FindPytestFailure`, спека `ProcessShell` и её данные в `:adapters`; ≈ 9 файлов

### Задача 17: фасад `Git` и его спека
- Изменить: `<main>/task/git/Git.kt` — фасад частей
- Изменить: `<test>/task/git/GitSpec.kt` — спека пересылок; удалить `<test>/task/git/GitSpecData.kt`

- [x] 1. Падающий тест: `git rm scripts/src/test/kotlin/io/github/nakulov/standards/task/git/GitSpecData.kt`; `<test>/task/git/GitSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.git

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

  // Фасад до перевода команд на факты и действия: каждый метод — пересылка части; проверяется, какой и с чем.
  class GitSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val repository = mockk<GitRepository>()
      val branches = mockk<GitBranches>(relaxUnitFun = true)
      val branchBase = mockk<GitBranchBase>(relaxUnitFun = true)
      val remote = mockk<GitRemote>(relaxUnitFun = true)
      val commits = mockk<GitCommits>(relaxUnitFun = true)
      val worktrees = mockk<GitWorktrees>(relaxUnitFun = true)
      val git = Git(
          repository = repository,
          branches = branches,
          branchBase = branchBase,
          remote = remote,
          commits = commits,
          worktrees = worktrees,
      )

      withGivens(
          nameFn = { given -> given.arg1 },
          case(arg1 = "fetch", arg2 = { facade: Git -> facade.fetch() }, arg3 = { remote.fetch() }),
          case(
              arg1 = "createBranch",
              arg2 = { facade: Git -> facade.createBranch(name = "task/1-x", base = "origin/dev") },
              arg3 = { branches.createBranch(name = "task/1-x", base = "origin/dev") },
          ),
          case(
              arg1 = "switchTo",
              arg2 = { facade: Git -> facade.switchTo(name = "task/1-x") },
              arg3 = { branches.switchTo(name = "task/1-x") },
          ),
          case(
              arg1 = "fastForward",
              arg2 = { facade: Git -> facade.fastForward(name = "dev") },
              arg3 = { remote.fastForward(name = "dev") },
          ),
          case(
              arg1 = "detach",
              arg2 = { facade: Git -> facade.detach(ref = "origin/dev") },
              arg3 = { branches.detach(ref = "origin/dev") },
          ),
          case(arg1 = "updateDev", arg2 = { facade: Git -> facade.updateDev() }, arg3 = { branches.updateDev() }),
          case(
              arg1 = "deleteBranch",
              arg2 = { facade: Git -> facade.deleteBranch(name = "task/1-x") },
              arg3 = { branches.deleteBranch(name = "task/1-x") },
          ),
          case(
              arg1 = "push",
              arg2 = { facade: Git -> facade.push(name = "task/1-x") },
              arg3 = { remote.push(name = "task/1-x") },
          ),
          case(
              arg1 = "setBase",
              arg2 = { facade: Git -> facade.setBase(branch = "task/5-v", base = "long/5-v") },
              arg3 = { branchBase.setBase(branch = "task/5-v", base = "long/5-v") },
          ),
          case(
              arg1 = "deleteRemoteBranch",
              arg2 = { facade: Git -> facade.deleteRemoteBranch(name = "long/7-big") },
              arg3 = { remote.deleteRemoteBranch(name = "long/7-big") },
          ),
          case(
              arg1 = "firstCommit",
              arg2 = { facade: Git ->
                  facade.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(element = ".github"))
              },
              arg3 = { commits.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(element = ".github")) },
          ),
          case(
              arg1 = "commitPaths",
              arg2 = { facade: Git -> facade.commitPaths(paths = listOf(element = "a.txt"), messageFile = "/tmp/m.txt") },
              arg3 = { commits.commitPaths(paths = listOf(element = "a.txt"), messageFile = "/tmp/m.txt") },
          ),
          case(
              arg1 = "removeAndCommit",
              arg2 = { facade: Git ->
                  facade.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П")
              },
              arg3 = { commits.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П") },
          ),
          case(
              arg1 = "addWorktree",
              arg2 = { facade: Git -> facade.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
              arg3 = { worktrees.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
          ),
          case(
              arg1 = "removeWorktree",
              arg2 = { facade: Git -> facade.removeWorktree(path = "/tmp/plan") },
              arg3 = { worktrees.removeWorktree(path = "/tmp/plan") },
          ),
          case(
              arg1 = "addBranchWorktree",
              arg2 = { facade: Git -> facade.addBranchWorktree(path = "/c", name = "task/1-x", base = "origin/dev") },
              arg3 = { worktrees.addBranchWorktree(path = "/c", name = "task/1-x", base = "origin/dev") },
          ),
          case(
              arg1 = "addWorktreeOn",
              arg2 = { facade: Git -> facade.addWorktreeOn(path = "/c", name = "task/1-x") },
              arg3 = { worktrees.addWorktreeOn(path = "/c", name = "task/1-x") },
          ),
          case(
              arg1 = "fastForwardIn",
              arg2 = { facade: Git -> facade.fastForwardIn(path = "/c", name = "long/7-big") },
              arg3 = { remote.fastForwardIn(path = "/c", name = "long/7-big") },
          ),
          case(
              arg1 = "switchIn",
              arg2 = { facade: Git -> facade.switchIn(path = "/c", name = "long/7-big") },
              arg3 = { worktrees.switchIn(path = "/c", name = "long/7-big") },
          ),
          case(
              arg1 = "commitAll",
              arg2 = { facade: Git -> facade.commitAll(path = "/c", message = "Добавить план: Q") },
              arg3 = { commits.commitAll(path = "/c", message = "Добавить план: Q") },
          ),
          case(
              arg1 = "pushHead",
              arg2 = { facade: Git -> facade.pushHead(path = "/c", branch = "task/1-x") },
              arg3 = { remote.pushHead(path = "/c", branch = "task/1-x") },
          ),
          case(
              arg1 = "moveBranch",
              arg2 = { facade: Git -> facade.moveBranch(branch = "long/7-big", commit = "abc123") },
              arg3 = { branches.moveBranch(branch = "long/7-big", commit = "abc123") },
          ),
      ) { _, call, delegate ->
          `when` {
              call(git)
              then {
                  verifySequence { delegate() }
              }
          }
      }

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "isWorktree",
              arg2 = { facade: Git -> facade.isWorktree() },
              arg3 = { repository.isWorktree() },
              arg4 = true,
          ),
          case(
              arg1 = "isClean",
              arg2 = { facade: Git -> facade.isClean() },
              arg3 = { repository.isClean() },
              arg4 = false,
          ),
          case(
              arg1 = "hasLocalBranch",
              arg2 = { facade: Git -> facade.hasLocalBranch(name = "dev") },
              arg3 = { branches.hasLocalBranch(name = "dev") },
              arg4 = true,
          ),
          case(
              arg1 = "hasRemoteBranch",
              arg2 = { facade: Git -> facade.hasRemoteBranch(name = "dev") },
              arg3 = { branches.hasRemoteBranch(name = "dev") },
              arg4 = true,
          ),
          case(
              arg1 = "merge",
              arg2 = { facade: Git -> facade.merge(ref = "origin/dev") },
              arg3 = { branches.merge(ref = "origin/dev") },
              arg4 = true,
          ),
          case(
              arg1 = "hasCommits",
              arg2 = { facade: Git -> facade.hasCommits() },
              arg3 = { repository.hasCommits() },
              arg4 = true,
          ),
          case(
              arg1 = "isAncestor",
              arg2 = { facade: Git -> facade.isAncestor(ancestor = "task/1-x", descendant = "origin/dev") },
              arg3 = { branchBase.isAncestor(ancestor = "task/1-x", descendant = "origin/dev") },
              arg4 = true,
          ),
          case(
              arg1 = "hasChanges",
              arg2 = { facade: Git -> facade.hasChanges(path = "/c") },
              arg3 = { commits.hasChanges(path = "/c") },
              arg4 = true,
          ),
      ) { _, call, delegate, expected ->
          shouldReturnTest(expected) {
              every { delegate() } returns expected
              call(git)
          }
      }

      withGivens(
          nameFn = { given -> given.arg1 },
          case(arg1 = "root", arg2 = { facade: Git -> facade.root() }, arg3 = { repository.root() }, arg4 = "/repo"),
          case(
              arg1 = "currentBranch",
              arg2 = { facade: Git -> facade.currentBranch() },
              arg3 = { repository.currentBranch() },
              arg4 = "task/1-x",
          ),
          case(
              arg1 = "commonDir",
              arg2 = { facade: Git -> facade.commonDir() },
              arg3 = { repository.commonDir() },
              arg4 = "/repo/.git",
          ),
          case(
              arg1 = "mainRoot",
              arg2 = { facade: Git -> facade.mainRoot() },
              arg3 = { repository.mainRoot() },
              arg4 = "/repo",
          ),
          case(
              arg1 = "copyPath",
              arg2 = { facade: Git -> facade.copyPath(slug = "x") },
              arg3 = { worktrees.copyPath(slug = "x") },
              arg4 = "/repo/.worktrees/x",
          ),
          case(
              arg1 = "head",
              arg2 = { facade: Git -> facade.head(path = "/c") },
              arg3 = { worktrees.head(path = "/c") },
              arg4 = "abc123",
          ),
      ) { _, call, delegate, expected ->
          shouldReturnTest(expected) {
              every { delegate() } returns expected
              call(git)
          }
      }

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "base",
              arg2 = { facade: Git -> facade.base(branch = "task/5-v") },
              arg3 = { branchBase.base(branch = "task/5-v") },
              arg4 = "long/5-v",
          ),
          case(
              arg1 = "longBranch",
              arg2 = { facade: Git -> facade.longBranch(issue = 7) },
              arg3 = { branches.longBranch(issue = 7) },
              arg4 = "long/7-big",
          ),
          case(
              arg1 = "openedAt",
              arg2 = { facade: Git -> facade.openedAt(branch = "task/1-x") },
              arg3 = { worktrees.openedAt(branch = "task/1-x") },
              arg4 = "/repo/.worktrees/x",
          ),
      ) { _, call, delegate, expected ->
          shouldReturnTest(expected) {
              every { delegate() } returns expected
              call(git)
          }
      }

      withGivens(
          nameFn = { given -> given.arg1 },
          case(
              arg1 = "changedPaths",
              arg2 = { facade: Git -> facade.changedPaths() },
              arg3 = { commits.changedPaths() },
              arg4 = listOf(element = "a.txt"),
          ),
          case(
              arg1 = "addedPaths",
              arg2 = { facade: Git -> facade.addedPaths(base = "origin/dev") },
              arg3 = { repository.addedPaths(base = "origin/dev") },
              arg4 = listOf(element = "plans/p.md"),
          ),
          case(
              arg1 = "trackedPaths",
              arg2 = { facade: Git -> facade.trackedPaths(pattern = "*.py") },
              arg3 = { repository.trackedPaths(pattern = "*.py") },
              arg4 = listOf(element = "src/a.py"),
          ),
          case(
              arg1 = "includedPaths",
              arg2 = { facade: Git -> facade.includedPaths(path = "/c", listFile = "/repo/.worktreeinclude") },
              arg3 = { worktrees.includedPaths(path = "/c", listFile = "/repo/.worktreeinclude") },
              arg4 = listOf(element = "local.properties"),
          ),
          case(
              arg1 = "worktrees",
              arg2 = { facade: Git -> facade.worktrees() },
              arg3 = { worktrees.worktrees() },
              arg4 = listOf(element = "/repo"),
          ),
      ) { _, call, delegate, expected ->
          shouldReturnTest(expected) {
              every { delegate() } returns expected
              call(git)
          }
      }
  })
  ```
  Строки `case` длиннее 120 символов — каждый аргумент с новой строки (KT-FMT-11), как у остальных.
- [x] 2. Запустить `./gradlew :scripts:test --tests '*GitSpec*'` — падает: `No parameter with name 'repository' found` (фасада ещё нет — у `Git` один параметр `shell`)
- [x] 3. Минимальный код: `<main>/task/git/Git.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.git

  /**
   * Операции `git` для команд и setup `:scripts`: фасад частей из `:adapters` с прежними методами — команды не меняются,
   * пока их не переведут на факты и действия. Уходит вместе с `:scripts`.
   */
  class Git(
      private val repository: GitRepository,
      private val branches: GitBranches,
      private val branchBase: GitBranchBase,
      private val remote: GitRemote,
      private val commits: GitCommits,
      private val worktrees: GitWorktrees,
  ) {

      fun isWorktree(): Boolean = repository.isWorktree()

      fun isClean(): Boolean = repository.isClean()

      fun root(): String = repository.root()

      fun currentBranch(): String = repository.currentBranch()

      fun fetch() {
          remote.fetch()
      }

      fun hasLocalBranch(name: String): Boolean = branches.hasLocalBranch(name)

      fun hasRemoteBranch(name: String): Boolean = branches.hasRemoteBranch(name)

      fun createBranch(name: String, base: String) {
          branches.createBranch(name, base)
      }

      fun switchTo(name: String) {
          branches.switchTo(name)
      }

      fun fastForward(name: String) {
          remote.fastForward(name)
      }

      fun detach(ref: String) {
          branches.detach(ref)
      }

      fun updateDev() {
          branches.updateDev()
      }

      fun deleteBranch(name: String) {
          branches.deleteBranch(name)
      }

      fun push(name: String) {
          remote.push(name)
      }

      fun setBase(branch: String, base: String) {
          branchBase.setBase(branch, base)
      }

      fun base(branch: String): String? = branchBase.base(branch)

      fun longBranch(issue: Int): String? = branches.longBranch(issue)

      fun merge(ref: String): Boolean = branches.merge(ref)

      fun deleteRemoteBranch(name: String) {
          remote.deleteRemoteBranch(name)
      }

      fun hasCommits(): Boolean = repository.hasCommits()

      fun firstCommit(
          branch: String,
          message: String,
          paths: List<String>,
      ) {
          commits.firstCommit(
              branch,
              message,
              paths,
          )
      }

      fun changedPaths(): List<String> = commits.changedPaths()

      fun commitPaths(paths: List<String>, messageFile: String) {
          commits.commitPaths(paths, messageFile)
      }

      fun commonDir(): String = repository.commonDir()

      fun mainRoot(): String = repository.mainRoot()

      fun addedPaths(base: String): List<String> = repository.addedPaths(base)

      fun trackedPaths(pattern: String): List<String> = repository.trackedPaths(pattern)

      fun removeAndCommit(paths: List<String>, message: String) {
          commits.removeAndCommit(paths, message)
      }

      fun openedAt(branch: String): String? = worktrees.openedAt(branch)

      fun isAncestor(ancestor: String, descendant: String): Boolean = branchBase.isAncestor(ancestor, descendant)

      fun addWorktree(path: String, ref: String) {
          worktrees.addWorktree(path, ref)
      }

      fun removeWorktree(path: String) {
          worktrees.removeWorktree(path)
      }

      fun addBranchWorktree(
          path: String,
          name: String,
          base: String,
      ) {
          worktrees.addBranchWorktree(
              path,
              name,
              base,
          )
      }

      fun addWorktreeOn(path: String, name: String) {
          worktrees.addWorktreeOn(path, name)
      }

      fun fastForwardIn(path: String, name: String) {
          remote.fastForwardIn(path, name)
      }

      fun copyPath(slug: String): String = worktrees.copyPath(slug)

      fun includedPaths(path: String, listFile: String): List<String> = worktrees.includedPaths(path, listFile)

      fun worktrees(): List<String> = worktrees.worktrees()

      fun switchIn(path: String, name: String) {
          worktrees.switchIn(path, name)
      }

      fun hasChanges(path: String): Boolean = commits.hasChanges(path)

      fun commitAll(path: String, message: String) {
          commits.commitAll(path, message)
      }

      fun pushHead(path: String, branch: String) {
          remote.pushHead(path, branch)
      }

      fun head(path: String): String = worktrees.head(path)

      fun moveBranch(branch: String, commit: String) {
          branches.moveBranch(branch, commit)
      }
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*GitSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL` (`:scripts` от `Main.kt` не зависит); бейзлайн не вырос (`git diff -U0 scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml | grep '^+<'` пусто); порог 97 держится (иначе ⚠️ стоп)
- [x] 6. Коммит — вместе с задачей 18: без неё `:app` не компилируется (`Main.kt` зовёт `Git(shell)`) — шаг 6 задачи 18

### Задача 18: сборка частей в точке входа, `ProcessShell` на `Path`
- Изменить: `<app>/task/cli/Main.kt` — `makeGit(shell, fileSystem)` вместо `Git(shell)`
- Изменить: `<adapters>/task/shell/ProcessShell.kt` — `directory: Path`
- Изменить: `<test>/plugin/FindRuffOutput.kt:24`, `<test>/plugin/FindPytestFailure.kt:32` — `.toPath()`
- Создать: `<adapters-test>/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — безвредные `echo` и `sh` во временной папке (решение 6)

- [x] 1. Падающий тест: `<adapters-test>/task/shell/ProcessShellSpecData.kt` — основа — спека, удалённая в задаче 4; сообщение — константа (`FunctionOnlyReturningConstant`, у `:adapters` нет бейзлайна), команды и результаты — `make…`:
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import java.nio.file.Path
  import kotlin.io.path.Path

  const val MISSING_TOOL_MESSAGE = "не найдена команда no-such-tool — установите: brew install no-such-tool"

  fun makeWorkDirectory(): Path {
      return Path(System.getProperty(/* key = */ "java.io.tmpdir"))
  }

  fun makeEchoCommand(): List<String> {
      return listOf("echo", "привет")
  }

  fun makeEchoResult(): ShellResult {
      return ShellResult(code = 0, out = "привет\n", err = "")
  }

  fun makeErrorCommand(): List<String> {
      return listOf(
          "sh",
          "-c",
          "echo ошибка >&2; exit 3",
      )
  }

  fun makeErrorResult(): ShellResult {
      return ShellResult(code = 3, out = "", err = "ошибка\n")
  }

  fun makeMissingToolCommand(): List<String> {
      return listOf("no-such-tool", "--version")
  }
  ```
  `<adapters-test>/task/shell/ProcessShellSpec.kt` — два случая с результатом однотипны: `withGivens` (KT-KIT-7):
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.style.BehaviorSpec

  class ProcessShellSpec : BehaviorSpec({
      val shell = ProcessShell(directory = makeWorkDirectory())

      withGivens(
          nameFn = { given -> "команда ${given.arg1}" },
          case(arg1 = makeEchoCommand(), arg2 = makeEchoResult()),
          case(arg1 = makeErrorCommand(), arg2 = makeErrorResult()),
      ) { command, expected ->
          shouldReturnTest(expected) {
              shell.run(command)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = MISSING_TOOL_MESSAGE) {
          shell.run(makeMissingToolCommand())
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*ProcessShellSpec*'` — падает: `Argument type mismatch` (`ProcessShell` ещё на `File`)
- [x] 3. Код: `<adapters>/task/shell/ProcessShell.kt` — импорт `java.io.File` → `java.nio.file.Path`, параметр и запуск:
  ```kotlin
  class ProcessShell(
      private val directory: Path,
  ) : Shell {
  ```
  ```kotlin
              ProcessBuilder(command).directory(directory.toFile())
                  .start()
  ```
  `FindRuffOutput.kt:24` и `FindPytestFailure.kt:32` (`project` — `File`, файлы `plugin/` не переносятся):
  ```kotlin
      val result = ProcessShell(directory = project.toPath()).run(command)
  ```
  `Main.kt` — импорты `io.github.nakulov.standards.task.git.GitBranchBase`, `GitBranches`, `GitCommand`, `GitCommits`, `GitRemote`, `GitRepository`, `GitWorktrees`, `java.nio.file.FileSystem`; новая функция после `readTemplate`:
  ```kotlin
  // Git :scripts — фасад частей :adapters, пока команды не переведены на факты и действия.
  private fun makeGit(shell: Shell, fileSystem: FileSystem): Git {
      val command = GitCommand(shell)
      val repository = GitRepository(command, fileSystem)
      return Git(
          repository = repository,
          branches = GitBranches(command),
          branchBase = GitBranchBase(command),
          remote = GitRemote(command),
          commits = GitCommits(
              command,
              repository,
              fileSystem,
          ),
          worktrees = GitWorktrees(
              command,
              repository,
              fileSystem,
          ),
      )
  }
  ```
  в `runSetup` и `makeCommands` — вместо `ProcessShell(directory)` и `Git(shell)`:
  ```kotlin
      val path = directory.toPath()
      val shell = ProcessShell(path)
  ```
  ```kotlin
      val git = makeGit(shell, fileSystem = path.fileSystem)
  ```
  (в `runSetup` — аргумент `git = makeGit(shell, fileSystem = path.fileSystem)`).
- [x] 4. Запустить `./gradlew :adapters:test --tests '*ProcessShellSpec*'` — зелёный; `./gradlew :app:installDist` — `BUILD SUCCESSFUL`; из корня репозитория `~/.local/share/engineering-standards/task/bin/task -C . plan` — сообщение «использование…», код 2
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — задачи 17 и 18 вместе

### Приёмка
- [x] Команды и setup `:scripts` не менялись: `git diff --stat dev -- scripts/src/main/kotlin/io/github/nakulov/standards/task/command scripts/src/main/kotlin/io/github/nakulov/standards/setup` пуст
- [x] Крайние случаи: `setBase` и `createBranch` — параметр `base` уходит части как значение (случаи в спеке)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 9: скачивание и консоль в `:adapters`
**Объём:** `Download`, `UrlDownload`, их спека и ресурс, `Console`, `SystemConsole` в `:adapters`, своя `makeSampleBytes` у `UpdateCommandSpecData`, `SystemConsole` на потоках со спекой и данными, `Main.kt` передаёт потоки; ≈ 11 файлов

### Задача 19: `Download`, `UrlDownload` в `:adapters`
- Перенести: `<main>/task/install/Download.kt`, `UrlDownload.kt` → `<adapters>/task/install/`
- Перенести: `<test>/task/install/UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt` → `<adapters-test>/task/install/`; `scripts/src/test/resources/download/sample.txt` → `scripts/adapters/src/test/resources/download/sample.txt`
- Изменить: `<test>/task/install/UpdateCommandSpecData.kt` — своя `makeSampleBytes()`

- [x] 1. Падающий тест: перенос спеки и ресурса без изменений содержимого:
  ```
  git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpec.kt scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpec.kt
  git mv scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpecData.kt scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpecData.kt
  git mv scripts/src/test/resources/download scripts/adapters/src/test/resources/download
  ```
  `<test>/task/install/UpdateCommandSpecData.kt` — в конец файла (функция ушла в `:adapters` с `UrlDownloadSpecData`):
  ```kotlin
  // Содержимое скачанного файла, которое не разбирается как метаданные: «sample» и перевод строки.
  fun makeSampleBytes(): ByteArray {
      return "sample\n".toByteArray()
  }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*UrlDownloadSpec*'` — падает: `Unresolved reference 'UrlDownload'`
- [x] 3. Минимальный код: `git mv` `Download.kt`, `UrlDownload.kt` в `<adapters>/task/install/` — содержимое не меняется (`UrlDownload` без `FileSystem` — с диском не работает).
- [x] 4. Запустить `./gradlew :adapters:test --tests '*UrlDownloadSpec*' :scripts:test --tests '*UpdateCommandSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится (иначе ⚠️ стоп)
- [x] 6. Коммит — тест и код вместе

### Задача 20: `Console`, `SystemConsole` в `:adapters`
- Перенести: `<main>/task/cli/Console.kt`, `SystemConsole.kt` → `<adapters>/task/cli/`; `SystemConsole` — класс на `PrintStream` из конструктора
- Создать: `<adapters-test>/task/cli/SystemConsoleSpec.kt`, `SystemConsoleSpecData.kt`
- Изменить: `<app>/task/cli/Main.kt` — `SystemConsole(out = System.out, err = System.err)`

- [x] 1. Падающий тест: `<adapters-test>/task/cli/SystemConsoleSpecData.kt` — повторяющиеся тексты — константы (KT-TEST-5, KT-CLASS-3); у `PrintStream` три аргумента, литерал — с `/* имя = */` (KT-FMT-11, KT-FUN-4):
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.io.ByteArrayOutputStream
  import java.io.PrintStream

  const val CONSOLE_LINE = "PR создан"
  const val CONSOLE_LINE_OUTPUT = "PR создан\n"
  const val CONSOLE_ERROR = "задача не Groomed"
  const val CONSOLE_ERROR_OUTPUT = "задача не Groomed\n"

  fun makePrintStream(stream: ByteArrayOutputStream): PrintStream {
      return PrintStream(
          stream,
          /* autoFlush = */ true,
          Charsets.UTF_8,
      )
  }
  ```
  `<adapters-test>/task/cli/SystemConsoleSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import java.io.ByteArrayOutputStream

  class SystemConsoleSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val out = ByteArrayOutputStream()
      val err = ByteArrayOutputStream()
      val console = SystemConsole(out = makePrintStream(out), err = makePrintStream(err))

      given(name = "строка") {
          `when` {
              console.line(CONSOLE_LINE)
              then {
                  out.toString(Charsets.UTF_8) shouldBe CONSOLE_LINE_OUTPUT
                  err.toString(Charsets.UTF_8) shouldBe ""
              }
          }
      }

      given(name = "ошибка") {
          `when` {
              console.error(CONSOLE_ERROR)
              then {
                  out.toString(Charsets.UTF_8) shouldBe ""
                  err.toString(Charsets.UTF_8) shouldBe CONSOLE_ERROR_OUTPUT
              }
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*SystemConsoleSpec*'` — падает: `Unresolved reference 'SystemConsole'` (класс ещё в `:scripts`, `:adapters` его не видит)
- [x] 3. Код: `git mv` обоих файлов в `<adapters>/task/cli/`; `Console.kt` — пустая строка в начале тела (KT-FMT-3), `SystemConsole.kt` — класс на потоках вместо `object`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  /**
   * Вывод команды: строка на действие — в stdout, ошибка — в stderr.
   */
  interface Console {

      fun line(text: String)

      fun error(text: String)
  }
  ```
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.io.PrintStream

  /**
   * Вывод в потоки терминала: строки — в [out], ошибки — в [err]; точка входа передаёт `System.out` и `System.err`.
   */
  class SystemConsole(
      private val out: PrintStream,
      private val err: PrintStream,
  ) : Console {

      override fun line(text: String) {
          out.println(text)
      }

      override fun error(text: String) {
          err.println(text)
      }
  }
  ```
  `<app>/task/cli/Main.kt` — `SystemConsole` → `SystemConsole(out = System.out, err = System.err)` в трёх местах (по содержимому, номера строк к задаче 20 сдвинуты): `SystemConsole.error(message)` в `main` → `SystemConsole(out = System.out, err = System.err).error(message)`; `console = SystemConsole,` в `main` (сборка `Task`) и в `runSetup` (сборка `Setup`) → `console = SystemConsole(out = System.out, err = System.err),`.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*SystemConsoleSpec*'` — зелёный; `./gradlew :adapters:compileKotlin :scripts:compileTestKotlin :app:compileKotlin` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] В `:scripts` нет переносимых классов: `ls scripts/src/main/kotlin/io/github/nakulov/standards/task/{shell,github/GitHub.kt,board,install/UrlDownload.kt,cli/Console.kt}` — «No such file» для всех, кроме `github/` (остаются `IssueParts`, `IssueTemplate`, `PrBody`, `StageBody`)
- [x] Крайние случаи: 404 — `null`, сбой сети — `TaskError.Failure` с подсказкой — в спеке
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 10: запрет обхода адаптеров
**Объём:** `scripts/detekt.yml`, конфиг detekt у `:core`, `:adapters`, `:app`, подавления в `Main.kt`, `ThreadPause` и `ProcessShellSpecData`, бейзлайн `:scripts`, порог `:adapters`, `ARCHITECTURE.md`; ≈ 9 файлов

### Задача 21: `scripts/detekt.yml` в `:core`, `:adapters`, `:app`
- Создать: `scripts/detekt.yml`
- Изменить: `scripts/core/build.gradle.kts`, `scripts/adapters/build.gradle.kts`, `scripts/app/build.gradle.kts`

- [x] 1. Падающий тест: проверка формата — временный файл `scripts/core/src/main/kotlin/io/github/nakulov/standards/task/cli/Probe.kt` (в коммит не идёт):
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.io.File

  fun makeProbe(): File {
      return File(/* pathname = */ "probe")
  }
  ```
  и проверка порядка конфигов — до полного запрета: `scripts/detekt.yml` с одним правилом
  ```yaml
  style:
    ForbiddenMethodCall:
      active: true
      methods:
        - reason: 'Файл — через FileSystem из конструктора адаптера, не java.io.File.'
          value: 'java.io.File.<init>'
  ```
  и в `scripts/core/build.gradle.kts` после `dependencies` — блок подключения из шага 3.
- [x] 2. Запустить `./gradlew :core:detektMain` — падает: `ForbiddenMethodCall` в `Probe.kt` (`java.io.File.<init>`) — конфиг модуля перекрывает список `methods` стандарта. Не падает (`BUILD SUCCESSFUL`) — список берётся из конфига стандарта, `config.from` модуля его не перекрывает: ⚠️ стоп, к пользователю — порядок конфигов задаёт плагин стандарта, его правка — отдельное решение
- [x] 3. Минимальный код: `scripts/detekt.yml` целиком:
  ```yaml
  # Внешний мир — только в :adapters и точке входа: файлы — FileSystem из конструктора, окружение — Launch, пауза — Pause.
  # Поверх конфига стандарта (detekt.config.from): detekt берёт список methods из этого файла целиком, поэтому запреты
  # стандарта (KT-FMT-7, KT-DOC-6) повторены — при их правке в standards/detekt.yml поправить и здесь.
  style:
    ForbiddenMethodCall:
      active: true
      methods:
        - reason: 'KT-FMT-7: with запрещён — обращайтесь к получателю по имени.'
          value: 'kotlin.with'
        - reason: 'KT-FMT-7: also запрещён — отдельная строка с именованной переменной.'
          value: 'kotlin.also'
        - reason: 'KT-FMT-7: run запрещён — блок кода обычной функцией или локальной переменной.'
          value: 'kotlin.run'
        - reason: 'KT-FMT-7: apply запрещён — настройка через параметры конструктора или именованную переменную.'
          value: 'kotlin.apply'
        - reason: 'KT-DOC-6: заглушка TODO() запрещена — допишите код или заведите задачу.'
          value: 'kotlin.TODO'
        - reason: 'Файл — через FileSystem из конструктора адаптера, не java.io.File.'
          value: 'java.io.File.<init>'
        - reason: 'Путь — от FileSystem из конструктора адаптера, не от файловой системы по умолчанию.'
          value: 'java.nio.file.Path.of'
        - reason: 'Путь — от FileSystem из конструктора адаптера, не от файловой системы по умолчанию.'
          value: 'java.nio.file.Paths.get'
        - reason: 'Файловая система — из конструктора адаптера; по умолчанию её берёт только точка входа.'
          value: 'java.nio.file.FileSystems.getDefault'
        - reason: 'Путь — от FileSystem из конструктора адаптера, не от файловой системы по умолчанию.'
          value: 'kotlin.io.path.Path'
        - reason: 'Окружение — из Launch: его читает только точка входа.'
          value: 'java.lang.System.getenv'
        - reason: 'Окружение — из Launch: его читает только точка входа.'
          value: 'java.lang.System.getProperty'
        - reason: 'Пауза — через Pause: в тестах подменяется и не ждёт.'
          value: 'java.lang.Thread.sleep'
  ```
  `scripts/core/build.gradle.kts` (уже с шага 1), `scripts/adapters/build.gradle.kts`, `scripts/app/build.gradle.kts` — после блока `dependencies` (в `:app` — после `dependencies`, до `standards`):
  ```kotlin
  // Запрет внешнего мира вне адаптеров — поверх конфига стандарта.
  extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
      config.from(rootProject.file(/* path = */ "scripts/detekt.yml"))
  }
  ```
- [x] 4. В `Probe.kt` заменить тело на `return listOf("x").also { }` (тип результата — `List<String>`, импорт `File` убрать) — `./gradlew :core:detektMain` падает `ForbiddenMethodCall` (`kotlin.also`): повторённые запреты стандарта на месте. Удалить `Probe.kt`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` (`check` запускает `detektMain` и `detektTest`) — падают `ForbiddenMethodCall` только в `Main.kt` (`readLaunch`), `ThreadPause.kt` и `ProcessShellSpecData.kt` (`makeWorkDirectory`, `detektTest` `:adapters`) — их закрывает задача 22; других находок нет (есть — ⚠️ стоп: адаптер обходит запрет)
- [x] 6. Коммит — вместе с задачей 22 (сборка без неё красная): шаг 6 задачи 22

### Задача 22: подавления в точке входа, паузе и данных спеки процессов
- Изменить: `<app>/task/cli/Main.kt` — `@Suppress` на `readLaunch()`
- Изменить: `<adapters>/task/pause/ThreadPause.kt` — `@Suppress` на `sleep`
- Изменить: `<adapters-test>/task/shell/ProcessShellSpecData.kt` — `@Suppress` на `makeWorkDirectory()`

- [x] 1. Тест: падающая проверка — шаг 5 задачи 21 (`ForbiddenMethodCall` в трёх местах)
- [x] 2. —
- [x] 3. Код: `Main.kt` — над `readLaunch()` вместо комментария:
  ```kotlin
  // Точка входа — единственное место, где программа читает окружение JVM: дальше она видит только Launch.
  @Suppress("ForbiddenMethodCall")
  private fun readLaunch(): Launch {
  ```
  `ThreadPause.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.pause

  /**
   * Пауза потоком — настоящее ожидание.
   */
  class ThreadPause : Pause {

      // Настоящая реализация паузы: ждать можно только здесь, остальной код ждёт через Pause.
      @Suppress("ForbiddenMethodCall")
      override fun sleep(millis: Long) {
          Thread.sleep(millis)
      }
  }
  ```
  `ProcessShellSpecData.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import java.nio.file.Path
  import kotlin.io.path.Path

  const val MISSING_TOOL_MESSAGE = "не найдена команда no-such-tool — установите: brew install no-such-tool"

  // Процессу нужна настоящая папка на диске: ProcessBuilder не запускает процесс в папке Jimfs.
  @Suppress("ForbiddenMethodCall")
  fun makeWorkDirectory(): Path {
      return Path(System.getProperty(/* key = */ "java.io.tmpdir"))
  }

  fun makeEchoCommand(): List<String> {
      return listOf("echo", "привет")
  }

  fun makeEchoResult(): ShellResult {
      return ShellResult(code = 0, out = "привет\n", err = "")
  }

  fun makeErrorCommand(): List<String> {
      return listOf(
          "sh",
          "-c",
          "echo ошибка >&2; exit 3",
      )
  }

  fun makeErrorResult(): ShellResult {
      return ShellResult(code = 3, out = "", err = "ошибка\n")
  }

  fun makeMissingToolCommand(): List<String> {
      return listOf("no-such-tool", "--version")
  }
  ```
- [x] 4. Запустить `./gradlew :core:detektMain :adapters:detektMain :adapters:detektTest :app:detektMain` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — задачи 21 и 22 вместе

### Задача 23: бейзлайн `:scripts` без перенесённых файлов
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`

- [x] 1. Тест: не применим — бейзлайн не код; проверка — detekt `:scripts` и дифф бейзлайна только с удалениями
- [x] 2. —
- [x] 3. Код: удалить строки находок файлов, которых в `:scripts` больше нет или которые переписаны: в `detekt-baseline-main.xml` — `Board.kt`, `GitHub.kt`, `Issues.kt`, `ProcessShell.kt` и все `Git.kt`, кроме `TooManyFunctions:Git.kt:Git` (фасад — 44 функции); в `detekt-baseline-test.xml` — `BoardSpec`, `BoardSpecData`, `GitHubSpec`, `GitHubSpecData`, `GitSpecData`, `IssuesSpec`, `IssuesSpecData`, `ProcessShellSpecData`, `PullRequestsSpec`, `PullRequestsSpecData` и строки `GitSpec`, кроме `LargeClass:GitSpec.kt` — если `GitSpec.kt` больше 250 строк (`wc -l`), иначе и её
- [x] 4. Запустить `./gradlew :scripts:detektMain :scripts:detektTest` — `BUILD SUCCESSFUL`; удалил лишнее — падение называет находку: вернуть её строку
- [x] 5. Запустить `git diff -U0 scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml | grep '^+<'` — пусто (только удаления); `./gradlew :scripts:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Задача 24: порог покрытия `:adapters` и правило в ARCHITECTURE.md
- Изменить: `scripts/adapters/build.gradle.kts` — порог по замеру
- Изменить: `scripts/ARCHITECTURE.md:20–29` — правило запрета, порог `:adapters`

- [x] 1. Тест: проверка формата — `FindArchitectureErrorsSpec` (таблица модулей) и `koverVerify` с новым порогом
- [x] 2. Запустить `./gradlew :adapters:koverLog` — строка `application line coverage: NN.NN%`; записать NN (округление вниз)
- [x] 3. Код: `scripts/adapters/build.gradle.kts` — вместо комментария и порога 0:
  ```kotlin
  // Порог — замер после переноса адаптеров с округлением вниз (KT-TEST-7). Поднимается, не снижается.
  standards {
      coverageMinBound = NN
  }
  ```
  (NN — число из шага 2). `scripts/ARCHITECTURE.md` — в «Правила» после строки про `:adapters` (`:24`):
  ```
  - Внешний мир — только в `:adapters` и точке входа: `scripts/detekt.yml` поверх конфига стандарта запрещает в `:core`,
    `:adapters`, `:app` `File(…)`, `Path.of`, `Paths.get`, `FileSystems.getDefault`, `Path(…)`, `System.getenv`,
    `System.getProperty`, `Thread.sleep`. Файлы — `FileSystem` из конструктора, окружение — `Launch` ядра, пауза — `Pause`;
    исключения — `readLaunch()` точки входа, настоящие реализации (`ThreadPause`) и папка процесса в
    `ProcessShellSpecData` — `@Suppress` с причиной.
  ```
  и строка порогов (`:28–29`):
  ```
  - Порог покрытия (KT-TEST-7): `:core` — 100; `:adapters` — NN, замер после переноса; `:app` — замер после переноса
    команд; `:repo-checks` — 0, рабочего кода нет.
  ```
- [x] 4. Запустить `./gradlew :adapters:koverVerify :repo-checks:test` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 6. Коммит

### Приёмка
- [x] Запрет ловит обход: проба `File(…)` и `also` в задаче 21 упала
- [x] Крайние случаи: тесты `:adapters` и `:core` под запретом (`detektTest`) зелёные — без `System.*` и файлов на диске, кроме `ProcessShellSpecData.makeWorkDirectory()` под `@Suppress`
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам:
  - [x] `ForbiddenMethodCall` зелёный в `:core`, `:adapters`, `:app` — `./gradlew :core:detekt :adapters:detekt :app:detekt`
  - [x] спеки адаптеров зелёные, без `System.*`, файлов на диске и процессов, кроме `ProcessShellSpec`; `ProcessShell`, `SystemConsole`, `ThreadPause` покрыты спеками — `grep -rnE "System\.|Files\.createTemp|ProcessBuilder" scripts/adapters/src/test` находит только `System.getProperty` в `ProcessShellSpecData.kt` под `@Suppress`; порог `:adapters` задан
  - [x] `:scripts` без переносимых классов, зависит от `:core`, `:adapters`; бейзлайн не вырос; порог 97
  - [x] `task` работает — «После завершения» — ✋ вручную: проверяет человек после слияния в `dev`
- [x] Документация: `scripts/ARCHITECTURE.md` — правило запрета и порог `:adapters` (задача 24)

## Открыто
- Нет

## После завершения
- Ручная проверка после слияния в `dev` и `task update`:
  - `task -C <папка проекта> start <N> <slug>` на задаче в Groomed — ветка создана, статус In progress (процессы `git`, `gh`, доска, пауза видимости);
  - `task -C <папка> pr` — PR создан, ссылка напечатана (`SystemConsole`);
  - `task update` — «уже последняя версия» или установка новой (`UrlDownload`);
  - `task setup --check` в проекте стандарта — отчёт без сбоя (`readLaunch`: `PATH`, `user.home`, временная папка);
  - `TASK_DEBUG=1 task -C /nonexistent groomed` — сообщение про папку `-C`, без стектрейса JVM.

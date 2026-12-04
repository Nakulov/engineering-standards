# Тело stdin, 403 плана и все страницы gh

**Цель:** дать слою `gh` в `:adapters` три возможности для шагов настройки репозитория: тело запроса через stdin, ответ 403 плана как `null`, все страницы списка одним JSON.
**Архитектура:** `Shell.run` получает необязательный вход `input`, `ProcessShell` пишет его в stdin процесса параллельно с чтением вывода; `GitHub` получает `write(args, input)`, `readUnlessPlanLimited(args)` и `readPages(path)`. Существующие вызовы и моки `Shell` не меняются: у `input` значение по умолчанию `null`.
**Стек:** Kotlin, `ProcessBuilder`, `CompletableFuture`; Kotest + KotestKit + MockK; `gh` 2.103 (`--input -`, `--paginate --slurp`).

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettings.kt`, `Rulesets.kt`, `Labels.kt` — перевод шагов на новые методы — подзадачи «Настройки репозитория…», «Rulesets…», «Метки…» эпика #165.
- Не трогать: существующие моки `Shell` (`GitHubSpec`, `GitCommandSpec`, `GitHubTokenSpec`, `UpdateCommandSpec`, `CheckRunnerSpec`) — критерий готовности #258.
- Без `@Suppress` (KT-DOC-7): нарушение detekt исправляется в коде; не выходит — остановись и спроси.
- `:adapters` — без новых зависимостей (`scripts/ARCHITECTURE.md`).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: вход stdin у `Shell`/`ProcessShell`; у `GitHub` — запись с телом, чтение с 403 плана → `null`, чтение всех страниц REST-списка одним JSON.
- Какую проблему решает, что даёт: шагам `RepositorySettings`, `Rulesets`, `Labels` по схеме ядра (#225) не нужны временный файл в `scratch`, разбор текста ошибки в шаге и строки `--jq` с табуляциями.
- Как встраивается: методы `GitHub` рядом с `read`/`findOrNull`/`listRest`; вызывать их будут сборщик фактов и обработчик действий из подзадач #165.
- Критерии цели:
  - `ProcessShellSpec`: вход доходит до процесса (`cat`); без входа — как раньше; процесс не читает stdin и выходит — код и stderr процесса, без исключения.
  - `GitHubSpec`: `write` с телом передаёт его в `Shell`; 403 плана → `null`; прочая ошибка бросает; аргументы всех страниц для пути с `?` и без.
  - Существующие моки `Shell` не менялись — `./gradlew build` зелёный.

## Контекст
- Задействованные файлы:
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/Shell.kt:6` — интерфейс `run(command)`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/ProcessShell.kt:19` — запуск процесса, stderr читается в `CompletableFuture`.
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt` — `read` (повтор при 5xx), `findOrNull` (404 → `null`, строка 52), `write` (строка 61), `listRest` (строка 67).
  - `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — спека на настоящем процессе.
  - `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — спека на моке `Shell`.
- Паттерны:
  - `findOrNull` — образец «ожидаемая ошибка `gh` → `null`, прочие бросает»; `readUnlessPlanLimited` повторяет его для 403 плана.
  - Текст 403 — как у старого шага: `Rulesets.kt:200` `UPGRADE = "Upgrade to GitHub Pro"`, образец сообщения — `scripts/src/test/.../setup/RulesetsSpecData.kt:46`.
  - stderr в `ProcessShell` читается параллельно — так же пишется stdin.
- Зависимости: `gh` 2.103.0 — `gh api --help`: `--input file … (use "-" to read from standard input)`, `--slurp  Use with "--paginate" to return an array of all pages`.

## Структура файлов
Отвечает за ввод процесса:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/Shell.kt:7` — вход `run(command: List<String>, input: String? = null): ShellResult`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/ProcessShell.kt:19` — пишет `input` в stdin процесса параллельно с чтением вывода и закрывает; сбой записи не роняет вызов
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — случаи «вход до `cat`», «процесс не читает stdin»

Отвечает за вызовы `gh`:
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt` — `write(args, input)`, `readUnlessPlanLimited(args): String?`, `readPages(path): String`; `"--paginate"` → константа `PAGINATE`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — случаи записи с телом, 403 плана, всех страниц

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #225 (пункты 2, 6, «Поток данных») и решений 1–4 #258.
- Решения:
  - `input: String? = null` в интерфейсе `Shell` — вызовы `shell.run(command = …)` и заглушки `every { shell.run(command = …) }` компилируются и совпадают как прежде: Kotlin подставляет `input = null`.
  - stdin пишется в `CompletableFuture.runAsync` — синхронная запись ввода больше буфера канала (~64 КБ) заблокировалась бы, пока процесс ждёт, что прочитают его вывод.
  - Будущее записи не забирается (`get`/`join` нет): процесс закрыл stdin раньше — `IOException` остаётся в нём, `run` отдаёт код и stderr процесса (решение 2 #258). `try/catch` не нужен — нет проглоченного исключения для detekt (`SwallowedException`) и нет гонки в спеке: результат один, успела запись или нет.
  - Без `input` stdin не трогается — поведение как раньше (критерий #258).
  - `readUnlessPlanLimited` ловит по тексту `Upgrade to GitHub Pro`, как старый `Rulesets.kt:22`; метод отдельный, `findOrNull` не меняется (решение 3 #258).
  - `readPages(path)` — `gh api --paginate --slurp <path>?per_page=100`, без `--jq` (`gh` не сочетает `--slurp` с `--jq`); идёт через `read` — с повтором при 5xx. Новый метод, а не правка `listRest`: `listRest` нужен построчным вызовам.
  - Добавка `per_page` в `readPages` повторяет две строки `listRest` — без общей функции: с ней в `GitHub` 11 функций, порог detekt `TooManyFunctions` (11, приватные считаются); функция вне класса нарушает KT-NAME-3 (решение при ревью плана). `"--paginate"` встречается трижды — константа `PAGINATE` (KT-CLASS-3).
- Как вписывается в систему: только `:adapters`; вызывающих новых методов пока нет — их добавят подзадачи #165.
- Обратная совместимость: нужна — `Shell` и `GitHub.write(args)` вызывают `:scripts` и `:app`; сохраняется значением по умолчанию.
- Запасной: ввод пишется синхронно до чтения вывода — переходим, если асинхронная запись роняет порог покрытия или спеку на CI.
- Отклонено:
  - временный файл тела в обработчике — нужны `FileSystem` и `scratch`, файл остаётся после `kill -9` (груминг #225, п. 6);
  - `findOrNull(args, expected)` — `null` не различает «недоступно» и «нет» (груминг #225, п. 2);
  - `try/catch IOException` при записи stdin — проверить его детерминированно можно только вводом больше буфера канала, а это вычисление в тестовых данных (KT-TEST-6).

## Технические детали
- Структуры данных и изменения: `Shell.run(command: List<String>, input: String? = null): ShellResult`; `GitHub.write(args: List<String>, input: String? = null): String`; `GitHub.readUnlessPlanLimited(args: List<String>): String?`; `GitHub.readPages(path: String): String`.
- Параметры и форматы: тело — строка JSON, кодировка UTF-8 (`bufferedWriter()` по умолчанию); ответ `readPages` — `[[…страница 1…],[…страница 2…]]`.
- Поток обработки: `GitHub.write(args, input)` → `Shell.run(["gh"] + args, input)` → `ProcessShell`: старт → stderr и stdin в отдельных задачах → чтение stdout → `waitFor` → `ShellResult`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: слой `gh` умеет тело stdin, 403 плана и все страницы
  - [x] Задача 1: вход stdin у `Shell` и `ProcessShell`
  - [x] Задача 2: запись `gh` с телом
  - [x] Задача 3: чтение с 403 плана → `null`
  - [ ] Задача 4: все страницы REST-списка одним JSON
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Задача #225 разблокирована: `/execute 259 repository-settings` в новой сессии.

## PR 1: слой `gh` умеет тело stdin, 403 плана и все страницы
**Объём:** `Shell.kt`, `ProcessShell.kt` — вход stdin; `GitHub.kt` — три метода; `ProcessShellSpec`/`Data`, `GitHubSpec`/`Data` — случаи; ≈ 7 файлов

### Задача 1: вход stdin у `Shell` и `ProcessShell`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/Shell.kt:7` — параметр `input`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/shell/ProcessShell.kt:19` — запись stdin
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/shell/ProcessShellSpec.kt`, `ProcessShellSpecData.kt` — случаи с вводом

- [x] 1. Падающий тест: вход до `cat`; процесс не читает stdin и выходит с кодом 4.
  В `ProcessShellSpecData.kt` — после `makeMissingToolCommand()`:
  ```kotlin
  const val STDIN_TEXT = "{\"name\":\"ошибка\"}"

  fun makeCatCommand(): List<String> {
      return listOf(element = "cat")
  }

  fun makeCatResult(): ShellResult {
      return ShellResult(code = 0, out = "{\"name\":\"ошибка\"}", err = "")
  }

  // Процесс выходит, не читая stdin: запись ввода может упасть, run всё равно отдаёт код и stderr процесса.
  fun makeEarlyExitCommand(): List<String> {
      return listOf(
          "sh",
          "-c",
          "echo причина >&2; exit 4",
      )
  }

  fun makeEarlyExitResult(): ShellResult {
      return ShellResult(code = 4, out = "", err = "причина\n")
  }
  ```
  `const val STDIN_TEXT` — к остальным константам в начало файла, после `WORK_DIRECTORY_NAME`.
  В `ProcessShellSpec.kt` — после первого `withGivens`, перед `shouldThrowWithMessageTest`:
  ```kotlin
  withGivens(
      nameFn = { given -> "команда ${given.arg1} с вводом" },
      case(arg1 = makeCatCommand(), arg2 = STDIN_TEXT, arg3 = makeCatResult()),
      case(arg1 = makeEarlyExitCommand(), arg2 = STDIN_TEXT, arg3 = makeEarlyExitResult()),
  ) { command, input, expected ->
      shouldReturnTest(expected) {
          shell.run(command, input)
      }
  }
  ```
  Случаи без ввода (`echo`, ошибка, папка) остаются как есть — это проверка «без входа — как раньше».
- [x] 2. Запустить `./gradlew :adapters:test --tests '*ProcessShellSpec*'` — падает при компиляции: `Too many arguments for 'fun run(command: List<String>): ShellResult'`
- [x] 3. Минимальный код.
  `Shell.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.shell

  /**
   * Узкий слой внешних команд (`git`, `gh`): в спеках подменяется, логика тестируется без сети и репозитория.
   */
  interface Shell {

      /** [input] — текст в stdin процесса, например тело запроса `gh api --input -`; `null` — stdin не пишется. */
      fun run(command: List<String>, input: String? = null): ShellResult
  }
  ```
  `ProcessShell.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.shell

  import io.github.nakulov.standards.task.cli.TaskError
  import jakarta.inject.Inject
  import java.io.IOException
  import java.io.InputStream
  import java.io.OutputStream
  import java.nio.file.Path
  import java.util.concurrent.CompletableFuture

  /**
   * Запуск команды процессом в [directory]. Нет программы — [TaskError.Failure] с подсказкой.
   */
  class ProcessShell
  @Inject constructor(
      @TaskDirectory
      private val directory: Path,
  ) : Shell {

      override fun run(command: List<String>, input: String?): ShellResult {
          val program = command.first()
          val process = try {
              ProcessBuilder(command).directory(directory.toFile())
                  .start()
          } catch (error: IOException) {
              throw TaskError.Failure(
                  message = "не найдена команда $program — установите: brew install $program",
                  cause = error,
              )
          }
          // stderr читается параллельно: большой вывод в один поток не заблокирует процесс.
          val err = CompletableFuture.supplyAsync { readText(process.errorStream) }
          if (input != null) {
              // Ввод пишется параллельно с чтением вывода: большой ввод и большой вывод не ждут друг друга.
              // Результат записи не забирается: процесс закрыл stdin раньше — причину скажут его код и stderr.
              CompletableFuture.runAsync { writeText(process.outputStream, input) }
          }
          val out = readText(process.inputStream)
          return ShellResult(code = process.waitFor(), out = out, err = err.get())
      }

      private fun readText(stream: InputStream): String {
          return stream.bufferedReader()
              .readText()
      }

      private fun writeText(stream: OutputStream, text: String) {
          stream.bufferedWriter()
              .use { writer -> writer.write(text) }
      }
  }
  ```
  `use` закрывает stdin после записи: без этого `cat` ждёт конца ввода и не выходит.
- [x] 4. Запустить `./gradlew :adapters:test --tests '*ProcessShellSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL` (`:scripts` и `:app` вызывают `Shell` — проверка, что их вызовы и моки не изменились)
- [x] 6. Коммит `task commit --message-file <файл>` — тест и код вместе; «Задача плана: Задача 1: вход stdin у `Shell` и `ProcessShell`», «Файлы:» — четыре файла задачи

### Задача 2: запись `gh` с телом
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:61` — `write(args, input)`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — случай «запись с телом»

- [x] 1. Падающий тест: тело уходит в `Shell` вместе с командой.
  В `GitHubSpecData.kt` — константы к остальным, функции после `makeEditCommand()`:
  ```kotlin
  const val RULESET_BODY = "{\"name\":\"standards/dev\"}"
  const val RULESET_RESPONSE = "{\"id\":7}"

  fun makeRulesetCreateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/rulesets",
          "--input",
          "-",
      )
  }

  fun makeRulesetCreateCommand(): List<String> {
      return listOf(
          "gh",
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/rulesets",
          "--input",
          "-",
      )
  }

  fun makeRulesetCreateResult(): ShellResult {
      return ShellResult(code = 0, out = "{\"id\":7}\n", err = "")
  }
  ```
  В `GitHubSpec.kt` — после `given(name = "запись: 502 не повторяется")`:
  ```kotlin
  given(name = "запись с телом") {
      every {
          shell.run(command = makeRulesetCreateCommand(), input = RULESET_BODY)
      } returns makeRulesetCreateResult()
      `when` {
          val out = gitHub.write(makeRulesetCreateArgs(), input = RULESET_BODY)
          then {
              out shouldBe RULESET_RESPONSE
              verifySequence { shell.run(command = makeRulesetCreateCommand(), input = RULESET_BODY) }
          }
      }
  }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает при компиляции: `No parameter with name 'input' found` (у `GitHub.write`)
- [x] 3. Минимальный код. В `GitHub.kt` `write` целиком:
  ```kotlin
  /** [input] — тело запроса в stdin `gh`: в [args] для него — `--input -`. */
  fun write(args: List<String>, input: String? = null): String {
      val result = shell.run(command = listOf(GH) + args, input = input)
      return output(code = result.code, out = result.out, err = result.err)
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит `task commit --message-file <файл>` — тест и код вместе; «Задача плана: Задача 2: запись `gh` с телом»

### Задача 3: чтение с 403 плана → `null`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt` — `readUnlessPlanLimited(args)` после `findOrNull`, константа `PLAN_LIMITED`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — случаи «есть», «403 плана», «прочая ошибка»

- [x] 1. Падающий тест.
  В `GitHubSpecData.kt` — после `makeHttpNotFound()`:
  ```kotlin
  fun makePlanLimited(): ShellResult {
      return ShellResult(
          code = 1,
          out = "",
          err = "gh: Upgrade to GitHub Pro or make this repository public to enable this feature. (HTTP 403)\n",
      )
  }
  ```
  В `GitHubSpec.kt` — в конец спеки, после последнего `shouldThrowWithMessageTest`:
  ```kotlin
  withGivens(
      nameFn = { case -> "прочитать без 403 плана: ${case.arg1}" },
      case(arg1 = "есть", arg2 = makeTitleResult(), arg3 = TITLE),
      case(arg1 = "403 плана", arg2 = makePlanLimited(), arg3 = null),
  ) { name, result, expected ->
      shouldReturnTest(expected, options = TestOptions(name)) {
          every { shell.run(command = makeViewCommand()) } returns result
          gitHub.readUnlessPlanLimited(makeViewArgs())
      }
  }

  shouldThrowWithMessageTest<TaskError.Failure>(
      message = NOT_FOUND_MESSAGE,
      options = TestOptions(name = "прочитать без 403 плана: прочая ошибка"),
  ) {
      every { shell.run(command = makeViewCommand()) } returns makeNotFound()
      gitHub.readUnlessPlanLimited(makeViewArgs())
  }
  ```
  Имя задано: тот же `NOT_FOUND_MESSAGE` у теста `findOrNull` дал бы два теста с одним именем (форма — `UpdateCommandSpec.kt:95`).
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает при компиляции: `Unresolved reference 'readUnlessPlanLimited'`
- [x] 3. Минимальный код. В `GitHub.kt`:
  константа — к приватным константам над классом, после `NOT_FOUND`:
  ```kotlin
  private const val PLAN_LIMITED = "Upgrade to GitHub Pro"
  ```
  метод — сразу после `findOrNull`:
  ```kotlin
  /**
   * Чтение, где «недоступно на плане» — ответ, а не сбой: 403 «Upgrade to GitHub Pro» (приватный репозиторий на
   * бесплатном плане) → `null`, прочие ошибки — как у [read]. Не [findOrNull]: там `null` значит «нет».
   */
  fun readUnlessPlanLimited(args: List<String>): String? {
      return try {
          read(args)
      } catch (error: TaskError.Failure) {
          if (PLAN_LIMITED !in error.message.orEmpty()) throw error
          null
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит `task commit --message-file <файл>` — тест и код вместе; «Задача плана: Задача 3: чтение с 403 плана → `null`»

### Задача 4: все страницы REST-списка одним JSON
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:67` — `readPages(path)`, константа `PAGINATE` в `readPages`, `listRest`, `listGraphql`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — пути с `?` и без

- [ ] 1. Падающий тест.
  В `GitHubSpecData.kt` — константы к остальным, функции после `makeRestListCommand()`:
  ```kotlin
  const val LABELS_PATH = "repos/owner/repo/labels"
  const val PAGES = "[[{\"id\":1}],[{\"id\":2}]]"

  fun makeLabelsPagesCommand(): List<String> {
      return listOf(
          "gh",
          "api",
          "--paginate",
          "--slurp",
          "repos/owner/repo/labels?per_page=100",
      )
  }

  fun makeIssuesPagesCommand(): List<String> {
      return listOf(
          "gh",
          "api",
          "--paginate",
          "--slurp",
          "repos/owner/repo/issues?state=open&per_page=100",
      )
  }

  /** Вывод `--paginate --slurp` по двум страницам — массив страниц, в конце перевод строки. */
  fun makePagesResult(): ShellResult {
      return ShellResult(code = 0, out = "[[{\"id\":1}],[{\"id\":2}]]\n", err = "")
  }
  ```
  В `GitHubSpec.kt` — после `given(name = "REST-список")`:
  ```kotlin
  withGivens(
      nameFn = { case -> "все страницы: ${case.arg1}" },
      case(arg1 = LABELS_PATH, arg2 = makeLabelsPagesCommand()),
      case(arg1 = OPEN_ISSUES_PATH, arg2 = makeIssuesPagesCommand()),
  ) { path, command ->
      shouldReturnTest(PAGES) {
          every { shell.run(command) } returns makePagesResult()
          gitHub.readPages(path)
      }
  }
  ```
  Заглушка — точной командой: другие аргументы — у мока нет ответа, случай падает.
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает при компиляции: `Unresolved reference 'readPages'`
- [ ] 3. Минимальный код. В `GitHub.kt`:
  константа — к приватным константам над классом, после `PAGE`:
  ```kotlin
  private const val PAGINATE = "--paginate"
  ```
  `readPages` — сразу перед `listRest`:
  ```kotlin
  /**
   * Все страницы REST-списка [path] одним JSON — массив страниц (`--paginate --slurp`), для разбора в DTO. `--jq` с
   * `--slurp` `gh` не сочетает: построчный список — [listRest].
   */
  fun readPages(path: String): String {
      val separator = if ("?" in path) "&" else "?"
      val args = listOf(
          API,
          PAGINATE,
          "--slurp",
          "$path$separator$PAGE",
      )
      return read(args)
  }
  ```
  Добавка `per_page` повторяет две строки `listRest`, общей функции нет: с ней в классе 11 функций — порог detekt `TooManyFunctions`, а функция вне класса нарушает KT-NAME-3 (решение пользователя при ревью плана).
  в `listRest` — только `"--paginate"` → `PAGINATE`; строка вызова — по KT-FMT-11:
  ```kotlin
  return lines(
      text = read(
          args = listOf(
              API,
              PAGINATE,
              "$path$separator$PAGE",
              "--jq",
              jq,
          ),
      ),
  )
  ```
  в `listGraphql` строку аргументов:
  ```kotlin
  val queryArgs = listOf(
      API,
      "graphql",
      PAGINATE,
      "-f",
      "query=$query",
  )
  val args = queryArgs + fields + listOf("--jq", jq)
  ```
  Строки поменялись из-за `PAGINATE` — вызов на 5 аргументов разнесён по KT-FMT-11.
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — `BUILD SUCCESSFUL` (прежние «REST-список» и «GraphQL-список» тоже зелёные — аргументы не изменились)
- [ ] 5. Запустить `./gradlew :adapters:check :scripts:check :app:check` — `BUILD SUCCESSFUL` (`listRest` и `listGraphql` вызывают `:scripts` и `:app`)
- [ ] 6. Коммит `task commit --message-file <файл>` — тест и код вместе; «Задача плана: Задача 4: все страницы REST-списка одним JSON»

### Приёмка
- [ ] Что даёт этот PR — проверено: `ProcessShellSpec` и `GitHubSpec` содержат все случаи критериев цели
- [ ] Крайние случаи обработаны: процесс не читает stdin; 403 не плана (404) бросает; путь с `?` и без
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам; существующие моки `Shell` не менялись — `git diff origin/dev --stat` содержит только 7 файлов карты и план

## Открыто
- нет
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: нет — новые методы вызывают подзадачи #165; ручные сценарии (ruleset на приватном репозитории, тело через stdin) проверяются там.

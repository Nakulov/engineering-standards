# task ставится на машину и обновляется сам

**Цель:** `task` — установленная программа (`~/.local/share/engineering-standards/task`, ссылка `~/.local/bin/task`), которую CI публикует при слиянии в `dev`, а `task update` ставит последнюю версию; bash-запускатели `scripts/task`, `scripts/task-wrapper`, `scripts/setup` уходят.
**Архитектура:** `:scripts` собирается плагином `application`: программа, библиотеки и шаблоны `templates/` — одна установка; `installDist` ставит её из исходников, CI публикует архив `distZip` в GitHub Packages под номером `1.0.<номер запуска>`. `task update` (новая команда) сравнивает установленную версию с последней и ставит архив целиком; `task setup` ставит ссылку; хук сессии вызывает `task update`.
**Стек:** Kotlin 2.4 (рабочий код до PR 7 — язык и API 2.2, только stdlib и JDK: его ещё компилирует старый `scripts/task` голым `kotlinc`), Gradle 9 (`application`, `maven-publish`), GitHub Actions, GitHub Packages (Maven), Kotest + KotestKit, MockK, Jimfs 1.3.2.

---

## Ограничения
- Не трогать: `scripts/src/main/**` — код команд не меняется (решение 6 задачи), кроме `Main.kt`, `SetupMain.kt`, `TaskWrapper.kt` (→ `TaskLink.kt`) и новых файлов `task/cli/PluginRoot.kt`, `setup/StandardRepository.kt`, `task/install/*` — изменено при плане.
- Рабочий код в PR 1–6 компилируется голым `kotlinc` языка 2.2 без библиотек: `scripts/task` (`scripts/task:42-43`) живёт до PR 7, ограничение `build.gradle.kts:9-16` снимается в PR 8. Только stdlib Kotlin и JDK; Jimfs — только в тестах.
- Новый код — по правилу эпика #107: файлы через `java.nio.file` (`Path`, `FileSystem`), в тестах Jimfs и `mockk` своих интерфейсов, без `System.*`, создания файлов на диске и процессов; реальная реализация скачивания (`UrlDownload`) проверяется один раз на реальной системе — ресурсы тестов по адресу `file:`, как `ProcessShellSpec` (#162 решение 4).
- Файлы данных спек — только функции `make…` и константы (detekt `SpecDataContent`, KT-TEST-2/3/5).
- Затронутые Kotlin-файлы — без записей в бейзлайне: нарушения исправляются в коде того же блока; записи удалённых файлов и спеки хука уходят из `scripts/detekt-baseline-test.xml` в PR 8.
- Существующие спеки, которые проверяют bash процессом (`SessionStartHookSpec`), остаются «Вне стандарта» — их переезд в `repo-checks` — #166.
- Репозиторий публичный: в workflow, задаче и PR — ни секретов, ни имён сторонних библиотек и проектов.
- На машине — JDK 21; Kotlin CLI не нужен.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: установка `task` командой `installDist`, публикация архива из CI, команда `task update`, ссылка `~/.local/bin/task` шагом `task setup`, вызов `task update` хуком сессии; удаление bash-запускателей.
- Какую проблему решает, что даёт: в рабочем коде можно подключать библиотеки (`implementation` из `gradle/libs.versions.toml`) — без этого остальные подзадачи #107 не начать; нет компиляции на машине человека, нет кеша jar по хешу, нет Kotlin CLI; `task` один и тот же в терминале и в сессии Claude.
- Как встраивается: скиллы и Claude Code вызывают `task`, как раньше — его находит `~/.local/bin` в PATH (проверено: PATH инструмента Bash у Claude содержит `~/.local/bin`); `setup` — подкоманда `task setup`.
- Критерии цели:
  - CI при слиянии в `dev` публикует архив `task` под версией `1.0.<номер запуска>`;
  - `./gradlew :scripts:installDist` и `~/.local/share/engineering-standards/task/bin/task setup` ставят `task` и ссылку `~/.local/bin/task`;
  - `task update` ставит последнюю опубликованную версию, если она новее установленной; хук сессии вызывает его при старте;
  - `scripts/task`, `scripts/task-wrapper`, `scripts/setup` удалены; на машине только JDK 21;
  - `./gradlew :scripts:check` зелёный.

## Контекст
- Задействованные файлы:
  - `scripts/build.gradle.kts` — ограничение языка 2.2 ради `kotlinc` (9-16), порог покрытия 97 (24-26), исключение точек входа из Kover (29-37), свойства тестов (39-54);
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — точка входа `task`: `TASK_PLUGIN_ROOT` (40), таблица команд (52-69), шаблон этапа (65);
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — точка входа `setup`: `TASK_PLUGIN_ROOT` (19), шаги (24-46);
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettings.kt:28` — репозиторий стандарта узнаётся по `pluginRoot == git root`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskWrapper.kt` — шаг копирует `scripts/task-wrapper` в `~/.local/bin/task`, метка `# engineering-standards task-wrapper`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/shell/Shell.kt`, `ShellResult.kt` — интерфейс внешних команд, переиспользуется для `gh auth token`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Command.kt`, `Console.kt`, `TaskError.kt` — подкоманда, вывод, ошибки (`Failure` — код 2);
  - `hooks/session-start` — PATH к `scripts/` (10-18), запись корня плагина (20-27), правила в контекст (29-37);
  - `scripts/task`, `scripts/setup`, `scripts/task-wrapper` — bash-запускатели, уходят;
  - спеки: `task/cli/TaskLauncherSpec*` (bash-запускатель, `LauncherRun`), `plugin/TaskWrapperScriptSpec*`, `setup/TaskWrapperSpec*`, `plugin/SessionStartHookSpec*`;
  - `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи затронутых файлов;
  - `README.md:39-52` — «Подключение»; `docs/commands/README.md`, `docs/commands/setup.md`, `docs/README.md:13` (BANK-5).
- Паттерны: `Setup.Step` и `Finding` — шаг `setup` (`TaskWrapper.kt`); `Command` — подкоманда в таблице `Main.kt`; `withGivens` с именем случая в `arg1` и `TestOptions(name)` (`TaskLauncherSpec.kt`); реальный адаптер проверяется на реальной системе один раз (`ProcessShellSpec`).
- Зависимости: `application`, `maven-publish` — из Gradle; `com.google.jimfs:jimfs:1.3.2` (Maven Central, 18.08.2026) — только тесты. Пробы при плане (2026-11-28): `installDist` + ссылка из PATH запускают программу с аргументами и кодом выхода; Jimfs с видом `posix` хранит права, ссылки работают; `deleteRecursively()` с несуществующей папкой не падает; `jar:` на не-архив — `ZipException`, `file:` на нет файла — `FileNotFoundException`.

## Структура файлов
PR 1 — `task` ставится командой `installDist` и берёт шаблоны из папки установки:
- Изменить: `scripts/build.gradle.kts` — `application`, версия из `-Ptask.version`, шаблоны и `VERSION` в установке, папка установки, Jimfs в тестах
- Изменить: `gradle/libs.versions.toml` — Jimfs
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/PluginRoot.kt` — корень шаблонов: `TASK_PLUGIN_ROOT` или папка установки; вход: `findPluginRoot(environment: String?, jar: String): String`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/PluginRootSpec.kt` — оба источника корня
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardRepository.kt` — корень репозитория стандарта по манифесту плагина; вход: `findStandardRepository(directory: Path): Path?`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt` — стандарт, его подпапка, другой плагин, проект
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — `findPluginRoot`, `main` разбит, бейзлайн
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — `findPluginRoot`, корень для `PluginSettings`, бейзлайн
- Изменить: `scripts/detekt-baseline-main.xml` — записи `Main.kt`, `SetupMain.kt`

PR 2 — CI публикует архив `task`:
- Изменить: `scripts/build.gradle.kts` — публикация `distZip` в GitHub Packages
- Создать: `.github/workflows/publish-task.yml` — публикация при слиянии в `dev`

PR 3 — архив `task` распаковывается в папку установки:
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/TaskInstallation.kt` — версия установки и замена архивом; вход: `readVersion(): String?`, `install(archive: ByteArray)`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt` — версия, установка, права, замена старой
- Создать: `scripts/src/test/resources/install/task-1.0.2.zip`, `task-broken.zip` — образец архива и он же оборванный

PR 4 — `task` получает доступ к GitHub Packages:
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/Download.kt` — интерфейс скачивания; вход: `read(url: String, token: String): ByteArray?`
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/UrlDownload.kt` — реальное скачивание с токеном
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt`, `scripts/src/test/resources/download/sample.txt` — файл есть, нет, сбой
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/GitHubToken.kt` — токен из `gpr.key` или `gh`; вход: `find(): String`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt` — источники токена, нет токена

PR 5 — `task update` ставит последнюю версию:
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/UpdateCommand.kt` — команда `task update`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`, `scripts/src/test/resources/update/maven-metadata.xml`, `maven-metadata-later.xml` — не установлен, старше, последняя, порядок номеров, сбои
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — `update` в таблице команд
- Создать: `docs/commands/update.md` — файл команды
- Изменить: `docs/commands/README.md` — строка `task update`

PR 6 — `task setup` ставит ссылку `~/.local/bin/task`:
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskLink.kt` — шаг ссылки; заменяет `TaskWrapper.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkSpec.kt`, `TaskLinkSpecData.kt` — нет установки, нет ссылки, ссылка, старая обёртка, чужой `task`, PATH, сбой записи
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskWrapper.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskWrapperSpec.kt`, `TaskWrapperSpecData.kt`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — `TaskLink`, `runSetup` для `task setup`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — подкоманда `setup`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — записи `TaskWrapper*`

PR 7 — сессия Claude работает с установленным `task`, bash-запускатели уходят:
- Изменить: `hooks/session-start` — `task update` вместо PATH и записи корня
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/SessionStartHookSpec.kt`, `SessionStartHookSpecData.kt` — установлен, обновление упало, не установлен
- Удалить: `scripts/task`, `scripts/setup`, `scripts/task-wrapper`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/TaskWrapperScriptSpec.kt`, `TaskWrapperScriptSpecData.kt`

PR 8 — сборка и документация без bash-запускателей:
- Изменить: `scripts/build.gradle.kts` — без ограничения языка 2.2 и свойств запускателей
- Изменить: `scripts/detekt-baseline-test.xml` — записи удалённых спек и спеки хука
- Изменить: `README.md:39-57` — установка, обновление, ссылка
- Изменить: `docs/commands/README.md`, `docs/commands/setup.md`, `docs/README.md:13` — `setup` → `task setup`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/PluginRoot.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/PluginRootSpec.kt` — корень шаблонов только из папки установки; вход: `findPluginRoot(jar: String): String`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — сборка `setup` (`runSetup`, `makeSteps`) из `SetupMain.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — отдельной точки входа `setup` больше нет

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: изменено при плане — установленная программа вместо запускателя: заменяет решения 2 («версия = хеш исходников») и 4 («запускатель скачивает jar хеша, нет — собирает локально») груминга #160 и «Решено в работе» про `scripts/task.main.kts`, `Launcher.kt` и Kotlin CLI. Решение 6 («код команд не меняется») смягчено: меняются `Main.kt` (шаблоны от установки, `update`, подкоманда `setup`), `SetupMain.kt` (в PR 8 уходит в `Main.kt`), `TaskWrapper.kt` → `TaskLink.kt`; новые `PluginRoot.kt`, `StandardRepository.kt`, `task/install/*`; остальные команды не трогаются. Решения 3 (GitHub Packages, `maven-publish`) и 5 (токен из `gpr.key` или `gh`) остаются.
- Решения:
  - рабочий `task` на машине — последний слитый в `dev` (#107 п. 8: им делаются PR задач); код ветки проверяют тесты Gradle — запускать его как рабочий инструмент не нужно, поэтому кеш по хешу и локальная сборка на каждый запуск не нужны;
  - версия — `1.0.<номер запуска workflow>`: растёт с каждым выпуском; сравнивается по последнему числу (`1.0.10` новее `1.0.9`); локальная сборка — `1.0.0`, младше любого выпуска;
  - номер версии — файл `VERSION` в корне установки: `task update` сравнивает установленную версию, а не версию запущенной программы;
  - шаблоны `templates/` — внутри установки: папку плагина искать не нужно, шаблоны той же версии, что и код; `TASK_PLUGIN_ROOT` старого запускателя — запасной путь, пока жив `scripts/task` (до PR 7), убирается в PR 8;
  - `PluginSettings` не меняется: `setup` передаёт ему корень репозитория стандарта (`findStandardRepository`), в репозитории стандарта плагин сессии — сам репозиторий (`claude --plugin-dir .`), сравнение корней снова верно;
  - установка — целиком и без потери прежней: новая версия распаковывается рядом (`task.new-<uuid>`, своя папка на запуск — две сессии не мешают друг другу), без `VERSION` или с `IOException` распаковки — сбой «архив task повреждён», прежняя не тронута; затем прежняя → `task.old-<uuid>`, новая → `task`, прежняя удаляется; не встала новая — прежняя возвращается; `bin/*` — права `rwxr-xr-x`;
  - скачивание — `URLConnection` с Basic `token:<токен>` и таймаутами (соединение 5 с, чтение 30 с): хук зовёт `task update` при каждом старте сессии, без таймаута зависшая сеть повесила бы сессию; 404 и нет файла — `null`, прочие `IOException` (и таймаут) — сбой с подсказкой;
  - `task setup` — подкоманда: `Main.kt` передаёт её `runSetup` до таблицы команд; в `task --help` её нет — список команд переделывает #164;
  - хук зовёт установленную программу по пути `~/.local/share/engineering-standards/task/bin/task`, а не `task` из PATH: чужой `task` (go-task) не получит `update`; вывод `update` — в stderr (stdout хука — контекст сессии);
  - CI только публикует, тесты не запускает: проверки идут до PR; публикация — при изменении `scripts/`, `templates/`, `gradle/`, `settings.gradle.kts`;
  - `task` в `-C <копия>` — тот же установленный: папку разбирает `WorkingDirectory.kt`, перенаправление в копию не нужно;
  - М2 старого ревью (тест `task-version`) снят вместе со скриптом; В1, В2, М1 — про bash-запускатель, сняты вместе с ним.
- Как вписывается в систему: `~/.local/bin/task` — единственная точка запуска в терминале и в сессии; хук больше не правит PATH и не пишет корень плагина.
- Обратная совместимость: нужна при переходе одной машины — `TaskLink` заменяет обёртку прошлых версий (метка `# engineering-standards task-wrapper`) ссылкой; старый кеш `~/.cache/engineering-standards/task-*.jar` не используется.
- Запасной: только установка из исходников (`installDist`) без публикации — переходим, если публикация в GitHub Packages из CI не заработает (доступ `GITHUB_TOKEN` к пакетам); `task update` тогда не входит.
- Отклонено:
  - запускатель на Kotlin-скрипте (`task.main.kts` + `Launcher.kt`, Kotlin CLI) — лишний инструмент на машине, три JVM на вызов из терминала, системные реализации вне detekt и тестов;
  - запускатель с версией по хешу, кешем jar и локальной сборкой — решает запуск кода ветки как рабочего инструмента, который не нужен (#107 п. 8);
  - отдельная программа `setup` рядом с `task` — вторая ссылка в `~/.local/bin`, общее имя `setup` легко занять другой программой;
  - правка `PluginSettings.kt` (узнавать стандарт по манифесту) — его спека и данные дают ≈ 25 записей бейзлайна и переименование `read…`/`write…`; корень передаёт `SetupMain`;
  - обновление только через `setup` вручную — скилл новой версии плагина вызовет опцию, которой нет в старом `task`.

## Технические детали
- Структуры данных и изменения:
  - установка: `~/.local/share/engineering-standards/task/` — `bin/task` (скрипт Gradle), `lib/*.jar`, `templates/…`, `VERSION`;
  - Maven-артефакт `io.github.nakulov.standards:task:<версия>`, файл `task-<версия>.zip`, внутри — папка `task-<версия>/`;
  - ссылка `~/.local/bin/task` → `~/.local/share/engineering-standards/task/bin/task`.
- Параметры и форматы:
  - версия — `-Ptask.version=1.0.<N>` (CI), по умолчанию `1.0.0`; `VERSION` — версия и перевод строки;
  - адреса: `https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task/maven-metadata.xml`, `…/task/<версия>/task-<версия>.zip`;
  - сообщения `task update` (stdout): «task <версия> — последняя версия»; «task обновлён: <было или «не установлен»> → <версия>»; сбои (код 2): «в GitHub Packages нет версий task — опубликуйте: слияние в dev», «нет архива task <версия> в GitHub Packages», «нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages», «архив task повреждён — повторите task update», «task не заменён — повторите task update», «нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties», «task update — без аргументов».
- Поток обработки: `task update` → токен (`gpr.key`, иначе `gh auth token`) → `maven-metadata.xml` → наибольший номер → не новее установленного — строка и выход → архив → распаковка в `task.new-<uuid>` → проверка `VERSION` → прежняя в `task.old-<uuid>` → новая на место → удаление прежней → строка.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: task ставится командой installDist и берёт шаблоны из папки установки
  - [x] Задача 1: Сборка — программа с шаблонами и установка
  - [x] Задача 2: Корень шаблонов — `TASK_PLUGIN_ROOT` или папка установки
  - [x] Задача 3: Репозиторий стандарта по манифесту плагина
  - [x] Задача 4: `task` берёт шаблоны от корня
  - [x] Задача 5: `setup` берёт шаблоны от корня
  - [x] Приёмка
- PR 2: CI публикует архив task
  - [x] Задача 6: Публикация архива в Gradle
  - [x] Задача 7: Workflow публикации
  - [x] Приёмка
- PR 3: архив task распаковывается в папку установки
  - [x] Задача 8: Установка из архива
  - [x] Приёмка
- PR 4: task получает доступ к GitHub Packages
  - [x] Задача 9: Скачивание по адресу с токеном
  - [x] Задача 10: Токен GitHub
  - [x] Приёмка
- PR 5: task update ставит последнюю версию
  - [x] Задача 11: Команда `task update`
  - [x] Задача 12: Документация `task update`
  - [x] Приёмка
- PR 6: task setup ставит ссылку ~/.local/bin/task
  - [x] Задача 13: Шаг ссылки `TaskLink`
  - [x] Задача 14: `task setup`
  - [x] Приёмка
- PR 7: сессия Claude работает с установленным task, bash-запускатели уходят
  - [x] Задача 15: Хук ставит свежий `task`, bash-запускатели уходят
  - [x] Приёмка
- PR 8: сборка и документация без bash-запускателей
  - [x] Задача 16: Сборка и бейзлайн без запускателей
  - [x] Задача 17: Документация установки и `task setup`
  - [x] Задача 18: Без запасного пути `TASK_PLUGIN_ROOT` и `SetupMain.kt`
  - [x] Задача 19: Исправления по ревью
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Доступ `GITHUB_TOKEN` этого репозитория к пакету KotestKit (настройки пакета, «Manage Actions access») — до первого запуска workflow.
- После слияния итогового PR в `dev`: первый запуск workflow — архив в Packages репозитория.
- PR #168 закрыт без слияния, ветка `task/160-task-jar-delivery` и ворктри `.worktrees/task-jar-delivery` удалены — сразу после утверждения плана.
- Ручные проверки — раздел «После завершения».

## PR 1: task ставится командой installDist и берёт шаблоны из папки установки
**Объём:** `scripts/build.gradle.kts`, `gradle/libs.versions.toml`, `PluginRoot.kt`, `PluginRootSpec.kt`, `StandardRepository.kt`, `StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`, `Main.kt`, `SetupMain.kt`, `scripts/detekt-baseline-main.xml`; ≈ 10 файлов

### Задача 1: Сборка — программа с шаблонами и установка
- Изменить: `scripts/build.gradle.kts` — `application`, версия, шаблоны и `VERSION`, папка установки, Jimfs
- Изменить: `gradle/libs.versions.toml` — Jimfs

- [x] 1. Тест: не применим — конфигурация сборки; проверка — установка и запуск (шаг 4).
- [x] 2. Запустить `./gradlew :scripts:installDist` — падает: `Task 'installDist' not found in project ':scripts'`.
- [x] 3. Код. `gradle/libs.versions.toml` — в `[versions]` после `detekt`:
  ```toml
  jimfs = "1.3.2"
  ```
  в `[libraries]` после `detekt-gradle-plugin`:
  ```toml
  jimfs = { module = "com.google.jimfs:jimfs", version.ref = "jimfs" }
  ```
  `scripts/build.gradle.kts` — `plugins`:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      application
      id("standards.kotlin")
  }

  // Номер версии установки: CI передаёт номер выпуска (-Ptask.version=1.0.<номер запуска>); локальная сборка — 1.0.0,
  // младше любого выпуска: task update ставит поверх неё опубликованную версию.
  version = providers.gradleProperty(/* propertyName = */ "task.version")
      .getOrElse(/* defaultValue = */ "1.0.0")
  ```
  блок `tasks.named<KotlinCompile>("compileKotlin")` с комментарием над ним — без изменений; после него:
  ```kotlin
  application {
      applicationName = "task"
      mainClass = "io.github.nakulov.standards.task.cli.MainKt"
  }

  // Номер версии — файлом VERSION в корне установки: по нему task update сравнивает установленную версию с последней.
  val versionFile = tasks.register(/* name = */ "taskVersionFile") {
      val file = layout.buildDirectory.file(/* path = */ "task-version/VERSION")
      val value = version.toString()
      inputs.property(/* name = */ "version", value)
      outputs.file(file)
      doLast {
          file.get().asFile.writeText(text = "$value\n")
      }
  }

  // Шаблоны плагина — внутри установки, той же версии, что и код: task stage и setup читают их от корня установки.
  distributions {
      main {
          distributionBaseName = "task"
          contents {
              from(rootProject.file(/* path = */ "templates")) {
                  into(/* destPath = */ "templates")
              }
              from(versionFile)
          }
      }
  }

  // Установка — одна на пользователя; ссылку ~/.local/bin/task на её bin/task ставит task setup.
  val home = providers.systemProperty(/* propertyName = */ "user.home")
      .get()
  tasks.installDist {
      destinationDir = file(/* path = */ "$home/.local/share/engineering-standards/task")
  }
  ```
  `dependencies`:
  ```kotlin
  dependencies {
      testImplementation(libs.jimfs)
      testImplementation(libs.kotestkit)
      testImplementation(libs.mockk)
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:installDist` — `BUILD SUCCESSFUL`; `ls ~/.local/share/engineering-standards/task` — `VERSION bin lib templates`; `cat ~/.local/share/engineering-standards/task/VERSION` — `1.0.0`; `~/.local/share/engineering-standards/task/bin/task --help` — первая строка `task — механика процесса: ветки, PR, доска. Команды:`; `scripts/task --help` — та же строка (старый запускатель жив).
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `scripts/build.gradle.kts`, `gradle/libs.versions.toml`.

### Задача 2: Корень шаблонов — `TASK_PLUGIN_ROOT` или папка установки
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/PluginRoot.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/PluginRootSpec.kt`

- [x] 1. Падающий тест — `PluginRootSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  private const val PLUGIN_ROOT = "/Users/u/projects/engineering-standards"
  private const val INSTALL_ROOT = "/Users/u/.local/share/engineering-standards/task"

  class PluginRootSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "корень шаблонов, TASK_PLUGIN_ROOT: ${case.arg1}" },
          case(arg1 = PLUGIN_ROOT, arg2 = PLUGIN_ROOT),
          case(arg1 = null, arg2 = INSTALL_ROOT),
      ) { environment, expected ->
          shouldReturnTest(expected) {
              findPluginRoot(environment, jar = "$INSTALL_ROOT/lib/scripts-1.0.3.jar")
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*PluginRootSpec*'` — падает: `Unresolved reference 'findPluginRoot'`.
- [x] 3. Код — `PluginRoot.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.io.File

  /**
   * Корень шаблонов плагина: [environment] (`TASK_PLUGIN_ROOT` старого запускателя `scripts/task`), иначе папка
   * установки — [jar] программы лежит в её `lib/`, шаблоны — в её `templates/`.
   */
  fun findPluginRoot(environment: String?, jar: String): String {
      if (environment != null) {
          return environment
      }
      return File(jar).parentFile
          .parent
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*PluginRootSpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `PluginRoot.kt`, `PluginRootSpec.kt`.

### Задача 3: Репозиторий стандарта по манифесту плагина
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardRepository.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`

- [x] 1. Падающий тест — `StandardRepositorySpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val STANDARD_ROOT = "/work/engineering-standards"
  const val OTHER_PLUGIN_ROOT = "/work/other-plugin"
  const val PLAIN_PROJECT = "/work/project"
  const val STANDARD_MANIFEST = "{\n  \"name\": \"engineering-standards\"\n}\n"
  const val OTHER_MANIFEST = "{\n  \"name\": \"other-plugin\"\n}\n"

  // Три репозитория в памяти: стандарт, другой плагин и проект без манифеста.
  fun makeRepositoriesFileSystem(): FileSystem {
      val fileSystem = Jimfs.newFileSystem(Configuration.unix())
      makeManifest(fileSystem, root = STANDARD_ROOT, text = STANDARD_MANIFEST)
      makeManifest(fileSystem, root = OTHER_PLUGIN_ROOT, text = OTHER_MANIFEST)
      fileSystem.getPath(PLAIN_PROJECT)
          .createDirectories()
      return fileSystem
  }

  private fun makeManifest(
      fileSystem: FileSystem,
      root: String,
      text: String,
  ): Path {
      val manifest = fileSystem.getPath(root, /* ...more = */ ".claude-plugin/plugin.json")
      manifest.parent
          .createDirectories()
      manifest.writeText(text)
      return manifest
  }
  ```
  `StandardRepositorySpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class StandardRepositorySpec : BehaviorSpec({
      val fileSystem = makeRepositoriesFileSystem()

      withGivens(
          nameFn = { case -> "репозиторий стандарта для папки ${case.arg1}" },
          case(arg1 = STANDARD_ROOT, arg2 = fileSystem.getPath(STANDARD_ROOT)),
          case(arg1 = "$STANDARD_ROOT/scripts/src", arg2 = fileSystem.getPath(STANDARD_ROOT)),
          case(arg1 = OTHER_PLUGIN_ROOT, arg2 = null),
          case(arg1 = PLAIN_PROJECT, arg2 = null),
      ) { directory, expected ->
          shouldReturnTest(expected) {
              findStandardRepository(fileSystem.getPath(directory))
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*StandardRepositorySpec*'` — падает: `Unresolved reference 'findStandardRepository'`.
- [x] 3. Код — `StandardRepository.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import java.nio.file.Path
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.readText

  private const val MANIFEST = ".claude-plugin/plugin.json"
  private const val STANDARD_NAME = "\"name\": \"engineering-standards\""

  /**
   * Корень репозитория самого стандарта, в котором лежит [directory]: ближайшая папка вверх с манифестом плагина
   * engineering-standards; не стандарт — `null`. В нём плагин сессии — сам репозиторий (`claude --plugin-dir .`).
   */
  fun findStandardRepository(directory: Path): Path? {
      return generateSequence(directory) { folder -> folder.parent }
          .map { folder -> folder.resolve(MANIFEST) }
          .firstOrNull { manifest -> manifest.isRegularFile() && STANDARD_NAME in manifest.readText() }
          ?.parent
          ?.parent
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*StandardRepositorySpec*'` — `BUILD SUCCESSFUL`.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `StandardRepository.kt`, `StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`.

### Задача 4: `task` берёт шаблоны от корня
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — `findPluginRoot`; `main` → `main` + `makeCommands` + `makePublisher` (бейзлайн `LongMethod`); имена литералов Java (бейзлайн `NamedLiteralArgument` ×4)
- Изменить: `scripts/detekt-baseline-main.xml` — удалить 5 строк `Main.kt`

- [x] 1. Тест: не применим — точка входа исключена из Kover (`exitProcess`, KT-TEST-7); логика — в `findPluginRoot` (задача 2). Проверка — запуск установленного `task` (шаг 4).
- [x] 2. Удалить из `scripts/detekt-baseline-main.xml` строки `<ID>LongMethod:Main.kt:fun main</ID>`, `<ID>NamedLiteralArgument:Main.kt:"TASK_DEBUG"</ID>`, `<ID>NamedLiteralArgument:Main.kt:"TASK_PLUGIN_ROOT"</ID>`, `<ID>NamedLiteralArgument:Main.kt:"templates/github/stage.md"</ID>`, `<ID>NamedLiteralArgument:Main.kt:"user.dir"</ID>`; запустить `./gradlew :scripts:detektMain` — падает: `LongMethod` и `NamedLiteralArgument` в `Main.kt`.
- [x] 3. Код — `Main.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.standards.task.board.Board
  import io.github.nakulov.standards.task.command.CheckRunner
  import io.github.nakulov.standards.task.command.CommitCommand
  import io.github.nakulov.standards.task.command.DoneCommand
  import io.github.nakulov.standards.task.command.FinalCommand
  import io.github.nakulov.standards.task.command.GroomedCommand
  import io.github.nakulov.standards.task.command.NewCommand
  import io.github.nakulov.standards.task.command.PlanArchive
  import io.github.nakulov.standards.task.command.PlanCommand
  import io.github.nakulov.standards.task.command.PrCommand
  import io.github.nakulov.standards.task.command.Publisher
  import io.github.nakulov.standards.task.command.StageCommand
  import io.github.nakulov.standards.task.command.StartCommand
  import io.github.nakulov.standards.task.command.WorktreeFiles
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.Issues
  import io.github.nakulov.standards.task.github.PullRequests
  import io.github.nakulov.standards.task.shell.ProcessShell
  import io.github.nakulov.standards.task.shell.Shell
  import java.io.File
  import kotlin.system.exitProcess

  /**
   * Точка входа `task`. Шаблоны плагина — от корня из `TASK_PLUGIN_ROOT`, если он задан, иначе от папки установки
   * ([findPluginRoot]). Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]).
   */
  fun main(args: Array<String>) {
      val invocation = try {
          WorkingDirectory(current = File(System.getProperty(/* key = */ "user.dir"))).split(args.toList())
      } catch (error: TaskError) {
          val message = error.message
              .orEmpty()
          SystemConsole.error(message)
          exitProcess(error.exitCode)
      }
      val location = Task::class.java
          .protectionDomain
          .codeSource
          .location
      val jar = File(location.toURI()).path
      val pluginRoot = File(findPluginRoot(System.getenv(/* name = */ "TASK_PLUGIN_ROOT"), jar))
      val task = Task(
          commands = makeCommands(invocation.directory, pluginRoot),
          console = SystemConsole,
          debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
      )
      exitProcess(task.run(invocation.args))
  }

  private fun makeCommands(directory: File, pluginRoot: File): Map<String, Command> {
      val shell = ProcessShell(directory)
      val pause = { millis: Long -> Thread.sleep(millis) }
      val gitHub = GitHub(shell, pause)
      val git = Git(shell)
      val issues = Issues(gitHub)
      val board = Board(gitHub, pause)
      val pullRequests = PullRequests(gitHub)
      val publisher = makePublisher(
          shell = shell,
          git = git,
          issues = issues,
          pullRequests = pullRequests,
      )
      val stageTemplate = File(pluginRoot, /* child = */ "templates/github/stage.md")
      return mapOf(
          "start" to StartCommand(git = git, issues = issues, board = board, files = WorktreeFiles(git)),
          "pr" to PrCommand(
              git = git,
              issues = issues,
              board = board,
              pullRequests = pullRequests,
              publisher = publisher,
          ),
          "done" to DoneCommand(git, issues, board),
          "final" to FinalCommand(git = git, issues = issues, board = board, publisher = publisher),
          "stage" to StageCommand(gitHub, stageTemplate),
          "new" to NewCommand(git, issues, board),
          "commit" to CommitCommand(git, directory),
          "groomed" to GroomedCommand(issues, board),
          "plan" to PlanCommand(git = git, issues = issues, board = board, directory = directory),
      )
  }

  private fun makePublisher(
      shell: Shell,
      git: Git,
      issues: Issues,
      pullRequests: PullRequests,
  ): Publisher {
      return Publisher(
          git = git,
          issues = issues,
          pullRequests = pullRequests,
          checks = CheckRunner(shell),
          archive = PlanArchive(git),
      )
  }
  ```
  Позиционные аргументы — в порядке объявлений (сверено при плане: `Board.kt:10-13`, `GitHub.kt:11-14`, `DoneCommand.kt:18-22`, `NewCommand.kt:17-21`, `GroomedCommand.kt:13-16`, `StageCommand.kt:14-17`, `CommitCommand.kt:14-17`, `CheckRunner.kt:9-11`, `PlanArchive.kt:11-13`, `WorktreeFiles.kt:13-15`).
- [x] 4. Запустить `./gradlew :scripts:installDist` — `BUILD SUCCESSFUL`; `~/.local/share/engineering-standards/task/bin/task --help` — `task — механика процесса: ветки, PR, доска. Команды:`; `scripts/task --help` — та же первая строка.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `Main.kt`, `scripts/detekt-baseline-main.xml`.

### Задача 5: `setup` берёт шаблоны от корня
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — `findPluginRoot`; корень `PluginSettings` — `findStandardRepository` или корень шаблонов; `main` → `main` + `makeSteps`; бейзлайн (`MaxLineLength` KDoc, `NamedLiteralArgument` ×7)
- Изменить: `scripts/detekt-baseline-main.xml` — удалить 8 строк `SetupMain.kt`

- [x] 1. Тест: не применим — точка входа исключена из Kover; логика — в `findPluginRoot` и `findStandardRepository` (задачи 2, 3). Проверка — `setup --check` (шаг 4).
- [x] 2. Удалить из `scripts/detekt-baseline-main.xml` строки `<ID>MaxLineLength:SetupMain.kt:*</ID>` и `<ID>NamedLiteralArgument:SetupMain.kt:…</ID>` для `"PATH"`, `"TASK_DEBUG"`, `"TASK_PLUGIN_ROOT"`, `"engineering-standards"`, `"java.io.tmpdir"`, `"user.dir"`, `"user.home"`; запустить `./gradlew :scripts:detektMain` — падает: `MaxLineLength` и `NamedLiteralArgument` в `SetupMain.kt`.
- [x] 3. Код — `SetupMain.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.task.cli.SystemConsole
  import io.github.nakulov.standards.task.cli.findPluginRoot
  import io.github.nakulov.standards.task.git.Git
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.shell.ProcessShell
  import java.io.File
  import kotlin.system.exitProcess

  private const val LABELS = "templates/github/labels.yml"
  private const val BOARD = "templates/github/board.yml"
  private const val GITIGNORE = "templates/project/gitignore"

  /**
   * Точка входа `setup`. Шаблоны — от корня из `TASK_PLUGIN_ROOT`, если он задан, иначе от папки установки task
   * ([findPluginRoot]). Репозиторий — текущая папка. Порядок шагов: сначала файлы (в том числе `.claude/settings.json` —
   * подключение плагина, #43) — первый коммит пустого репозитория берёт их, затем ветка — защита и доска ставятся на
   * существующую `dev`; последним — `~/.local/bin/task`: шаг машины, не репозитория (#43).
   */
  fun main(args: Array<String>) {
      val directory = File(System.getProperty(/* key = */ "user.dir"))
      val shell = ProcessShell(directory)
      val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
      val location = Setup::class.java
          .protectionDomain
          .codeSource
          .location
      val jar = File(location.toURI()).path
      val pluginRoot = File(findPluginRoot(System.getenv(/* name = */ "TASK_PLUGIN_ROOT"), jar))
      val setup = Setup(
          environment = Environment(gitHub),
          steps = makeSteps(
              gitHub = gitHub,
              git = Git(shell),
              pluginRoot = pluginRoot,
              directory = directory,
          ),
          console = SystemConsole,
          debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
      )
      exitProcess(setup.run(args.toList()))
  }

  private fun makeSteps(
      gitHub: GitHub,
      git: Git,
      pluginRoot: File,
      directory: File,
  ): List<Setup.Step> {
      val scratch = File(System.getProperty(/* key = */ "java.io.tmpdir"), /* child = */ "engineering-standards")
      val labels = Labels.parse(text = File(pluginRoot, LABELS).readText(), file = LABELS)
      val board = BoardSetup.parse(text = File(pluginRoot, BOARD).readText(), file = BOARD)
      // В репозитории стандарта плагин сессии — сам репозиторий (claude --plugin-dir .): PluginSettings узнаёт его по
      // совпадению корня плагина с корнем репозитория, а шаблоны установленного task лежат в папке установки.
      val sessionPlugin = findStandardRepository(directory.toPath())?.toFile() ?: pluginRoot
      return listOf(
          StandardFiles(git = git, pluginRoot = pluginRoot),
          PythonConfig(git = git, pluginRoot = pluginRoot),
          GitignoreBlock(git = git, block = File(pluginRoot, GITIGNORE).readText()),
          PluginSettings(git = git, pluginRoot = sessionPlugin),
          InitialBranch(
              gitHub = gitHub,
              git = git,
              files = listOf(".github", ".gitignore", ".editorconfig", ".claude/settings.json"),
          ),
          RepositorySettings(gitHub),
          Rulesets(gitHub = gitHub, scratch = scratch),
          Labels(gitHub = gitHub, standard = labels),
          BoardSetup(gitHub = gitHub, template = board, scratch = scratch),
          TaskWrapper(
              home = File(System.getProperty(/* key = */ "user.home")),
              pluginRoot = pluginRoot,
              path = System.getenv(/* name = */ "PATH").orEmpty(),
          ),
      )
  }
  ```
  `Environment(gitHub)`, `RepositorySettings(gitHub)` — один параметр, имя не объясняет (KT-FUN-9); `GitHub(shell, pause = …)` — лямбда с именем: по ней не видно, что это пауза.
- [x] 4. Запустить `scripts/setup --check` в корне этого репозитория — строка `.claude/settings.json: репозиторий стандарта — маркетплейс и enabledPlugins не пишутся: подключение через claude --plugin-dir .` (старый запускатель, `TASK_PLUGIN_ROOT` задан).
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `SetupMain.kt`, `scripts/detekt-baseline-main.xml`.

### Приёмка
- [x] `./gradlew :scripts:installDist` ставит `task` в `~/.local/share/engineering-standards/task` с `templates/` и `VERSION`; установленный `task --help` работает
- [x] Старый `scripts/task --help` и `scripts/setup --check` работают
- [x] Крайние случаи: `TASK_PLUGIN_ROOT` задан — шаблоны от него; подпапка репозитория стандарта — стандарт узнан
- [x] В `scripts/detekt-baseline-main.xml` нет строк `Main.kt` и `SetupMain.kt`
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 2: CI публикует архив task
**Объём:** `scripts/build.gradle.kts`, `.github/workflows/publish-task.yml`; ≈ 2 файла

### Задача 6: Публикация архива в Gradle
- Изменить: `scripts/build.gradle.kts` — `maven-publish`, публикация `distZip`

- [x] 1. Тест: не применим — конфигурация сборки; проверка — публикация в локальный Maven-репозиторий (шаг 4).
- [x] 2. Запустить `./gradlew :scripts:publishTaskPublicationToMavenLocal` — падает: `Task 'publishTaskPublicationToMavenLocal' not found in project ':scripts'`.
- [x] 3. Код — `scripts/build.gradle.kts`, в `plugins` после `id("standards.kotlin")`:
  ```kotlin
      `maven-publish`
  ```
  после `tasks.installDist { … }`:
  ```kotlin
  // Архив установки — в GitHub Packages: task update скачивает его по номеру версии. Публикует CI
  // (.github/workflows/publish-task.yml).
  publishing {
      publications {
          create<MavenPublication>(/* name = */ "task") {
              groupId = "io.github.nakulov.standards"
              artifactId = "task"
              artifact(tasks.distZip)
          }
      }
      repositories {
          maven {
              name = "gitHubPackages"
              url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
              credentials {
                  username = providers.gradleProperty(/* propertyName = */ "gpr.user").get()
                  password = providers.gradleProperty(/* propertyName = */ "gpr.key").get()
              }
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:publishTaskPublicationToMavenLocal -Ptask.version=1.0.7 -Dmaven.repo.local=<временная папка сессии>/m2` — `BUILD SUCCESSFUL`; `ls <временная папка сессии>/m2/io/github/nakulov/standards/task/1.0.7` — есть `task-1.0.7.zip` и `task-1.0.7.pom`; `unzip -l <…>/task-1.0.7.zip` — есть `task-1.0.7/bin/task`, `task-1.0.7/VERSION`, `task-1.0.7/templates/github/stage.md`.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `scripts/build.gradle.kts`.

### Задача 7: Workflow публикации
- Создать: `.github/workflows/publish-task.yml`

- [x] 1. Тест: не применим — workflow проверяется первым запуском после слияния; синтаксис — разбором YAML (шаг 4).
- [x] 2. Запустить `ruby -ryaml -e 'YAML.load_file(".github/workflows/publish-task.yml")'` — падает: `No such file or directory`.
- [x] 3. Код — `.github/workflows/publish-task.yml`:
  ```yaml
  # Публикация архива task в GitHub Packages при слиянии в dev. Версия — 1.0.<номер запуска>: растёт с каждым
  # выпуском, task update сравнивает её с установленной. Тесты здесь не запускаются: проверки идут до PR.
  name: Публикация task

  on:
    push:
      branches: [dev]
      paths:
        - scripts/**
        - templates/**
        - gradle/**
        - settings.gradle.kts
    workflow_dispatch:

  permissions:
    contents: read
    packages: write

  jobs:
    publish:
      runs-on: ubuntu-latest
      steps:
        - uses: actions/checkout@v4
        - uses: actions/setup-java@v4
          with:
            distribution: corretto
            java-version: "21"
        - uses: gradle/actions/setup-gradle@v4
        - name: Публикация
          env:
            GPR_USER: ${{ github.actor }}
            GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
            VERSION: 1.0.${{ github.run_number }}
          run: >-
            ./gradlew :scripts:publishTaskPublicationToGitHubPackagesRepository
            -Ptask.version="$VERSION" -Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"
  ```
- [x] 4. Запустить `ruby -ryaml -e 'YAML.load_file(".github/workflows/publish-task.yml")'` — без вывода, код 0; `./gradlew :scripts:test` — `BUILD SUCCESSFUL` (`.github` — вход спек репозитория).
- [x] 5. Проверки языка: не применимы — YAML без своего стандарта в банке.
- [x] 6. Коммит — `.github/workflows/publish-task.yml`.

### Приёмка
- [x] Публикация в локальный Maven даёт `task-<версия>.zip` с `bin/task`, `VERSION`, `templates/`
- [x] Workflow разбирается как YAML; пути запуска — `scripts/`, `templates/`, `gradle/`, `settings.gradle.kts`
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 3: архив task распаковывается в папку установки
**Объём:** `TaskInstallation.kt`, `TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt`, `scripts/src/test/resources/install/task-1.0.2.zip`, `task-broken.zip`; ≈ 5 файлов

### Задача 8: Установка из архива
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/TaskInstallation.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt`
- Создать: `scripts/src/test/resources/install/task-1.0.2.zip`

- [x] 1. Падающий тест. Образец архива: во временной папке сессии файлы `archive/task-1.0.2/VERSION` (`1.0.2` и перевод строки), `archive/task-1.0.2/bin/task` (`#!/bin/sh`, `echo 1.0.2`), `archive/task-1.0.2/lib/task.txt` (`lib` и перевод строки) — Write; затем `jar --create --no-manifest --file scripts/src/test/resources/install/task-1.0.2.zip -C <временная папка сессии>/archive task-1.0.2`; `unzip -l scripts/src/test/resources/install/task-1.0.2.zip` — `task-1.0.2/`, `task-1.0.2/VERSION`, `task-1.0.2/bin/task`, `task-1.0.2/lib/task.txt`. Оборванный образец — `dd if=scripts/src/test/resources/install/task-1.0.2.zip of=scripts/src/test/resources/install/task-broken.zip bs=1 count=150`; `unzip -t scripts/src/test/resources/install/task-broken.zip` — ошибка (`End-of-central-directory signature not found`).
  `TaskInstallationSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import java.nio.file.attribute.PosixFilePermission
  import java.nio.file.attribute.PosixFilePermissions
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val HOME = "/home/u"
  const val INSTALL_DIRECTORY = "$HOME/.local/share/engineering-standards/task"
  const val ARCHIVE_VERSION = "1.0.2"
  const val OLD_VERSION = "1.0.1"
  const val PROGRAM = "bin/task"
  const val OLD_FILE = "lib/old.txt"
  const val LIBRARY_FILE = "lib/task.txt"
  const val BROKEN_ARCHIVE_MESSAGE = "архив task повреждён — повторите task update"

  // Права на запуск bin/task — атрибут posix: в Configuration.unix() Jimfs его нет, вид добавлен явно.
  fun makeInstallFileSystem(): FileSystem {
      val configuration = Configuration.unix()
          .toBuilder()
          .setAttributeViews(/* first = */ "basic", "posix")
          .build()
      return Jimfs.newFileSystem(configuration)
  }

  // Установка прошлой версии с файлом, которого нет в новом архиве.
  fun makeOldInstallation(fileSystem: FileSystem): Path {
      val directory = fileSystem.getPath(INSTALL_DIRECTORY)
      directory.resolve(OLD_FILE)
          .parent
          .createDirectories()
      directory.resolve(OLD_FILE)
          .writeText(text = "old\n")
      directory.resolve(/* other = */ "VERSION")
          .writeText(text = "$OLD_VERSION\n")
      return directory
  }

  // Установка той же версии, что в архиве.
  fun makeCurrentInstallation(fileSystem: FileSystem): Path {
      val directory = fileSystem.getPath(INSTALL_DIRECTORY)
      directory.createDirectories()
      directory.resolve(/* other = */ "VERSION")
          .writeText(text = "$ARCHIVE_VERSION\n")
      return directory
  }

  // Образец — ресурс тестов, собранный jar из папки task-1.0.2/: так раскладывает архив distZip.
  fun makeArchive(): ByteArray {
      return TaskInstallation::class.java
          .getResource(/* name = */ "/install/task-1.0.2.zip")
          .readBytes()
  }

  // Ответ без архива: ни одной записи.
  fun makeEmptyArchive(): ByteArray {
      return byteArrayOf()
  }

  // Первые 150 байт образца: архив оборван посреди записей — распаковка падает IOException.
  fun makeBrokenArchive(): ByteArray {
      return TaskInstallation::class.java
          .getResource(/* name = */ "/install/task-broken.zip")
          .readBytes()
  }

  fun makeProgramPermissions(): Set<PosixFilePermission> {
      return PosixFilePermissions.fromString(/* perms = */ "rwxr-xr-x")
  }
  ```
  `TaskInstallationSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import kotlin.io.path.exists
  import kotlin.io.path.getPosixFilePermissions
  import kotlin.io.path.readText

  class TaskInstallationSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeInstallFileSystem()
      val directory = fileSystem.getPath(INSTALL_DIRECTORY)
      val installation = TaskInstallation(directory)

      shouldReturnTest(expected = null, options = TestOptions(name = "версия: task не установлен")) {
          installation.readVersion()
      }

      shouldReturnTest(OLD_VERSION, options = TestOptions(name = "версия: установлена прошлая")) {
          makeOldInstallation(fileSystem)
          installation.readVersion()
      }

      shouldReturnTest(ARCHIVE_VERSION, options = TestOptions(name = "установка: версия из архива")) {
          installation.install(makeArchive())
          installation.readVersion()
      }

      shouldReturnTest(expected = "lib\n", options = TestOptions(name = "установка: файлы без папки task-1.0.2/")) {
          installation.install(makeArchive())
          directory.resolve(LIBRARY_FILE)
              .readText()
      }

      shouldReturnTest(makeProgramPermissions(), options = TestOptions(name = "установка: bin/task запускается")) {
          installation.install(makeArchive())
          directory.resolve(PROGRAM)
              .getPosixFilePermissions()
      }

      shouldReturnTest(expected = false, options = TestOptions(name = "установка поверх прошлой: её файлов нет")) {
          makeOldInstallation(fileSystem)
          installation.install(makeArchive())
          directory.resolve(OLD_FILE)
              .exists()
      }

      withGivens(
          nameFn = { case -> "архив: ${case.arg1} — сбой" },
          case(arg1 = "пустой", arg2 = makeEmptyArchive()),
          case(arg1 = "оборван", arg2 = makeBrokenArchive()),
      ) { name, archive ->
          shouldThrowWithMessageTest<TaskError.Failure>(BROKEN_ARCHIVE_MESSAGE, options = TestOptions(name)) {
              installation.install(archive)
          }
      }

      withGivens(
          nameFn = { case -> "архив: ${case.arg1} — прежняя установка на месте" },
          case(arg1 = "пустой", arg2 = makeEmptyArchive()),
          case(arg1 = "оборван", arg2 = makeBrokenArchive()),
      ) { name, archive ->
          shouldReturnTest(OLD_VERSION, options = TestOptions(name)) {
              makeOldInstallation(fileSystem)
              runCatching { installation.install(archive) }
              installation.readVersion()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*TaskInstallationSpec*'` — падает: `Unresolved reference 'TaskInstallation'`.
- [x] 3. Код — `TaskInstallation.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.standards.task.cli.TaskError
  import java.io.ByteArrayInputStream
  import java.io.IOException
  import java.nio.file.Path
  import java.nio.file.attribute.PosixFilePermissions
  import java.util.UUID
  import java.util.zip.ZipEntry
  import java.util.zip.ZipInputStream
  import kotlin.io.path.ExperimentalPathApi
  import kotlin.io.path.createDirectories
  import kotlin.io.path.deleteRecursively
  import kotlin.io.path.exists
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.moveTo
  import kotlin.io.path.outputStream
  import kotlin.io.path.readText
  import kotlin.io.path.setPosixFilePermissions

  private const val VERSION_FILE = "VERSION"
  private const val PROGRAMS = "bin/"
  private const val PROGRAM_PERMISSIONS = "rwxr-xr-x"
  private const val BROKEN_ARCHIVE = "архив task повреждён — повторите task update"
  private const val NOT_REPLACED = "task не заменён — повторите task update"

  /**
   * Установленный task — папка из архива `distZip`: номер версии в файле `VERSION`, замена на новую версию целиком.
   * Новая версия распаковывается рядом и проверяется; прежняя уходит в сторону и удаляется, только когда новая встала
   * на место. Пустой или битый архив — [TaskError.Failure], прежняя установка не тронута.
   */
  class TaskInstallation(
      private val directory: Path,
  ) {

      companion object {

          // Папка установки от домашней папки; ссылка ~/.local/bin/task ведёт в её bin/task.
          const val DIRECTORY = ".local/share/engineering-standards/task"
      }

      fun readVersion(): String? {
          val file = directory.resolve(VERSION_FILE)
          if (!file.isRegularFile()) {
              return null
          }
          return file.readText()
              .trim()
      }

      @OptIn(ExperimentalPathApi::class)
      fun install(archive: ByteArray) {
          val name = directory.fileName
              .toString()
          // Свой суффикс на запуск: две сессии, стартовавшие разом, не распаковывают в одну папку.
          val run = UUID.randomUUID()
          val unpacked = directory.resolveSibling(/* other = */ "$name.new-$run")
          try {
              unpack(archive, unpacked)
          } catch (error: IOException) {
              unpacked.deleteRecursively()
              throw TaskError.Failure(message = BROKEN_ARCHIVE, cause = error)
          }
          // Не zip или пустой — ZipInputStream не падает, а не отдаёт записей: признак целого архива — VERSION.
          if (!unpacked.resolve(VERSION_FILE).isRegularFile()) {
              unpacked.deleteRecursively()
              throw TaskError.Failure(message = BROKEN_ARCHIVE)
          }
          replace(unpacked, previous = directory.resolveSibling(/* other = */ "$name.old-$run"))
      }

      @OptIn(ExperimentalPathApi::class)
      private fun replace(unpacked: Path, previous: Path) {
          if (directory.exists()) {
              directory.moveTo(previous)
          }
          try {
              unpacked.moveTo(directory)
          } catch (error: IOException) {
              // Ветка только кодом, без теста: перенос внутри одной папки падает, лишь если место заняли между двумя
              // переносами (вторая сессия) — в тесте это не воспроизвести. Прежняя установка возвращается на место.
              if (previous.exists() && !directory.exists()) {
                  previous.moveTo(directory)
              }
              throw TaskError.Failure(message = NOT_REPLACED, cause = error)
          }
          previous.deleteRecursively()
      }

      private fun unpack(archive: ByteArray, target: Path) {
          ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
              generateSequence { zip.nextEntry }
                  .forEach { entry -> unpackEntry(zip, entry, target) }
          }
      }

      // Записи архива лежат в папке task-<версия>/: первая часть пути отбрасывается, сама папка не создаётся.
      private fun unpackEntry(
          zip: ZipInputStream,
          entry: ZipEntry,
          target: Path,
      ) {
          val name = entry.name
              .substringAfter(delimiter = '/')
          if (name.isEmpty()) return
          val file = target.resolve(name)
          if (entry.isDirectory) {
              file.createDirectories()
              return
          }
          file.parent
              .createDirectories()
          file.outputStream()
              .use { output -> zip.copyTo(output) }
          if (name.startsWith(PROGRAMS)) {
              file.setPosixFilePermissions(PosixFilePermissions.fromString(PROGRAM_PERMISSIONS))
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*TaskInstallationSpec*'` — `BUILD SUCCESSFUL`, 10 тестов. «оборван» не упал (обрез пришёлся на границу записей) — другой `count` у `dd` (120, 200), пока `unzip -t` и тест не дают ошибку.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL` (порог покрытия 97; непокрыт только возврат прежней установки — комментарий-причина в коде).
- [x] 6. Коммит — `TaskInstallation.kt`, `TaskInstallationSpec.kt`, `TaskInstallationSpecData.kt`, `install/task-1.0.2.zip`, `install/task-broken.zip`.

### Приёмка
- [x] Установка из архива: файлы без папки версии, `bin/*` с правами на запуск, старая установка заменена целиком
- [x] Крайние случаи: нет установки — версии нет; распаковка поверх прошлой — её файлов нет; пустой и оборванный архив — сбой, прежняя установка на месте
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 4: task получает доступ к GitHub Packages
**Объём:** `Download.kt`, `UrlDownload.kt`, `UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt`, `scripts/src/test/resources/download/sample.txt`, `GitHubToken.kt`, `GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt`; ≈ 8 файлов

### Задача 9: Скачивание по адресу с токеном
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/Download.kt`, `UrlDownload.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt`
- Создать: `scripts/src/test/resources/download/sample.txt` — `sample` и перевод строки

- [x] 1. Падающий тест — реальная реализация на реальной системе один раз (#162 решение 4): ресурс тестов по адресу `file:`, без создания файлов. Таймаут отдельным случаем не проверяется: это `SocketTimeoutException` — та же ветка `IOException`, что и `ZipException` третьего случая, а зависший сервер в тесте без сети и процессов не поднять. `UrlDownloadSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  const val DOWNLOAD_TOKEN = "ghp_test"
  const val MISSING_URL = "file:/nonexistent/engineering-standards/missing.zip"
  const val NO_ACCESS_MESSAGE =
      "нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages"

  // Образец — ресурс тестов: файл есть на диске до запуска, тест его не создаёт.
  fun makeSampleUrl(): String {
      return UrlDownload::class.java
          .getResource(/* name = */ "/download/sample.txt")
          .toString()
  }

  // Содержимое download/sample.txt — «sample» и перевод строки.
  fun makeSampleBytes(): ByteArray {
      return "sample\n".toByteArray()
  }

  // Текст по адресу jar: — не архив: чтение падает ZipException — сбой, а не «нет файла».
  fun makeBrokenArchiveUrl(): String {
      return "jar:${makeSampleUrl()}!/entry"
  }
  ```
  `UrlDownloadSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.style.BehaviorSpec

  class UrlDownloadSpec : BehaviorSpec({
      val download = UrlDownload()

      shouldReturnTest(makeSampleBytes(), options = TestOptions(name = "файл есть — содержимое")) {
          download.read(makeSampleUrl(), DOWNLOAD_TOKEN)
      }

      shouldReturnTest(expected = null, options = TestOptions(name = "файла нет — null")) {
          download.read(MISSING_URL, DOWNLOAD_TOKEN)
      }

      shouldThrowWithMessageTest<TaskError.Failure>(NO_ACCESS_MESSAGE) {
          download.read(makeBrokenArchiveUrl(), DOWNLOAD_TOKEN)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*UrlDownloadSpec*'` — падает: `Unresolved reference 'UrlDownload'`.
- [x] 3. Код — `Download.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  /**
   * Скачивание из GitHub Packages: в спеках подменяется, логика обновления тестируется без сети.
   */
  interface Download {

      /** Содержимое по [url] с токеном [token]; такого файла нет — `null`. */
      fun read(url: String, token: String): ByteArray?
  }
  ```
  `UrlDownload.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.standards.task.cli.TaskError
  import java.io.FileNotFoundException
  import java.io.IOException
  import java.net.URI
  import java.util.Base64

  private const val NO_ACCESS =
      "нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages"
  private const val CONNECT_TIMEOUT_MILLIS = 5_000
  private const val READ_TIMEOUT_MILLIS = 30_000

  /**
   * Скачивание по адресу с токеном: Basic, пользователь `token`, пароль — токен (так GitHub Packages принимает токен
   * вне Gradle). Нет файла (404) — `null`; другой сбой сети или доступа, в том числе таймаут, — [TaskError.Failure] с
   * подсказкой. Таймауты — потому что `task update` зовёт хук при старте каждой сессии: зависшая сеть не вешает сессию.
   */
  class UrlDownload : Download {

      override fun read(url: String, token: String): ByteArray? {
          val credentials = Base64.getEncoder()
              .encodeToString("token:$token".toByteArray())
          val connection = URI(url).toURL()
              .openConnection()
          connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
          connection.readTimeout = READ_TIMEOUT_MILLIS
          connection.setRequestProperty(/* key = */ "Authorization", /* value = */ "Basic $credentials")
          return try {
              connection.inputStream
                  .use { stream -> stream.readBytes() }
          } catch (expected: FileNotFoundException) {
              // 404 у HTTP и отсутствующий файл у file: — такой версии нет, это не сбой.
              null
          } catch (error: IOException) {
              throw TaskError.Failure(message = NO_ACCESS, cause = error)
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*UrlDownloadSpec*'` — `BUILD SUCCESSFUL`, 3 теста.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `Download.kt`, `UrlDownload.kt`, `UrlDownloadSpec.kt`, `UrlDownloadSpecData.kt`, `download/sample.txt`.

### Задача 10: Токен GitHub
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/GitHubToken.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt`

- [x] 1. Падающий тест — `GitHubTokenSpecData.kt` (`HOME` — из `TaskInstallationSpecData.kt`, тот же пакет):
  ```kotlin
  package io.github.nakulov.standards.task.install

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import io.github.nakulov.standards.task.shell.ShellResult
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val GRADLE_TOKEN = "ghp_gradle"
  const val GH_TOKEN = "gho_cli"
  const val NO_TOKEN_MESSAGE = "нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties"
  const val GRADLE_PROPERTIES = "$HOME/.gradle/gradle.properties"

  fun makeTokenFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  fun makeHome(fileSystem: FileSystem): Path {
      return fileSystem.getPath(HOME)
  }

  // gradle.properties с ключом Gradle среди других свойств.
  fun makeHomeWithGradleKey(fileSystem: FileSystem): Path {
      return makeHomeWithProperties(fileSystem, text = "org.gradle.jvmargs=-Xmx1g\ngpr.user=u\ngpr.key=$GRADLE_TOKEN\n")
  }

  fun makeHomeWithoutGradleKey(fileSystem: FileSystem): Path {
      return makeHomeWithProperties(fileSystem, text = "gpr.user=u\n")
  }

  // Пробелы вокруг «=» — допустимый формат .properties.
  fun makeHomeWithSpacedGradleKey(fileSystem: FileSystem): Path {
      return makeHomeWithProperties(fileSystem, text = "gpr.key = $GRADLE_TOKEN\n")
  }

  fun makeHomeWithEmptyGradleKey(fileSystem: FileSystem): Path {
      return makeHomeWithProperties(fileSystem, text = "gpr.key=\n")
  }

  fun makeGhTokenCommand(): List<String> {
      return listOf("gh", "auth", "token")
  }

  fun makeGhTokenResult(): ShellResult {
      return ShellResult(code = 0, out = "$GH_TOKEN\n", err = "")
  }

  fun makeGhFailedResult(): ShellResult {
      return ShellResult(code = 1, out = "", err = "You are not logged into any GitHub hosts.\n")
  }

  private fun makeHomeWithProperties(fileSystem: FileSystem, text: String): Path {
      val properties = fileSystem.getPath(GRADLE_PROPERTIES)
      properties.parent
          .createDirectories()
      properties.writeText(text)
      return fileSystem.getPath(HOME)
  }
  ```
  `GitHubTokenSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class GitHubTokenSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeTokenFileSystem()
      val shell = mockk<Shell> {
          every { run(makeGhTokenCommand()) } returns makeGhTokenResult()
      }

      withGivens(
          nameFn = { case -> "токен: ${case.arg1}" },
          case(
              arg1 = "gpr.key в gradle.properties",
              arg2 = GRADLE_TOKEN,
              arg3 = { makeHomeWithGradleKey(fileSystem) },
          ),
          case(
              arg1 = "нет gradle.properties — gh",
              arg2 = GH_TOKEN,
              arg3 = { makeHome(fileSystem) },
          ),
          case(
              arg1 = "нет gpr.key — gh",
              arg2 = GH_TOKEN,
              arg3 = { makeHomeWithoutGradleKey(fileSystem) },
          ),
          case(
              arg1 = "gpr.key с пробелами вокруг =",
              arg2 = GRADLE_TOKEN,
              arg3 = { makeHomeWithSpacedGradleKey(fileSystem) },
          ),
          case(
              arg1 = "пустой gpr.key — gh",
              arg2 = GH_TOKEN,
              arg3 = { makeHomeWithEmptyGradleKey(fileSystem) },
          ),
      ) { name, expected, homeSupplier ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              GitHubToken(homeSupplier(), shell).find()
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(NO_TOKEN_MESSAGE) {
          every { shell.run(makeGhTokenCommand()) } returns makeGhFailedResult()
          GitHubToken(makeHome(fileSystem), shell).find()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*GitHubTokenSpec*'` — падает: `Unresolved reference 'GitHubToken'`.
- [x] 3. Код — `GitHubToken.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import java.nio.file.Path
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.readLines

  private const val GRADLE_PROPERTIES = ".gradle/gradle.properties"
  private const val GPR_KEY = "gpr.key"
  private const val NO_TOKEN = "нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties"

  /**
   * Токен GitHub для GitHub Packages: `gpr.key` из `~/.gradle/gradle.properties` — тот же, что берёт сборка Gradle,
   * иначе токен `gh auth token`. Нет ни того, ни другого — [TaskError.Failure] с подсказкой.
   */
  class GitHubToken(
      private val home: Path,
      private val shell: Shell,
  ) {

      fun find(): String {
          val gradleKey = findGradleKey()
          if (gradleKey != null) return gradleKey
          val result = shell.run(command = listOf("gh", "auth", "token"))
          val token = result.out
              .trim()
          if (result.code != 0 || token.isEmpty()) {
              throw TaskError.Failure(message = NO_TOKEN)
          }
          return token
      }

      // Формат .properties допускает пробелы вокруг «=»; пустой gpr.key — как нет ключа: дальше токен gh.
      private fun findGradleKey(): String? {
          val properties = home.resolve(GRADLE_PROPERTIES)
          if (!properties.isRegularFile()) {
              return null
          }
          return properties.readLines()
              .map { line -> line.split('=', limit = 2) }
              .firstOrNull { parts -> parts.size == 2 && parts[0].trim() == GPR_KEY }
              ?.get(index = 1)
              ?.trim()
              ?.takeIf { value -> value.isNotEmpty() }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*GitHubTokenSpec*'` — `BUILD SUCCESSFUL`, 6 тестов.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `GitHubToken.kt`, `GitHubTokenSpec.kt`, `GitHubTokenSpecData.kt`.

### Приёмка
- [x] Скачивание: есть файл — байты, нет — `null`, сбой — сообщение с подсказкой
- [x] Токен: `gpr.key`, иначе `gh`, иначе сбой с подсказкой
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 5: task update ставит последнюю версию
**Объём:** `UpdateCommand.kt`, `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`, `scripts/src/test/resources/update/maven-metadata.xml`, `maven-metadata-later.xml`, `Main.kt`, `docs/commands/update.md`, `docs/commands/README.md`; ≈ 8 файлов

### Задача 11: Команда `task update`
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/task/install/UpdateCommand.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/task/install/UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`
- Создать: `scripts/src/test/resources/update/maven-metadata.xml`, `maven-metadata-later.xml`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — `update` в таблице команд

- [x] 1. Падающий тест. `update/maven-metadata.xml`:
  ```xml
  <?xml version="1.0" encoding="UTF-8"?>
  <metadata>
    <groupId>io.github.nakulov.standards</groupId>
    <artifactId>task</artifactId>
    <versioning>
      <latest>1.0.2</latest>
      <release>1.0.2</release>
      <versions>
        <version>1.0.1</version>
        <version>1.0.2</version>
      </versions>
    </versioning>
  </metadata>
  ```
  `update/maven-metadata-later.xml` — то же, `<latest>` и `<release>` — `1.0.10`, `<versions>` — `1.0.9`, `1.0.10`.
  `UpdateCommandSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val PACKAGES_URL = "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task"
  const val METADATA_URL = "$PACKAGES_URL/maven-metadata.xml"
  const val ARCHIVE_URL = "$PACKAGES_URL/1.0.2/task-1.0.2.zip"
  const val LATER_VERSION = "1.0.10"
  const val NO_RELEASES_MESSAGE = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
  const val UNKNOWN_ARGUMENT = "--force"

  fun makeMetadata(): ByteArray {
      return UpdateCommand::class.java
          .getResource(/* name = */ "/update/maven-metadata.xml")
          .readBytes()
  }

  // Номера 1.0.9 и 1.0.10: строкой «1.0.9» больше, номером — меньше.
  fun makeLaterMetadata(): ByteArray {
      return UpdateCommand::class.java
          .getResource(/* name = */ "/update/maven-metadata-later.xml")
          .readBytes()
  }

  fun makeLaterInstallation(fileSystem: FileSystem): Path {
      val directory = fileSystem.getPath(INSTALL_DIRECTORY)
      directory.createDirectories()
      directory.resolve(/* other = */ "VERSION")
          .writeText(text = "$LATER_VERSION\n")
      return directory
  }
  ```
  `UpdateCommandSpec.kt` (`makeInstallFileSystem`, `makeOldInstallation`, `makeCurrentInstallation`, `makeArchive`, `ARCHIVE_VERSION` — `TaskInstallationSpecData.kt`; `makeHomeWithGradleKey`, `GRADLE_TOKEN` — `GitHubTokenSpecData.kt`; `makeSampleBytes` — `UrlDownloadSpecData.kt`: текст без `<version>`):
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.shell.Shell
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk
  import io.mockk.verifySequence

  class UpdateCommandSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeInstallFileSystem()
      val home = makeHomeWithGradleKey(fileSystem)
      val installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY))
      val download = mockk<Download> {
          every { read(METADATA_URL, GRADLE_TOKEN) } returns makeMetadata()
          every { read(ARCHIVE_URL, GRADLE_TOKEN) } returns makeArchive()
      }
      // Токен — из gradle.properties домашней папки: gh не вызывается, у мока нет заглушек.
      val command = UpdateCommand(installation, token = GitHubToken(home, mockk<Shell>()), download = download)
      val console = mockk<Console>(relaxUnitFun = true)

      given(name = "task не установлен") {
          `when` {
              command.run(emptyList(), console)
              then {
                  verifySequence { console.line(text = "task обновлён: не установлен → 1.0.2") }
              }
          }
      }

      given(name = "установлена прошлая версия") {
          makeOldInstallation(fileSystem)
          `when` {
              command.run(emptyList(), console)
              then {
                  verifySequence { console.line(text = "task обновлён: 1.0.1 → 1.0.2") }
              }
          }
      }

      given(name = "установлена последняя версия") {
          makeCurrentInstallation(fileSystem)
          `when` {
              command.run(emptyList(), console)
              then {
                  verifySequence {
                      download.read(METADATA_URL, GRADLE_TOKEN)
                      console.line(text = "task 1.0.2 — последняя версия")
                  }
              }
          }
      }

      given(name = "номера 1.0.9 и 1.0.10, установлена 1.0.10") {
          every { download.read(METADATA_URL, GRADLE_TOKEN) } returns makeLaterMetadata()
          makeLaterInstallation(fileSystem)
          `when` {
              command.run(emptyList(), console)
              then {
                  verifySequence {
                      download.read(METADATA_URL, GRADLE_TOKEN)
                      console.line(text = "task 1.0.10 — последняя версия")
                  }
              }
          }
      }

      shouldReturnTest(ARCHIVE_VERSION, options = TestOptions(name = "после обновления установлена 1.0.2")) {
          command.run(emptyList(), console)
          installation.readVersion()
      }

      withGivens(
          nameFn = { case -> "нет версий: ${case.arg1}" },
          case(arg1 = "метаданных нет", arg2 = null),
          case(arg1 = "в метаданных нет <version>", arg2 = makeSampleBytes()),
      ) { name, metadata ->
          shouldThrowWithMessageTest<TaskError.Failure>(NO_RELEASES_MESSAGE, options = TestOptions(name)) {
              every { download.read(METADATA_URL, GRADLE_TOKEN) } returns metadata
              command.run(emptyList(), console)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = "нет архива task 1.0.2 в GitHub Packages") {
          every { download.read(ARCHIVE_URL, GRADLE_TOKEN) } returns null
          command.run(emptyList(), console)
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = "task update — без аргументов") {
          command.run(args = listOf(UNKNOWN_ARGUMENT), console = console)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*UpdateCommandSpec*'` — падает: `Unresolved reference 'UpdateCommand'`.
- [x] 3. Код — `UpdateCommand.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.install

  import io.github.nakulov.standards.task.cli.Command
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.TaskError

  private const val REPOSITORY = "https://maven.pkg.github.com/Nakulov/engineering-standards"
  private const val PACKAGES = "$REPOSITORY/io/github/nakulov/standards/task"
  private const val NO_RELEASES = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
  private val VERSION_TAG = Regex(pattern = "<version>([^<]+)</version>")

  /**
   * `task update`: ставит последнюю опубликованную версию task, если она новее установленной или task не установлен.
   * Версии — `1.0.<номер>`, сравниваются по номеру: `1.0.10` новее `1.0.9`.
   */
  class UpdateCommand(
      private val installation: TaskInstallation,
      private val token: GitHubToken,
      private val download: Download,
  ) : Command {

      override val usage: String = "— поставить последнюю версию task из GitHub Packages"

      override fun run(args: List<String>, console: Console) {
          if (args.isNotEmpty()) {
              throw TaskError.Failure(message = "task update — без аргументов")
          }
          val key = token.find()
          val latest = findLatest(key)
          val installed = installation.readVersion()
          if (installed != null && toNumber(installed) >= toNumber(latest)) {
              console.line(text = "task $installed — последняя версия")
              return
          }
          val archive = download.read(url = "$PACKAGES/$latest/task-$latest.zip", token = key)
              ?: throw TaskError.Failure(message = "нет архива task $latest в GitHub Packages")
          installation.install(archive)
          console.line(text = "task обновлён: ${installed ?: "не установлен"} → $latest")
      }

      private fun findLatest(key: String): String {
          val metadata = download.read(url = "$PACKAGES/maven-metadata.xml", token = key)
              ?: throw TaskError.Failure(message = NO_RELEASES)
          return VERSION_TAG.findAll(metadata.decodeToString())
              .map { match -> match.groupValues[1] }
              .maxByOrNull { version -> toNumber(version) }
              ?: throw TaskError.Failure(message = NO_RELEASES)
      }

      // Номер выпуска — последняя часть версии; локальная сборка 1.0.0 — младше любого выпуска.
      private fun toNumber(version: String): Int {
          return version.substringAfterLast(delimiter = '.')
              .toIntOrNull() ?: 0
      }
  }
  ```
  `Main.kt` — импорты:
  ```kotlin
  import io.github.nakulov.standards.task.install.GitHubToken
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.github.nakulov.standards.task.install.UpdateCommand
  import io.github.nakulov.standards.task.install.UrlDownload
  import java.nio.file.FileSystems
  ```
  в `makeCommands` после строки `"plan" to …`:
  ```kotlin
          "update" to makeUpdateCommand(shell),
  ```
  после `makePublisher`:
  ```kotlin
  private fun makeUpdateCommand(shell: Shell): UpdateCommand {
      val home = FileSystems.getDefault()
          .getPath(System.getProperty(/* key = */ "user.home"))
      return UpdateCommand(
          installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY)),
          token = GitHubToken(home, shell),
          download = UrlDownload(),
      )
  }
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*UpdateCommandSpec*'` — `BUILD SUCCESSFUL`, 9 тестов.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `UpdateCommand.kt`, `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`, `update/maven-metadata.xml`, `update/maven-metadata-later.xml`, `Main.kt`.

### Задача 12: Документация `task update`
- Создать: `docs/commands/update.md`
- Изменить: `docs/commands/README.md` — строка в таблице «Файлы»

- [x] 1. Тест: не применим — текст документации; проверка — спеки содержимого репозитория (`./gradlew :scripts:test`: `docs` — их вход).
- [x] 2. Запустить `ls docs/commands/update.md` — падает: `No such file or directory`.
- [x] 3. Текст — `docs/commands/update.md`:
  ````markdown
  # task update

  ```
  task update
  ```

  ## Когда звать
  Поставить последнюю версию `task` из GitHub Packages. Хук сессии Claude зовёт её сам при старте; вручную — после слияния в `dev`, если новая команда нужна уже в этой сессии.

  Что делает:
  - последняя версия — наибольший номер среди опубликованных (`1.0.10` новее `1.0.9`);
  - она новее установленной или `task` не установлен — скачивает архив и ставит его в `~/.local/share/engineering-standards/task` целиком, вместо прежней установки;
  - установлена последняя — печатает «task <версия> — последняя версия», ничего не меняет.

  Токен — `gpr.key` из `~/.gradle/gradle.properties`, иначе `gh auth token`; нужно право `read:packages`.

  ## Что проверяет
  1. Аргументов нет. Иначе сбой (код 2).
  2. Есть токен GitHub. Иначе сбой (код 2).
  3. В GitHub Packages есть версии `task` и архив последней. Иначе сбой (код 2).

  ## Сбои
  Код выхода 2. Текст — как печатает `task`, с подстановкой `<версия>`.

  | Текст | Причина | Что делать |
  |-------|---------|------------|
  | `нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties` | ни `gpr.key`, ни токена `gh` | — |
  | `нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages` | нет сети, GitHub не ответил за 5 с (соединение) или 30 с (чтение), у токена нет права `read:packages` | — |
  | `архив task повреждён — повторите task update` | архив пустой или оборван; прежняя установка не тронута | повторить `task update` |
  | `task не заменён — повторите task update` | вторая сессия заняла папку установки между переносами; прежняя установка возвращена | повторить `task update` |
  | `в GitHub Packages нет версий task — опубликуйте: слияние в dev` | CI ещё не публиковал `task` | слить изменения `scripts/` в `dev` |
  | `нет архива task <версия> в GitHub Packages` | версия в списке есть, архива нет | повторить позже |
  ````
  `docs/commands/README.md` — в таблицу «Файлы» после строки `task stage`:
  ```markdown
  | `task update` | [update.md](update.md) | поставить последнюю версию `task` из GitHub Packages |
  ```
- [x] 4. Запустить `./gradlew :scripts:test` — `BUILD SUCCESSFUL`.
- [x] 5. Проверки языка: не применимы — Markdown без своего стандарта в банке.
- [x] 6. Коммит — `docs/commands/update.md`, `docs/commands/README.md`.

### Приёмка
- [x] `task update`: не установлен — ставит; старше — ставит; последняя — ничего не меняет; порядок по номеру
- [x] Крайние случаи: нет версий, нет архива, аргументы — сбой с текстом из `update.md`
- [x] Установленный `task --help` (после `./gradlew :scripts:installDist`) показывает `task update`
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 6: task setup ставит ссылку ~/.local/bin/task
**Объём:** `TaskLink.kt`, `TaskLinkSpec.kt`, `TaskLinkSpecData.kt`, удаление `TaskWrapper.kt`, `TaskWrapperSpec.kt`, `TaskWrapperSpecData.kt`, `SetupMain.kt`, `Main.kt`, `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml`; ≈ 10 файлов

### Задача 13: Шаг ссылки `TaskLink`
- Создать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskLink.kt`
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkSpec.kt`, `TaskLinkSpecData.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskWrapper.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskWrapperSpec.kt`, `TaskWrapperSpecData.kt`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — `TaskLink` вместо `TaskWrapper`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — удалить все строки `:TaskWrapper.kt:`, `:TaskWrapperSpec.kt:`, `:TaskWrapperSpecData.kt:`

- [x] 1. Падающий тест — `TaskLinkSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.createSymbolicLinkPointingTo
  import kotlin.io.path.writeText

  const val LINK_HOME = "/home/u"
  const val PROGRAM_PATH = "$LINK_HOME/.local/share/engineering-standards/task/bin/task"
  const val LINK_PATH = "$LINK_HOME/.local/bin/task"
  const val PATH_WITH_BIN = "$LINK_HOME/.local/bin:/usr/bin"
  const val PATH_WITHOUT_BIN = "/usr/bin"
  const val OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
  const val FOREIGN_TASK = "#!/bin/sh\necho go-task\n"
  const val NOT_INSTALLED_TEXT = "task не установлен — в клоне стандарта: ./gradlew :scripts:installDist"
  const val LINK_ADDED_TEXT = "ссылка поставлена — запись вне репозитория, одна на машину"
  const val WRAPPER_REPLACED_TEXT = "обёртка заменена ссылкой — запись вне репозитория, одна на машину"
  const val NO_LINK_TEXT = "ссылки нет — task из терминала не найдётся, поставит setup"
  const val OLD_WRAPPER_TEXT = "обёртка прошлой версии — setup заменит её ссылкой"
  const val LINKED_TEXT = "ссылка на установленный task"
  const val FOREIGN_TEXT = "чужая программа, не трогаю — task из терминала: $PROGRAM_PATH"
  const val NOT_WRITTEN_MESSAGE = "~/.local/bin/task: не записана — проверьте права на ~/.local/bin"

  fun makeLinkFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  fun makeNotInstalledHome(fileSystem: FileSystem): Path {
      return fileSystem.getPath(LINK_HOME)
  }

  // Установленный task без ссылки.
  fun makeInstalledHome(fileSystem: FileSystem): Path {
      val program = fileSystem.getPath(PROGRAM_PATH)
      program.parent
          .createDirectories()
      program.writeText(text = "#!/bin/sh\n")
      return fileSystem.getPath(LINK_HOME)
  }

  fun makeLinkedHome(fileSystem: FileSystem): Path {
      val home = makeInstalledHome(fileSystem)
      makeLinkFolder(fileSystem)
          .createSymbolicLinkPointingTo(fileSystem.getPath(PROGRAM_PATH))
      return home
  }

  // Обёртка bash прошлых версий setup — с меткой.
  fun makeOldWrapperHome(fileSystem: FileSystem): Path {
      val home = makeInstalledHome(fileSystem)
      makeLinkFolder(fileSystem)
          .writeText(OLD_WRAPPER)
      return home
  }

  // Чужой task (например go-task) — файл без метки.
  fun makeForeignTaskHome(fileSystem: FileSystem): Path {
      val home = makeInstalledHome(fileSystem)
      makeLinkFolder(fileSystem)
          .writeText(FOREIGN_TASK)
      return home
  }

  // Чужая ссылка — на программу вне установки.
  fun makeForeignLinkHome(fileSystem: FileSystem): Path {
      val home = makeInstalledHome(fileSystem)
      makeLinkFolder(fileSystem)
          .createSymbolicLinkPointingTo(fileSystem.getPath(/* first = */ "/opt/homebrew/bin/task"))
      return home
  }

  // ~/.local/bin — файл: папку ссылки не создать.
  fun makeFileBinHome(fileSystem: FileSystem): Path {
      val home = makeInstalledHome(fileSystem)
      val bin = fileSystem.getPath(LINK_PATH)
          .parent
      bin.parent
          .createDirectories()
      bin.writeText(text = "")
      return home
  }

  fun makeProgramPath(fileSystem: FileSystem): Path {
      return fileSystem.getPath(PROGRAM_PATH)
  }

  fun makeLinkFinding(status: Finding.Status, text: String): Finding {
      return Finding(status = status, area = "машина", text = "~/.local/bin/task: $text")
  }

  fun makePathNote(): Finding {
      val text = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/.local/bin:\$PATH\""
      return Finding(status = Finding.Status.NOTE, area = "машина", text = text)
  }

  // Путь ссылки с созданной папкой ~/.local/bin.
  private fun makeLinkFolder(fileSystem: FileSystem): Path {
      val link = fileSystem.getPath(LINK_PATH)
      link.parent
          .createDirectories()
      return link
  }
  ```
  `TaskLinkSpec.kt` (`makeApplyMode`, `makeCheckMode` — `SetupSpecData.kt`):
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import kotlin.io.path.readSymbolicLink
  import kotlin.io.path.readText

  class TaskLinkSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeLinkFileSystem()

      withGivens(
          nameFn = { case -> "ссылка task: ${case.arg1}" },
          case(
              arg1 = "task не установлен",
              arg2 = { makeNotInstalledHome(fileSystem) },
              arg3 = makeApplyMode(),
              arg4 = makeLinkFinding(Finding.Status.NOTE, NOT_INSTALLED_TEXT),
          ),
          case(
              arg1 = "ссылки нет, setup",
              arg2 = { makeInstalledHome(fileSystem) },
              arg3 = makeApplyMode(),
              arg4 = makeLinkFinding(Finding.Status.FIXED, LINK_ADDED_TEXT),
          ),
          case(
              arg1 = "ссылки нет, --check",
              arg2 = { makeInstalledHome(fileSystem) },
              arg3 = makeCheckMode(),
              arg4 = makeLinkFinding(Finding.Status.NOTE, NO_LINK_TEXT),
          ),
          case(
              arg1 = "ссылка на установку",
              arg2 = { makeLinkedHome(fileSystem) },
              arg3 = makeCheckMode(),
              arg4 = makeLinkFinding(Finding.Status.OK, LINKED_TEXT),
          ),
          case(
              arg1 = "обёртка прошлой версии, --check",
              arg2 = { makeOldWrapperHome(fileSystem) },
              arg3 = makeCheckMode(),
              arg4 = makeLinkFinding(Finding.Status.DEVIATION, OLD_WRAPPER_TEXT),
          ),
          case(
              arg1 = "обёртка прошлой версии, setup",
              arg2 = { makeOldWrapperHome(fileSystem) },
              arg3 = makeApplyMode(),
              arg4 = makeLinkFinding(Finding.Status.FIXED, WRAPPER_REPLACED_TEXT),
          ),
          case(
              arg1 = "чужой task",
              arg2 = { makeForeignTaskHome(fileSystem) },
              arg3 = makeApplyMode(),
              arg4 = makeLinkFinding(Finding.Status.NOTE, FOREIGN_TEXT),
          ),
          case(
              arg1 = "чужая ссылка",
              arg2 = { makeForeignLinkHome(fileSystem) },
              arg3 = makeApplyMode(),
              arg4 = makeLinkFinding(Finding.Status.NOTE, FOREIGN_TEXT),
          ),
      ) { name, homeSupplier, mode, expected ->
          shouldReturnTest(listOf(expected), options = TestOptions(name)) {
              TaskLink(homeSupplier(), PATH_WITH_BIN).run(mode)
          }
      }

      withGivens(
          nameFn = { case -> "ссылка ведёт в установку: ${case.arg1}" },
          case(arg1 = "ссылки не было", arg2 = { makeInstalledHome(fileSystem) }),
          case(arg1 = "была обёртка", arg2 = { makeOldWrapperHome(fileSystem) }),
      ) { name, homeSupplier ->
          shouldReturnTest(makeProgramPath(fileSystem), options = TestOptions(name)) {
              TaskLink(homeSupplier(), PATH_WITH_BIN).run(makeApplyMode())
              fileSystem.getPath(LINK_PATH)
                  .readSymbolicLink()
          }
      }

      shouldReturnTest(FOREIGN_TASK, options = TestOptions(name = "чужой task не тронут")) {
          TaskLink(makeForeignTaskHome(fileSystem), PATH_WITH_BIN).run(makeApplyMode())
          fileSystem.getPath(LINK_PATH)
              .readText()
      }

      shouldReturnTest(
          listOf(makeLinkFinding(Finding.Status.OK, LINKED_TEXT), makePathNote()),
          options = TestOptions(name = "~/.local/bin нет в PATH — заметка"),
      ) {
          TaskLink(makeLinkedHome(fileSystem), PATH_WITHOUT_BIN).run(makeCheckMode())
      }

      shouldThrowWithMessageTest<TaskError.Failure>(NOT_WRITTEN_MESSAGE) {
          TaskLink(makeFileBinHome(fileSystem), PATH_WITH_BIN).run(makeApplyMode())
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*TaskLinkSpec*'` — падает: `Unresolved reference 'TaskLink'`.
- [x] 3. Код — `TaskLink.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.install.TaskInstallation
  import java.io.IOException
  import java.nio.file.LinkOption
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.createSymbolicLinkPointingTo
  import kotlin.io.path.deleteIfExists
  import kotlin.io.path.exists
  import kotlin.io.path.isRegularFile
  import kotlin.io.path.isSymbolicLink
  import kotlin.io.path.readSymbolicLink
  import kotlin.io.path.readText

  private const val AREA = "машина"
  private const val BIN = ".local/bin"
  private const val LINK = ".local/bin/task"
  private const val PROGRAM = "bin/task"
  private const val OLD_WRAPPER_MARKER = "# engineering-standards task-wrapper"
  private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"
  private const val NOT_INSTALLED = "task не установлен — в клоне стандарта: ./gradlew :scripts:installDist"

  /**
   * Ссылка `~/.local/bin/task` на установленный task (папка [TaskInstallation.DIRECTORY]): одна на машину, единственная
   * запись `setup` вне репозитория. Обёртку bash прошлых версий (метка [OLD_WRAPPER_MARKER]) заменяет ссылкой; чужой
   * `task` (например go-task) не трогает. `--check` без ссылки — заметка: на CI и чужих машинах её нет.
   */
  class TaskLink(
      private val home: Path,
      private val path: String,
  ) : Setup.Step {

      override fun run(mode: Setup.Mode): List<Finding> {
          val link = home.resolve(LINK)
          val program = home.resolve(TaskInstallation.DIRECTORY)
              .resolve(PROGRAM)
          val hasLink = link.exists(LinkOption.NOFOLLOW_LINKS)
          val finding = when {
              !program.isRegularFile() -> finding(Finding.Status.NOTE, NOT_INSTALLED)

              link.isSymbolicLink() && link.readSymbolicLink() == program ->
                  finding(Finding.Status.OK, text = "ссылка на установленный task")

              hasLink && !isOldWrapper(link) ->
                  finding(Finding.Status.NOTE, text = "чужая программа, не трогаю — task из терминала: $program")

              !mode.apply && !hasLink ->
                  finding(Finding.Status.NOTE, text = "ссылки нет — task из терминала не найдётся, поставит setup")

              !mode.apply ->
                  finding(Finding.Status.DEVIATION, text = "обёртка прошлой версии — setup заменит её ссылкой")

              else -> install(link, program, wasWrapper = hasLink)
          }
          val bin = home.resolve(BIN)
              .toString()
          if (path.split(':').any { entry -> entry.trimEnd('/') == bin }) {
              return listOf(finding)
          }
          val note = "~/$BIN нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/$BIN:\$PATH\""
          return listOf(finding, Finding(status = Finding.Status.NOTE, area = AREA, text = note))
      }

      private fun isOldWrapper(link: Path): Boolean {
          return !link.isSymbolicLink() && link.isRegularFile() && OLD_WRAPPER_MARKER in link.readText()
      }

      private fun install(
          link: Path,
          program: Path,
          wasWrapper: Boolean,
      ): Finding {
          try {
              link.parent
                  .createDirectories()
              link.deleteIfExists()
              link.createSymbolicLinkPointingTo(program)
          } catch (error: IOException) {
              throw TaskError.Failure(message = "~/$LINK: не записана — проверьте права на ~/$BIN", cause = error)
          }
          val action = if (wasWrapper) "обёртка заменена ссылкой" else "ссылка поставлена"
          return finding(Finding.Status.FIXED, text = "$action — $MACHINE_RECORD")
      }

      private fun finding(status: Finding.Status, text: String): Finding {
          return Finding(status = status, area = AREA, text = "~/$LINK: $text")
      }
  }
  ```
  `path.split(':')`, `trimEnd('/')` — литералы в `vararg`: `NamedLiteralArgument` их не затрагивает (KT-FUN-4); строка — как в `TaskWrapper.kt:37`.
  `SetupMain.kt` — в `makeSteps` вместо `TaskWrapper(…)`:
  ```kotlin
          TaskLink(
              home = FileSystems.getDefault()
                  .getPath(System.getProperty(/* key = */ "user.home")),
              path = System.getenv(/* name = */ "PATH")
                  .orEmpty(),
          ),
  ```
  импорт `java.nio.file.FileSystems`. Удалить `TaskWrapper.kt`, `TaskWrapperSpec.kt`, `TaskWrapperSpecData.kt` (`git rm`) и строки их файлов из обоих бейзлайнов.
- [x] 4. Запустить `./gradlew :scripts:test --tests '*TaskLinkSpec*'` — `BUILD SUCCESSFUL`, 13 тестов.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`; `grep -c 'TaskWrapper' scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `0` и `0`.
- [x] 6. Коммит — `TaskLink.kt`, `TaskLinkSpec.kt`, `TaskLinkSpecData.kt`, `SetupMain.kt`, удаление `TaskWrapper*`, оба бейзлайна.

### Задача 14: `task setup`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt` — `runSetup(directory, args)` для `task setup`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — подкоманда `setup` до таблицы команд

- [x] 1. Тест: не применим — точки входа исключены из Kover; поведение шагов — их спеки. Проверка — установленный `task setup --check` (шаг 4).
- [x] 2. Запустить `./gradlew :scripts:installDist` и `~/.local/share/engineering-standards/task/bin/task setup --check` — падает: `неизвестная команда setup — см. task --help`.
- [x] 3. Код. `SetupMain.kt` — `main` и новая функция:
  ```kotlin
  fun main(args: Array<String>) {
      exitProcess(runSetup(File(System.getProperty(/* key = */ "user.dir")), args.toList()))
  }

  /**
   * `setup` в папке [directory]: отдельной точкой входа (`scripts/setup`) или подкомандой `task setup` — тогда папка
   * из `-C`. Результат — код выхода.
   */
  fun runSetup(directory: File, args: List<String>): Int {
      val shell = ProcessShell(directory)
      val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
      val location = Setup::class.java
          .protectionDomain
          .codeSource
          .location
      val jar = File(location.toURI()).path
      val pluginRoot = File(findPluginRoot(System.getenv(/* name = */ "TASK_PLUGIN_ROOT"), jar))
      val setup = Setup(
          environment = Environment(gitHub),
          steps = makeSteps(
              gitHub = gitHub,
              git = Git(shell),
              pluginRoot = pluginRoot,
              directory = directory,
          ),
          console = SystemConsole,
          debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
      )
      return setup.run(args)
  }
  ```
  `Main.kt` — импорт `io.github.nakulov.standards.setup.runSetup`; в `main` после `val invocation = …`:
  ```kotlin
      // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
      val command = invocation.args
          .firstOrNull()
      if (command == SETUP) {
          exitProcess(runSetup(invocation.directory, invocation.args.drop(n = 1)))
      }
  ```
  константа над `main`: `private const val SETUP = "setup"`.
- [x] 4. Запустить `./gradlew :scripts:installDist` — `BUILD SUCCESSFUL`; `~/.local/share/engineering-standards/task/bin/task setup --check` в корне этого репозитория — строки шагов, среди них `.claude/settings.json: репозиторий стандарта — …` и `~/.local/bin/task: …`; `~/.local/share/engineering-standards/task/bin/task -C <другой проект> setup --check` — строки для другого проекта.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `SetupMain.kt`, `Main.kt`.

### Приёмка
- [x] `task setup` ставит ссылку `~/.local/bin/task` на установку; обёртку прошлых версий заменяет; чужой `task` не трогает
- [x] `scripts/setup` (старый) и `task setup` дают одинаковые строки шагов
- [x] В бейзлайнах нет строк `TaskWrapper*`
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 7: сессия Claude работает с установленным task, bash-запускатели уходят
**Объём:** `hooks/session-start`, `SessionStartHookSpec.kt`, `SessionStartHookSpecData.kt`, удаление `scripts/task`, `scripts/setup`, `scripts/task-wrapper`, `TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt`, `TaskWrapperScriptSpec.kt`, `TaskWrapperScriptSpecData.kt`; ≈ 10 файлов

### Задача 15: Хук ставит свежий `task`, bash-запускатели уходят
Одна задача: спеки bash-запускателей берут `LauncherRun`, `makeGitProject`, `runGit`, `makeRootKey` из данных спеки хука — без них тесты не компилируются, а новая спека хука их не держит.
- Изменить: `hooks/session-start` — `task update` установленной программы; без PATH к `scripts/` и записи корня
- Создать: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/HookRun.kt` — результат запуска хука; отдельный файл: detekt `MatchingDeclarationName` требует, чтобы имя файла с одним классом совпадало с классом
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/SessionStartHookSpec.kt`, `SessionStartHookSpecData.kt` — запуск и случаи установки; без `LauncherRun`, `runGit`, `makeGitProject`, `makeRootKey`, `readRootRecord`
- Удалить: `scripts/task`, `scripts/setup`, `scripts/task-wrapper`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskLauncherSpec.kt`, `TaskLauncherSpecData.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/TaskWrapperScriptSpec.kt`, `TaskWrapperScriptSpecData.kt`

- [x] 1. Падающий тест. Удалить спеки bash-запускателей — `git rm scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskLauncherSpec.kt scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/TaskLauncherSpecData.kt scripts/src/test/kotlin/io/github/nakulov/standards/plugin/TaskWrapperScriptSpec.kt scripts/src/test/kotlin/io/github/nakulov/standards/plugin/TaskWrapperScriptSpecData.kt`. `HookRun.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.plugin

  data class HookRun(
      val code: Int,
      val out: String,
      val err: String,
  )
  ```
  `SessionStartHookSpecData.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.plugin

  import java.io.File
  import java.nio.file.Files

  // Пустая папка в кеше тестов модуля.
  fun makeTempDir(prefix: String): File {
      val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "plugin")
      base.mkdirs()
      return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ prefix)
          .toFile()
  }

  // Копия hooks/session-start в новой папке плагина и правила — имя файла → текст; пусто — без папки rules/.
  fun makeHookPlugin(rules: Map<String, String>): File {
      val plugin = makeTempDir(prefix = "plugin")
      val hook = File(plugin, /* child = */ "hooks/session-start")
      File(System.getProperty(/* key = */ "task.repoRoot"), /* child = */ "hooks/session-start").copyTo(target = hook)
      hook.setExecutable(/* executable = */ true)
      rules.forEach { (name, text) ->
          val rule = File(plugin, /* child = */ "rules/$name")
          rule.parentFile
              .mkdirs()
          rule.writeText(text)
      }
      return plugin
  }

  // Домашняя папка с заглушкой установленного task: печатает аргументы и выходит с кодом [code].
  fun makeInstalledHome(code: Int): File {
      val home = makeTempDir(prefix = "home")
      val task = File(home, /* child = */ ".local/share/engineering-standards/task/bin/task")
      task.parentFile
          .mkdirs()
      task.writeText(text = "#!/bin/sh\necho \"task \$*\"\nexit $code\n")
      task.setExecutable(/* executable = */ true)
      return home
  }

  fun makeRootLine(plugin: File): String {
      return "Корень плагина: `${plugin.path}`\n"
  }

  fun makeUpdatedRun(plugin: File): HookRun {
      return HookRun(code = 0, out = makeRootLine(plugin) + "Правило А\n\nПравило Б\n\n", err = "task update\n")
  }

  fun makeUpdateFailedRun(plugin: File): HookRun {
      val err = "task update\nengineering-standards: task не обновлён — подробности выше\n"
      return HookRun(code = 0, out = makeRootLine(plugin) + "Правило А\n\nПравило Б\n\n", err = err)
  }

  fun makeNotInstalledRun(plugin: File): HookRun {
      val hint = "`task` не установлен — ./gradlew -p ${plugin.path} :scripts:installDist, затем " +
          "~/.local/share/engineering-standards/task/bin/task setup\n"
      return HookRun(code = 0, out = hint + makeRootLine(plugin), err = "")
  }

  // Запуск хука с домашней папкой [home]: установленный task хук ищет в ней.
  fun makeHookRun(plugin: File, home: File): HookRun {
      val builder = ProcessBuilder(File(plugin, /* child = */ "hooks/session-start").path)
          .directory(home)
      builder.environment()["HOME"] = home.path
      val process = builder.start()
      process.outputStream
          .close()
      val out = process.inputStream
          .bufferedReader()
          .readText()
      val err = process.errorStream
          .bufferedReader()
          .readText()
      return HookRun(code = process.waitFor(), out = out, err = err)
  }
  ```
  `SessionStartHookSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.plugin

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec

  // Вне стандарта: спека проверяет не класс, а bash-хук `hooks/session-start` — запускает его копию процессом во
  // временной папке плагина с заглушкой установленного task в домашней папке. Подготовка и запуск — в
  // SessionStartHookSpecData.
  class SessionStartHookSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val plugin = makeHookPlugin(rules = mapOf("b.md" to "Правило Б\n", "a.md" to "Правило А\n"))
      val bare = makeHookPlugin(rules = emptyMap())

      shouldReturnTest(makeUpdatedRun(plugin), options = TestOptions(name = "task установлен — обновлён")) {
          makeHookRun(plugin, makeInstalledHome(code = 0))
      }

      shouldReturnTest(makeUpdateFailedRun(plugin), options = TestOptions(name = "обновление упало — сессия идёт")) {
          makeHookRun(plugin, makeInstalledHome(code = 1))
      }

      shouldReturnTest(makeNotInstalledRun(bare), options = TestOptions(name = "task не установлен — подсказка")) {
          makeHookRun(bare, makeTempDir(prefix = "home"))
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*SessionStartHookSpec*'` — падает: «task установлен — обновлён» и «обновление упало — сессия идёт» — `err` пустой вместо `task update` (старый хук не зовёт установленный task); «task не установлен — подсказка» — в `out` нет строки подсказки.
- [x] 3. Код. Удалить bash-запускатели — `git rm scripts/task scripts/setup scripts/task-wrapper`. `hooks/session-start` целиком:
  ```bash
  #!/bin/bash
  # Хук SessionStart плагина engineering-standards (#43, решение 9): свежий установленный task (task update), корень
  # плагина и rules/ в контекст сессии (вход в банк знаний — rules/bank.md).
  # Любая ошибка — код 0 и stderr: хук не блокирует сессию.
  # Совместим с bash 3.2 (macOS).
  set -u

  root=$(cd "$(dirname "$0")/.." && pwd)

  # task — установленная программа (ссылка ~/.local/bin/task ставит task setup): до первой команды сессии ставится
  # последняя версия из GitHub Packages. Путь — к установке, а не task из PATH: чужой task (go-task) не получит update.
  # Вывод update — в stderr: stdout хука — контекст сессии.
  installed="$HOME/.local/share/engineering-standards/task/bin/task"
  if [ -x "$installed" ]; then
    "$installed" update >&2 || echo "engineering-standards: task не обновлён — подробности выше" >&2
  else
    echo "\`task\` не установлен — ./gradlew -p $root :scripts:installDist, затем ~/.local/share/engineering-standards/task/bin/task setup"
  fi

  # Корень плагина — всегда: по нему правило rules/bank.md находит оглавление банка docs/README.md.
  echo "Корень плагина: \`$root\`"

  for rule in "$root"/rules/*.md; do
    if [ -f "$rule" ]; then
      cat "$rule"
      echo
    fi
  done
  exit 0
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*SessionStartHookSpec*'` — `BUILD SUCCESSFUL`, 3 теста; `grep -rn 'scripts/task\b\|scripts/setup\|task-wrapper' scripts/src/test hooks skills agents rules` — только строки, которые не запускают удалённые скрипты: `scripts/task --help` — строка проверки в данных спек `task/command/*` (`PublisherSpec`, `PublisherSpecData`, `PrCommandSpecData`, `PullRequestDraftSpecData`, `FinalCommandSpecData`) и `task-wrapper` — метка старой обёртки `OLD_WRAPPER` в `setup/TaskLinkSpecData.kt`; других строк нет (KDoc в `scripts/src/main`, `README.md` и `docs/` — PR 8).
- [x] 5. Перенести `HookRun` из `SessionStartHookSpecData.kt` в новый `HookRun.kt`, как в коде шага 1. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — хук, его спека, данные и `HookRun.kt`, удалённые запускатели и их спеки.

### Приёмка
- [x] Новая сессия Claude в этом репозитории: `task` — установленный, в stderr хука строка `task update`; `printenv PATH` в сессии без `…/engineering-standards/scripts` — ✋ вручную: не автоматизируется, проверяет человек
- [x] Нет `scripts/task`, `scripts/setup`, `scripts/task-wrapper`
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`

## PR 8: сборка и документация без bash-запускателей
**Объём:** `scripts/build.gradle.kts`, `scripts/detekt-baseline-test.xml`, `README.md`, `docs/commands/README.md`, `docs/commands/setup.md`, `docs/README.md`, `PluginRoot.kt`, `PluginRootSpec.kt`, `Main.kt`, удаление `SetupMain.kt`; ≈ 10 файлов

### Задача 16: Сборка и бейзлайн без запускателей
- Изменить: `scripts/build.gradle.kts` — без ограничения языка 2.2 (9-16) и его импортов; без свойств `task.launcher`, `task.setupLauncher`; без входа `scripts/task-wrapper`; комментарий исключения Kover
- Изменить: `scripts/detekt-baseline-test.xml` — удалить строки `:TaskLauncherSpec.kt:`, `:TaskLauncherSpecData.kt:`, `:TaskWrapperScriptSpec.kt:`, `:TaskWrapperScriptSpecData.kt:`, `:SessionStartHookSpecData.kt:`

- [x] 1. Тест: не применим — конфигурация сборки и бейзлайн; проверка — `check` и отсутствие строк (шаг 4).
- [x] 2. Запустить `grep -c 'KOTLIN_2_2\|task.launcher\|task-wrapper' scripts/build.gradle.kts` — `4` (было).
- [x] 3. Код — `scripts/build.gradle.kts`: удалить импорты `KotlinVersion`, `KotlinCompile`, комментарий и блок `tasks.named<KotlinCompile>("compileKotlin") { … }`; в `tasks.test` удалить `systemProperty("task.launcher", …)`, `systemProperty("task.setupLauncher", …)`; в `inputs.files` — `"hooks/session-start",` без `"scripts/task-wrapper"`; комментарий над `kover`:
  ```kotlin
  // Точки входа: exitProcess завершает JVM, в тестах их не вызвать (KT-TEST-7); проверяются запуском установленного task.
  ```
  удалить строки бейзлайна по списку выше.
- [x] 4. Запустить `grep -c 'KOTLIN_2_2\|task.launcher\|task-wrapper' scripts/build.gradle.kts` — `0`; `grep -cE ':(TaskLauncherSpec|TaskLauncherSpecData|TaskWrapperScriptSpec|TaskWrapperScriptSpecData|SessionStartHookSpecData)\.kt:' scripts/detekt-baseline-test.xml` — `0`.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `scripts/build.gradle.kts`, `scripts/detekt-baseline-test.xml`.

### Задача 17: Документация установки и `task setup`
- Изменить: `README.md:39-57`, `docs/commands/README.md`, `docs/commands/setup.md`, `docs/README.md:13`

- [x] 1. Тест: не применим — текст документации; проверка — спеки содержимого репозитория и `grep` (шаг 4).
- [x] 2. Запустить `grep -rn 'scripts/setup\|обёртка для терминала' README.md docs` — строки есть (`README.md:44`, `README.md:49`).
- [x] 3. Текст. `README.md` — абзацы со строки «Подключает шаг `setup` …» до строки «Обновление плагина …» включительно:
  ```markdown
  Подключает шаг `task setup` (запуск в папке проекта):

  - `.claude/settings.json` — маркетплейс `engineering-standards`, включённый плагин и разрешения `Bash(task:*)` и `Edit(/plans/journal/**)` (журналы и сообщение коммита — без запроса доступа).
    Остальные ключи проекта не меняются. После слияния PR с этим файлом `claude` в папке проекта предложит установить
    плагин.
  - `~/.local/bin/task` — ссылка на установленный `task`, одна на машину. Если `~/.local/bin` нет в PATH, `task setup`
    подскажет строку для `~/.zshrc`.

  `task` — программа на машине, одна на пользователя: `~/.local/share/engineering-standards/task`. Нужны JDK 21
  (`brew install openjdk@21`) и токен GitHub с правом `read:packages`: `gpr.key` в `~/.gradle/gradle.properties` (его же
  берёт сборка Gradle), иначе `gh` (`gh auth refresh -s read:packages`).

  Первая установка — один раз на машине, в клоне этого репозитория:

      ./gradlew :scripts:installDist
      ~/.local/share/engineering-standards/task/bin/task setup

  Дальше `task` обновляется сам: хук сессии Claude вызывает `task update`, и тот ставит последнюю версию из GitHub
  Packages. CI публикует её при слиянии в `dev`, если изменились `scripts/`, `templates/` или сборка.

  Обновление плагина — `/plugin update` в Claude Code; новая версия действует со следующей сессии.
  ```
  `docs/commands/README.md`: первая строка описания — «Команды `task` — механика процесса: ветки, PR, доска, настройка репозитория.»; строка таблицы `setup` → `` | `task setup` | [setup.md](setup.md) | настроить репозиторий по стандарту или сверить настройки | ``; «У `setup --check` свои коды» → «У `task setup --check` свои коды».
  `docs/commands/setup.md`: заголовок `# task setup`; блок использования:
  ```
  task setup
  task setup --confirm
  task setup --check
  ```
  «Текст — как печатает `setup`» → «Текст — как печатает `task setup`»; «попросить владельца запустить `setup`» → «попросить владельца запустить `task setup`».
  `docs/README.md:13` — «запускаешь `task <команда>` или `setup`» → «запускаешь `task <команда>`».
- [x] 4. Запустить `grep -rn 'scripts/setup\|обёртка для терминала' README.md docs` — без строк; `./gradlew :scripts:test` — `BUILD SUCCESSFUL`.
- [x] 5. Проверки языка: не применимы — Markdown без своего стандарта в банке.
- [x] 6. Коммит — `README.md`, `docs/commands/README.md`, `docs/commands/setup.md`, `docs/README.md`.

### Задача 18: Без запасного пути `TASK_PLUGIN_ROOT` и `SetupMain.kt`
После PR 7 `TASK_PLUGIN_ROOT` никто не задаёт, `SetupMain.main` никто не вызывает: шаблоны — только из папки установки, сборка `setup` — в `Main.kt` (исключён из Kover как точка входа).
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/PluginRoot.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/task/cli/PluginRootSpec.kt`
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/SetupMain.kt`
- Изменить: `scripts/build.gradle.kts` — исключение Kover только `MainKt`

- [x] 1. Падающий тест — `PluginRootSpec.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.kotest.core.spec.style.BehaviorSpec

  class PluginRootSpec : BehaviorSpec({
      shouldReturnTest(expected = "/Users/u/.local/share/engineering-standards/task") {
          findPluginRoot(jar = "/Users/u/.local/share/engineering-standards/task/lib/scripts-1.0.3.jar")
      }
  })
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*PluginRootSpec*'` — падает: `No value passed for parameter 'environment'`.
- [x] 3. Код — `PluginRoot.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.cli

  import java.io.File

  /**
   * Корень шаблонов плагина — папка установки task: [jar] программы лежит в её `lib/`, шаблоны — в её `templates/`.
   */
  fun findPluginRoot(jar: String): String {
      return File(jar).parentFile
          .parent
  }
  ```
  `Main.kt`: KDoc над `main` —
  ```kotlin
  /**
   * Точка входа `task`. Шаблоны плагина — от папки установки ([findPluginRoot]); `setup` — подкоманда со своими кодами
   * выхода. Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]).
   */
  ```
  в `main` — корень до подкоманды `setup`:
  ```kotlin
      val location = Task::class.java
          .protectionDomain
          .codeSource
          .location
      val pluginRoot = File(findPluginRoot(File(location.toURI()).path))
      // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
      val command = invocation.args
          .firstOrNull()
      if (command == SETUP) {
          exitProcess(runSetup(invocation.directory, pluginRoot, invocation.args.drop(n = 1)))
      }
  ```
  перенести из `SetupMain.kt` константы `LABELS`, `BOARD`, `GITIGNORE` (верх файла), функцию `makeSteps` без изменений и `runSetup` закрытой, с корнем параметром:
  ```kotlin
  private fun runSetup(
      directory: File,
      pluginRoot: File,
      args: List<String>,
  ): Int {
      val shell = ProcessShell(directory)
      val gitHub = GitHub(shell, pause = { millis: Long -> Thread.sleep(millis) })
      val setup = Setup(
          environment = Environment(gitHub),
          steps = makeSteps(
              gitHub = gitHub,
              git = Git(shell),
              pluginRoot = pluginRoot,
              directory = directory,
          ),
          console = SystemConsole,
          debug = System.getenv(/* name = */ "TASK_DEBUG") == "1",
      )
      return setup.run(args)
  }
  ```
  импорты `Main.kt`: `io.github.nakulov.standards.setup.BoardSetup`, `Environment`, `GitignoreBlock`, `InitialBranch`, `Labels`, `PluginSettings`, `PythonConfig`, `RepositorySettings`, `Rulesets`, `Setup`, `StandardFiles`, `TaskLink`, `findStandardRepository`; убрать `io.github.nakulov.standards.setup.runSetup`. Удалить `SetupMain.kt` (`git rm`). `scripts/build.gradle.kts` — в `kover … excludes` только `classes("io.github.nakulov.standards.task.cli.MainKt")`.
- [x] 4. Запустить `./gradlew :scripts:test --tests '*PluginRootSpec*'` — `BUILD SUCCESSFUL`; `./gradlew :scripts:installDist` и `~/.local/share/engineering-standards/task/bin/task setup --check` в корне этого репозитория — строки шагов, как в задаче 14; `git grep -n '(' -e 'scripts/task' -e 'scripts/setup' -e 'TASK_PLUGIN_ROOT' -e 'SetupMain' ')' --and --not -e 'scripts/task --help' -- scripts hooks skills agents rules README.md docs/commands docs/README.md` — без строк (`scripts/task --help` — произвольная строка проверки в тестовых данных команд, не запускатель).
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL` (порог покрытия 97: `runSetup` и `makeSteps` — в исключённом `MainKt`, как прежде в `SetupMainKt`).
- [x] 6. Коммит — `PluginRoot.kt`, `PluginRootSpec.kt`, `Main.kt`, удаление `SetupMain.kt`, `scripts/build.gradle.kts`.

### Задача 19: Исправления по ревью
Ревью плана: В1 — тест порядка версий не ловит строковое сравнение; СВ1 — вызовы с тремя и более аргументами одной строкой (KT-FMT-11); СМ4 — `TaskLink.run` совмещает ссылку и PATH (KT-NAME-8); СМ3 — `install` и `finding` в `TaskLink.kt` без глагола возврата (KT-NAME-9).
- Изменить: `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`, `scripts/src/test/resources/update/maven-metadata-later.xml`
- Изменить: `TaskLink.kt`, `Main.kt`, `TaskInstallation.kt`; Kotlin-файлы из `git diff --stat b0caf7a HEAD -- scripts/src` — только перенос аргументов

- [x] 1. Тест — `maven-metadata-later.xml`: `<versions>` — `1.0.9`, `1.0.10`, `1.0.2` в этом порядке. `UpdateCommandSpecData.kt`: вместо `LATER_VERSION` — `const val EARLIER_VERSION = "1.0.9"` и `const val LATER_ARCHIVE_URL = "$PACKAGES_URL/1.0.10/task-1.0.10.zip"`; комментарий над `makeLaterMetadata` — «Номера 1.0.9, 1.0.10, 1.0.2: строкой больше 1.0.9, первая — 1.0.9, последняя — 1.0.2, номером больше — 1.0.10.»; `makeLaterInstallation` → `makeEarlierInstallation`, пишет `"$EARLIER_VERSION\n"`. `UpdateCommandSpec.kt` — случай «номера 1.0.9 и 1.0.10, установлена 1.0.10» заменить:
  ```kotlin
      given(name = "номера 1.0.9, 1.0.10 и 1.0.2, установлена 1.0.9") {
          every { download.read(METADATA_URL, GRADLE_TOKEN) } returns makeLaterMetadata()
          every { download.read(LATER_ARCHIVE_URL, GRADLE_TOKEN) } returns makeArchive()
          makeEarlierInstallation(fileSystem)
          `when` {
              command.run(emptyList(), console)
              then {
                  verifySequence {
                      download.read(METADATA_URL, GRADLE_TOKEN)
                      download.read(LATER_ARCHIVE_URL, GRADLE_TOKEN)
                      console.line(text = "task обновлён: 1.0.9 → 1.0.10")
                  }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*UpdateCommandSpec*'` — `BUILD SUCCESSFUL`. Проверка, что тест ловит регресс: временно в `UpdateCommand.findLatest` `.maxByOrNull { version -> toNumber(version) }` → `.maxByOrNull { version -> version }` — тест падает; вернуть как было, не коммитить.
- [x] 3. Код — `TaskLink.kt`: `run` — две находки, ссылка и PATH; `install` → `installLink`, `finding` → `makeFinding` (все вызовы):
  ```kotlin
      override fun run(mode: Setup.Mode): List<Finding> {
          return listOfNotNull(makeLinkFinding(mode), findPathNote())
      }

      private fun makeLinkFinding(mode: Setup.Mode): Finding {
          // тело — прежние строки run от `val link` до `when` включительно; `val finding = when` → `return when`;
          // ветка else:
          //     else -> installLink(
          //         link = link,
          //         program = program,
          //         wasWrapper = hasLink,
          //     )
      }

      // Заметка, когда ~/.local/bin нет в PATH: ссылка стоит, а task из терминала не находится.
      private fun findPathNote(): Finding? {
          val bin = home.resolve(BIN)
              .toString()
          val hasBin = path.split(':')
              .any { entry -> entry.trimEnd('/') == bin }
          if (hasBin) {
              return null
          }
          val note = "~/$BIN нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/$BIN:\$PATH\""
          return Finding(
              status = Finding.Status.NOTE,
              area = AREA,
              text = note,
          )
      }
  ```
  `Main.kt` — столбцом: `runSetup(…)` в `main` (`val code = runSetup(directory = …, pluginRoot = …, args = invocation.args` / `.drop(n = 1))`, затем `exitProcess(code)`), `BoardSetup(…)`, `StartCommand(…)`, `DoneCommand(…)`, `FinalCommand(…)`, `NewCommand(…)`, `PlanCommand(…)`. `TaskInstallation.unpack` — `.forEach { entry ->` и `unpackEntry(zip = zip, entry = entry, target = target)` столбцом. Остальные вызовы с тремя и более аргументами одной строкой в Kotlin-файлах из `git diff --stat b0caf7a HEAD -- scripts/src` — столбцом (KT-FMT-11, и в тестах).
- [x] 4. Запустить `./gradlew :scripts:test --tests '*TaskLinkSpec*' --tests '*UpdateCommandSpec*'` — `BUILD SUCCESSFUL`, `TaskLinkSpec` — 13 тестов, как в задаче 13.
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — `UpdateCommandSpec.kt`, `UpdateCommandSpecData.kt`, `maven-metadata-later.xml`, `TaskLink.kt`, `Main.kt`, `TaskInstallation.kt` и файлы с перенесёнными аргументами.

### Приёмка
- [x] Сборка без ограничения языка 2.2; бейзлайн без строк удалённых файлов
- [x] Нет `TASK_PLUGIN_ROOT` и `SetupMain.kt`; `task setup` работает из установки
- [x] README описывает установку, `task update`, `task setup`; в `docs/` нет `scripts/setup`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам
- [x] Полный набор тестов зелёный: `./gradlew :scripts:check`
- [x] Документация: `README.md` «Подключение», `docs/commands/` — обновлены

## Открыто
- Доступ `GITHUB_TOKEN` этого репозитория к пакету KotestKit (настройки пакета, «Manage Actions access») — владелец — до первого запуска workflow после слияния итогового PR.
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка — после слияния итогового PR в `dev` и первого запуска workflow:
  - `task update` — «task обновлён: 1.0.0 → 1.0.<N>» (установка из `installDist`), повтор — «task 1.0.<N> — последняя версия»;
  - новая сессия Claude — `task --help` работает, без компиляции; в stderr хука — строка `task update`;
  - `task setup --check` в проекте с плагином — `~/.local/bin/task: ссылка на установленный task`;
  - на машине только JDK 21: `kotlin`/`kotlinc` не нужны (`command -v kotlinc` может быть пустым — `task` работает).

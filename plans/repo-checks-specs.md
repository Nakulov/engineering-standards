# Спеки repo-checks и удаление модуля :scripts

**Цель:** спеки содержимого репозитория переезжают из `:scripts` в `:repo-checks`, добавляется раздел «Доска» и спека сверки статусов, модуль `:scripts` удаляется вместе с бейзлайнами.
**Архитектура:** файлы переносятся блоками по смыслу (`git mv` + смена пакета + чтение корня через `RepoRoot`); спеки с логикой в файле данных переписываются: логика уходит в отдельные файлы, данные остаются литералами. Бейзлайн в `repo-checks` не переезжает — нарушения исправляются в коде.
**Стек:** Kotlin, Gradle, Kotest + KotestKit, detekt (стандарт `standards.kotlin`).

Сокращения путей в плане:
- `S` = `scripts/src/test/kotlin/io/github/nakulov/standards`
- `R` = `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks`

---

## Ограничения
- Не трогать: жёстких нет.
- Бейзлайн detekt не переезжает в новые модули и не пополняется (README кодстайла, «Бейзлайн detekt»; груминг #166, отклонено).
- `@Suppress` не пишем без согласия пользователя (KT-DOC-7): нарушение исправляется в коде.
- Публичный репозиторий: в текстах и примерах — только абстрактное.
- Порог покрытия `:scripts` не снижаем (KT-TEST-7): если `:scripts:check` упрётся в порог, когда в модуле не останется кода, — остановиться и спросить (см. «Открыто»).

## Обзор
- Что реализуется: перенос 20 тестовых файлов из `:scripts` в `:repo-checks`; удаление мёртвого `Git.kt`; `findPluginRoot` вместо функции — две строки в `Main.kt`; раздел «Доска» в `docs/workflow.md` и спека `FindBoardErrorsSpec`; удаление модуля `:scripts`.
- Какую проблему решает: спеки содержимого репозитория отделены от тестов кода; два бейзлайна detekt удалены, а не перенесены; статус на доске нельзя добавить или переименовать в коде без документа (и наоборот).
- Как встраивается: `:repo-checks` — уже существующий модуль только со спеками (`scripts/ARCHITECTURE.md`); порядок блоков — из груминга #166.
- Критерии цели:
  - `./gradlew :repo-checks:check` зелёный, включая `FindBoardErrorsSpec`;
  - в `modules.settings.gradle.kts` нет `include("scripts")`;
  - файлов `scripts/detekt-baseline-*.xml` нет;
  - `findPluginRoot` и `Git` в коде не осталось;
  - установленный `task` по-прежнему находит шаблоны плагина.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` — фасад, не используется нигде, кроме `GitSpec`;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/PluginRoot.kt` — `findPluginRoot(jar)`, единственный вызов `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt:37`;
  - `S/plugin/*` (16 файлов) и `S/task/{Markers,Templates}Spec*` (4 файла) — спеки содержимого репозитория;
  - `R/RepoRoot.kt` — единственное место модуля, читающее `System.getProperty`;
  - `scripts/ARCHITECTURE.md:12,14,28` — таблица модулей и правило про `Git`;
  - `Status.kt` — `scripts/core/src/main/kotlin/io/github/nakulov/standards/lifecycle/Status.kt:9-13`, пять статусов с `title`.
- Паттерны: `R/FindRepoArchitectureErrors.kt` и `R/FindArchitectureErrors*.kt` — чистая функция по тексту + функция, читающая репозиторий через `RepoRoot.path`, + спека с `withGivens` и одним тестом по настоящему репозиторию. Блок «Вне стандарта» в комментарии — как там.
- Расхождение образца с банком: `S/task/TemplatesSpec.kt` нарушает KT-FMT-11 (вызов длиннее 120 символов), `S/task/MarkersSpecData.kt` и `TemplatesSpecData.kt` — KT-TEST-6 и KT-TEST-2 (логика в файле данных); пишем по банку.
- Зависимости: `:repo-checks` уже видит `:core` (`PrBody`, `StageBody`, `LabelFacts`, `IssueTemplate`, `PythonConfigFacts`, `Status`); для `ProcessShell` нужен `:adapters` (задача 8). `testImplementation` в таблицу `ARCHITECTURE.md` не пишется — её сверка берёт только `implementation`, `api`, `ksp`.

Подходы: из груминга — перенос с переписыванием; отклонён перенос бейзлайна. Python-шаблоны переносятся как есть, с настоящими ruff и pytest.

## Структура файлов
Блок PR 1:
- Удалить: `scripts/src/main/.../task/git/Git.kt`, `scripts/src/test/.../task/git/GitSpec.kt`, `scripts/src/test/resources/pr/body.md`, `scripts/detekt-baseline-main.xml`
- Удалить: `scripts/src/main/.../task/cli/PluginRoot.kt`, `scripts/src/test/.../task/cli/PluginRootSpec.kt`
- Изменить: `scripts/app/src/main/.../task/cli/Main.kt:12,37` — `findPluginRoot` заменяется на `jarPath.parent.parent`
- Изменить: `scripts/app/build.gradle.kts:76-77` — убрать `implementation(projects.scripts)`
- Изменить: `scripts/ARCHITECTURE.md:12,28` — `:app` без `:scripts`; правило про `Git` уходит
- Изменить: `scripts/build.gradle.kts:7-9` — комментарий про фасад `Git`

Блок PR 2 (банк и памятка):
- Перенести: `S/plugin/{BankIndexSpec,FindBankIndexErrors,FindBankSections,FindWorkflowErrors,FindWorkflowErrorsSpec,FindWorkflowErrorsSpecData,FindRepoWorkflowErrors}.kt` → `R/`
- Изменить: `scripts/repo-checks/build.gradle.kts` — входы теста: каталоги репозитория целиком

Блок PR 3 (маркеры):
- Перенести и переписать: `S/task/MarkersSpec.kt` → `R/MarkersSpec.kt`
- Создать: `R/MarkerCopies.kt` — пара «источник — копия» и префикс блоков
- Создать: `R/FindRepoMarkerCopies.kt` — какие файлы репозитория — копии друг друга
- Создать: `R/ReadMarkerBlocks.kt` — блоки с маркерами из файла
- Создать: `R/FindMarkerMismatches.kt` — блоки, где копия расходится с источником
- Создать: `R/FindSourceMarkers.kt` — имена блоков источников
- Удалить: `S/task/MarkersSpecData.kt` (логика ушла в файлы выше, данных не осталось)

Блок PR 4 (шаблоны):
- Перенести и переписать: `S/task/TemplatesSpec.kt` → `R/TemplatesSpec.kt`
- Создать: `R/FindConcreteContent.kt`, `R/FindTemplatesWithoutLabel.kt`, `R/ReadProjectTemplate.kt`
- Удалить: `S/task/TemplatesSpecData.kt`

Блок PR 5 (хук сессии):
- Перенести: `S/plugin/{SessionStartHookSpec,SessionStartHookSpecData,HookRun}.kt` → `R/`
- Изменить: `R/RepoRoot.kt` — добавляется `cache`; `scripts/repo-checks/build.gradle.kts` — свойство `task.cache`

Блок PR 6 (Python-шаблоны):
- Перенести: `S/plugin/{PythonTemplatesSpec,PythonTemplatesSpecData,FindRuffOutput,FindPytestFailure,HasRuffSeedExtend,WriteProjectFile}.kt` → `R/`
- Изменить: `scripts/repo-checks/build.gradle.kts` — `testImplementation(projects.adapters)`, `testImplementation(libs.jakarta.inject)`

Блок PR 7 (доска):
- Изменить: `docs/workflow.md` — раздел «Доска»
- Создать: `R/FindBoardErrors.kt`, `R/FindRepoBoardErrors.kt`, `R/FindBoardErrorsSpec.kt`, `R/FindBoardErrorsSpecData.kt`

Блок PR 8 (удаление `:scripts`):
- Изменить: `modules.settings.gradle.kts:1-2`, `scripts/ARCHITECTURE.md`, `R/FindRepoArchitectureErrors.kt`, `R/FindArchitectureErrorsSpecData.kt`, `scripts/repo-checks/build.gradle.kts`
- Удалить: `scripts/build.gradle.kts`, `scripts/detekt-baseline-test.xml`, оставшееся в `scripts/src/`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: перенос блоками; каждый блок оставляет проект собираемым и тесты зелёными (`:scripts` и `:repo-checks` собираются по отдельности).
- Решения:
  - корень репозитория читает только `RepoRoot`; спеки берут файлы от `RepoRoot.path` (`java.nio.file.Path`), без `System.getProperty` — решение 1 задачи;
  - логика уходит из файлов данных в файлы `Find…`/`Read…` (KT-TEST-6, KT-TEST-2): образец — `FindArchitectureErrors.kt` + `FindArchitectureErrorsSpecData.kt`;
  - строковые шаблоны регулярных выражений — `private const val …_PATTERN`, `Regex` строится в функции: так нет `val` без `const` (KT-TEST-5 в данных; в коде — как в `FindArchitectureErrors.kt`);
  - `findPluginRoot` не переносится: в `Main.kt` уже есть `jarPath: Path`, вся функция — `jarPath.parent.parent`; тест функции не нужен. Подтверждено пользователем в `/decompose` 2026-12-07; решение груминга «`findPluginRoot` + `PluginRootSpec` в `:app`» изменено при плане — записать в «Решено в работе» задачи #166;
  - интерфейс файловой системы (решение 1 груминга): спеки читают репозиторий через `RepoRoot.path` (`java.nio.file.Path`) без своего интерфейса — проверяются файлы, а не код; изменено при плане — записать в «Решено в работе» задачи #166;
  - раздел «Доска» — таблица `| Статус | Что значит |` из пяти строк, названия как `Status.title`; сверка в обе стороны (решение 2 задачи).
- Как вписывается в систему: `:repo-checks` — только тесты, порог покрытия 0 (`scripts/repo-checks/build.gradle.kts`).
- Обратная совместимость: не нужна — модуль со спеками, API нет.
- Запасной: Python-спеки не переносить, если `uv`/`ruff` в `:repo-checks` не запускаются, а в `:scripts` запускались — переходим, если задача 8 упрётся в окружение, а не в код (вернуться к пользователю).
- Отклонено: перенос бейзлайна с файлами — долг переезжает в новые модули, записи привязаны к именам и сигнатурам и при переписывании перестанут совпадать; сверка шаблонов Python по тексту без запуска ruff — спека перестаёт ловить поломку шаблоном ruff в чужом проекте.

## Технические детали
- Структуры данных и изменения: `MarkerCopies(source, copy, prefix)` — новый data-класс; остальное — функции.
- Параметры и форматы: раздел «Доска» — между `## Доска` и следующим `## `, строки `| <статус> | …`, заголовок таблицы `Статус` и разделитель пропускаются.
- Поток обработки: `findRepo…()` читает файл через `RepoRoot.path` и вызывает чистую функцию по тексту; спека сверяет результат с пустым списком.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: убрать мёртвый код и `findPluginRoot` — ≈ 4 файла
  - [x] Задача 1: удалить фасад `Git` и неиспользуемое
  - [x] Задача 2: заменить `findPluginRoot` на `jarPath.parent.parent`, убрать `app → :scripts`
  - [x] Приёмка
- PR 2: спеки банка и памятки в `repo-checks` — ≈ 8 файлов
  - [x] Задача 3: перенести спеки банка и памятки
  - [x] Приёмка
- PR 3: спека маркеров в `repo-checks` без логики в данных — ≈ 6 файлов
  - [x] Задача 4: переписать и перенести спеку маркеров
  - [x] Приёмка
- PR 4: спека шаблонов в `repo-checks` без логики в данных — ≈ 4 файла
  - [x] Задача 5: переписать и перенести спеку шаблонов
  - [x] Приёмка
- PR 5: спека хука сессии в `repo-checks` — ≈ 5 файлов
  - [x] Задача 6: перенести спеку хука `session-start`
  - [x] Приёмка
- PR 6: Python-шаблоны в `repo-checks` — ≈ 7 файлов
  - [x] Задача 7: перенести спеки Python-шаблонов
  - [x] Приёмка
- PR 7: раздел «Доска» и сверка статусов — ≈ 5 файлов
  - [x] Задача 8: раздел «Доска» и `FindBoardErrors`
  - [ ] Приёмка
- PR 8: `:scripts` удалён — ≈ 5 файлов
  - [ ] Задача 9: удалить модуль `:scripts` и бейзлайны
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- [ ] установленный `task` находит шаблоны плагина (`./gradlew :app:installDist`, затем `task setup --check`)
- [ ] `scripts/detekt-baseline-*.xml` нет

## PR 1: убрать мёртвый код и `findPluginRoot`
**Объём:** `Git.kt`, `GitSpec.kt`, `pr/body.md`, `detekt-baseline-main.xml`, `PluginRoot.kt`, `PluginRootSpec.kt` (удаления не считаются); `Main.kt`, `app/build.gradle.kts`, `ARCHITECTURE.md`, `scripts/build.gradle.kts` — ≈ 4 файла

### Задача 1: удалить фасад `Git` и неиспользуемое
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` — нигде не вызывается, кроме `GitSpec`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/git/GitSpec.kt`
- Удалить: `scripts/src/test/resources/pr/body.md` — ссылок нет
- Удалить: `scripts/detekt-baseline-main.xml` — единственная запись `TooManyFunctions:Git.kt:Git`
- Изменить: `scripts/ARCHITECTURE.md:28` — убрать предложение про фасад `Git`
- Изменить: `scripts/build.gradle.kts:7-9` — комментарий к `jakarta.inject`

Тест: не применим — удаление кода без вызовов; проверка — сборка. Проверки языка — те же команды.

- [x] 1. Проверить, что вызовов нет: `grep -rn "task.git.Git\b\|body.md" scripts --include=*.kt --include=*.kts` — только `Git.kt` и `GitSpec.kt`
- [x] 2. Удалить файлы: `git rm scripts/src/main/kotlin/io/github/nakulov/standards/task/git/Git.kt` (и остальные четыре, по одному вызову)
- [x] 3. `scripts/ARCHITECTURE.md` — удалить строку 28 целиком:
  ```
  -  Фасад `Git` из `:scripts` — тоже `@Inject constructor`, как адаптер: ради него `:scripts` берёт `jakarta.inject`.
  ```
  (в предыдущей строке 27 текст «…команды — `@IntoSet`.» остаётся)
- [x] 4. `scripts/build.gradle.kts` — комментарий над `implementation(libs.jakarta.inject)`:
  было: `// Фасад Git — @Inject constructor, как адаптеры: граф :app собирает его без @Provides на шесть параметров.`
  стало: `// Спеки запускают ProcessShell из :adapters: его конструктор помечен аннотациями jakarta.inject.`
- [x] 5. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL` (в `:scripts` ещё `PluginRoot.kt` с `PluginRootSpec`, порог покрытия держится)
- [x] 6. Коммит — `task commit --message-file <файл>`

### Задача 2: заменить `findPluginRoot` на `jarPath.parent.parent`, убрать `app → :scripts`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt:12,37`
- Изменить: `scripts/app/build.gradle.kts:76-77`
- Изменить: `scripts/ARCHITECTURE.md:12` — `:app` без `:scripts`
- Удалить: `scripts/src/main/.../task/cli/PluginRoot.kt`, `scripts/src/test/.../task/cli/PluginRootSpec.kt`

Тест: не применим — `main` вызывает `exitProcess`, тест его не вызовет (KT-TEST-7); `PluginRootSpec` проверял одну строку из двух `parent`, а не поведение программы. Проверка — сборка и ручной запуск (приёмка).

- [x] 1. Сначала сломать таблицу: в `scripts/ARCHITECTURE.md:12` ячейка модулей `:app` — `` `:core`, `:adapters`, `:scripts` `` → `` `:core`, `:adapters` ``
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `:app зависит от :scripts в сборке, нет в scripts/ARCHITECTURE.md`
- [x] 3. `scripts/app/build.gradle.kts` — удалить две строки (76–77):
  ```kotlin
      // Прежний код до переноса по слоям: команды и setup, которые собирает граф Dagger.
      implementation(projects.scripts)
  ```
- [x] 4. `Main.kt` — KDoc, строка 12:
  было: ` * Шаблоны плагина — от папки установки ([findPluginRoot]).`
  стало: ` * Шаблоны плагина — от папки установки: jar программы лежит в её `lib/`, шаблоны — в её `templates/`.`
  и строка 37:
  было: `        pluginRoot = Path.of(findPluginRoot(jarPath.toString())),`
  стало:
  ```kotlin
          pluginRoot = jarPath.parent
              .parent,
  ```
- [x] 5. Удалить `PluginRoot.kt` и `PluginRootSpec.kt` — `git rm` по одному
- [x] 6. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`
- [x] 6а. (по решению пользователя) `scripts/build.gradle.kts` — для модуля без `src/main` отключить `detektTest` по условию наличия `src/main`, без `@Suppress` и без снижения порога 97:
  ```kotlin
  tasks.named("detektTest") {
      enabled = layout.projectDirectory.dir("src/main").asFile.exists()
  }
  ```
- [x] 7. Запустить `./gradlew :app:check :scripts:check :repo-checks:check` — `BUILD SUCCESSFUL`. Здесь в `:scripts` не остаётся основного кода: упал `koverVerify` порогом 97 — остановиться и спросить пользователя, порог не снижать (KT-TEST-7, «Открыто»)
- [x] 8. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: `grep -rn "findPluginRoot\|task.git.Git" scripts` пусто
- [x] Крайние случаи: порог покрытия `:scripts` без основного кода — проверен в задаче 2, шаг 7
- [x] Полный набор тестов зелёный: `./gradlew check`
- [ ] Вручную: `./gradlew :app:installDist`, затем установленный `task setup --check` в репозитории проекта сверяет файлы с шаблонами плагина (`pluginRoot` читают `FileFacts.kt:136-143`) — ожидаемо: отчёт сверки, а не «файл не найден»

## PR 2: спеки банка и памятки в `repo-checks`
**Объём:** 7 файлов переносятся + `scripts/repo-checks/build.gradle.kts`; ≈ 8 файлов

### Задача 3: перенести спеки банка и памятки
- Перенести: `S/plugin/BankIndexSpec.kt`, `FindBankIndexErrors.kt`, `FindBankSections.kt`, `FindWorkflowErrors.kt`, `FindWorkflowErrorsSpec.kt`, `FindWorkflowErrorsSpecData.kt`, `FindRepoWorkflowErrors.kt` → `R/`
- Изменить: `scripts/repo-checks/build.gradle.kts` — входы теста

- [x] 1. Падающий тест: перенести спеки и данные без логики — по одному вызову `git mv scripts/src/test/kotlin/io/github/nakulov/standards/plugin/<файл> scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/<файл>` для `BankIndexSpec.kt`, `FindWorkflowErrorsSpec.kt`, `FindWorkflowErrorsSpecData.kt`; в каждом заменить первую строку на `package io.github.nakulov.standards.repochecks`
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*BankIndexSpec*' --tests '*FindWorkflowErrorsSpec*'` — падает: `Unresolved reference: findBankIndexErrors`
- [x] 3. Перенести остальные четыре файла (`git mv`, смена пакета на `io.github.nakulov.standards.repochecks`). `FindWorkflowErrors.kt` — без других правок. В `FindBankSections.kt`, `FindBankIndexErrors.kt`, `FindRepoWorkflowErrors.kt` корень читается через `RepoRoot`:
  - `FindBankSections.kt` и `FindBankIndexErrors.kt` — строка `val docs = File(System.getProperty(/* key = */ "task.repoRoot"), /* child = */ "docs")` заменяется на
    ```kotlin
        val docs = RepoRoot.path
            .resolve(/* other = */ "docs")
            .toFile()
    ```
  - `FindRepoWorkflowErrors.kt` — `val root = File(System.getProperty(/* key = */ "task.repoRoot"))` заменяется на
    ```kotlin
        val root = RepoRoot.path
            .toFile()
    ```
    остальное — как было
  - комментарии «Вне стандарта…» остаются как есть
- [x] 4. `scripts/repo-checks/build.gradle.kts` — блок `tasks.test` целиком:
  ```kotlin
  tasks.test {
      useJUnitPlatform()
      // Корень репозитория для спек: читает его только RepoRoot.
      systemProperty(/* name = */ "task.repoRoot", rootProject.projectDir.absolutePath)
      // Спеки читают эти файлы через RepoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
      inputs.files(
          rootProject.files(
              "skills", "agents", "rules", "docs", "templates", ".github",
              "hooks/session-start", "modules.settings.gradle.kts",
          ),
          rootProject.fileTree(/* baseDir = */ "scripts") {
              include("ARCHITECTURE.md", "build.gradle.kts", "*/build.gradle.kts")
          },
      )
          .withPropertyName(/* propertyName = */ "repoFiles")
  }
  ```
- [x] 5. Запустить `./gradlew :repo-checks:test --tests '*BankIndexSpec*' --tests '*FindWorkflowErrorsSpec*'` — `BUILD SUCCESSFUL`
- [x] 6. Запустить `./gradlew :repo-checks:check :scripts:check` — `BUILD SUCCESSFUL`
- [x] 7. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: в `:scripts` нет `BankIndexSpec` и `FindWorkflowErrorsSpec`, в `:repo-checks` — есть и зелёные
- [x] Крайние случаи: правка `docs/README.md` без правки кода перезапускает тест (входы `repoFiles`)
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 3: спека маркеров в `repo-checks` без логики в данных
**Объём:** `MarkersSpec`, `MarkerCopies`, `FindRepoMarkerCopies`, `ReadMarkerBlocks`, `FindMarkerMismatches`, `FindSourceMarkers`; ≈ 6 файлов (`MarkersSpecData` удаляется)

### Задача 4: переписать и перенести спеку маркеров
- Перенести: `S/task/MarkersSpec.kt` → `R/MarkersSpec.kt`
- Создать: `R/MarkerCopies.kt`, `R/FindRepoMarkerCopies.kt`, `R/ReadMarkerBlocks.kt`, `R/FindMarkerMismatches.kt`, `R/FindSourceMarkers.kt`
- Удалить: `S/task/MarkersSpecData.kt`

- [x] 1. Падающий тест: `git mv` спеки; пакет → `io.github.nakulov.standards.repochecks`; комментарий над классом и тело спеки:
  ```kotlin
  // Вне стандарта: спека проверяет не класс, а пары файлов — блоки между маркерами в них копии 1 в 1:
  // `plan:*` — `skills/decompose/SKILL.md` и `agents/plan-reviewer.md`,
  // `execute:*` — `skills/execute/SKILL.md` и `agents/plan-executor.md`,
  // `rules:<правило>` — `rules/<правило>.md` и агенты, которым оно нужно: правила плагина грузятся только
  // основной сессии,
  // `agents:*` — `agents/plan-executor.md` и 3 ревьюера.
  // Пары файлов — в FindRepoMarkerCopies, чтение блоков — в ReadMarkerBlocks, сравнение — в FindMarkerMismatches.
  ```
  далее класс:
  ```kotlin
  class MarkersSpec : BehaviorSpec({
      shouldReturnTest(
          expected = emptyList<String>(),
          options = TestOptions(name = "блоки plan:*, execute:*, rules:* и agents:* — копии 1 в 1"),
      ) {
          findMarkerMismatches(copies = findRepoMarkerCopies())
      }

      shouldReturnTest(
          expected = listOf(
              "agents:working-folder",
              "execute:unit",
              "plan:coverage",
              "plan:decomposition",
              "plan:granularity",
              "plan:no-stubs",
              "plan:types",
              "rules:bank",
              "rules:bash-commands",
          ),
          options = TestOptions(name = "в источниках все блоки plan:*, execute:*, rules:* и agents:*"),
      ) {
          findSourceMarkers(copies = findRepoMarkerCopies())
      }
  })
  ```
  Перенос — `git mv` старой `MarkersSpec.kt`, затем правка; `class … : BehaviorSpec({` в одну строку (без `ktlint_official` переноса)
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — падает: `Unresolved reference: findRepoMarkerCopies`
- [x] 3. Код. `R/MarkerCopies.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  /** Источник и копия, у которых блоки [prefix] — копии 1 в 1: [prefix] — имя блока или его часть до `:`. */
  data class MarkerCopies(
      val source: String,
      val copy: String,
      val prefix: String,
  )
  ```
  `R/FindRepoMarkerCopies.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  // Вне стандарта: пары файлов — факт о репозитории, а не данные случая: правило плагина → агенты с его копией
  // (правила плагина грузятся только основной сессии).
  private fun findRuleAgents(): Map<String, List<String>> {
      return mapOf(
          "bash-commands" to listOf(
              "plan-executor",
              "implementation-reviewer",
              "test-reviewer",
              "standards-reviewer",
          ),
          "bank" to listOf(
              "plan-executor",
              "plan-reviewer",
              "standards-reviewer",
          ),
      )
  }

  /** Пары файлов репозитория, у которых блоки с маркерами — копии 1 в 1. */
  fun findRepoMarkerCopies(): List<MarkerCopies> {
      val skillCopies = listOf(
          MarkerCopies(
              source = "skills/decompose/SKILL.md",
              copy = "agents/plan-reviewer.md",
              prefix = "plan",
          ),
          MarkerCopies(
              source = "skills/execute/SKILL.md",
              copy = "agents/plan-executor.md",
              prefix = "execute",
          ),
      )
      val ruleCopies = findRuleAgents().flatMap { (rule, agents) ->
          agents.map { agent ->
              MarkerCopies(
                  source = "rules/$rule.md",
                  copy = "agents/$agent.md",
                  prefix = "rules:$rule",
              )
          }
      }
      val reviewers = listOf(
          "implementation-reviewer",
          "test-reviewer",
          "standards-reviewer",
      )
      val agentCopies = reviewers.map { reviewer ->
          MarkerCopies(
              source = "agents/plan-executor.md",
              copy = "agents/$reviewer.md",
              prefix = "agents",
          )
      }
      return skillCopies + ruleCopies + agentCopies
  }
  ```
  `R/ReadMarkerBlocks.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import kotlin.io.path.readText

  // Блок: `<!-- >>> <префикс>:<имя> -->` + перевод строки + текст + `<!-- <<< <префикс>:<имя> -->`; `\1` — то же имя.
  private const val BLOCK_PATTERN = "<!-- >>> ([a-z]+:[a-z-]+) -->\\n(.*?)<!-- <<< \\1 -->"

  /**
   * Блоки файла [path] от корня репозитория: имя → текст; только блоки [prefix] или `[prefix]:…`.
   * Вне стандарта: функция читает файл репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
   */
  fun readMarkerBlocks(path: String, prefix: String): Map<String, String> {
      val text = RepoRoot.path
          .resolve(path)
          .readText()
      return Regex(pattern = BLOCK_PATTERN, option = RegexOption.DOT_MATCHES_ALL).findAll(input = text)
          .associate { match -> match.groupValues[1] to match.groupValues[2] }
          .filterKeys { name -> name == prefix || name.startsWith(prefix = "$prefix:") }
  }
  ```
  `R/FindMarkerMismatches.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  /** Имена блоков, чей текст в источнике и копии расходится или есть только в одном файле. */
  fun findMarkerMismatches(copies: List<MarkerCopies>): List<String> {
      return copies.flatMap { pair ->
          val source = readMarkerBlocks(path = pair.source, prefix = pair.prefix)
          val copy = readMarkerBlocks(path = pair.copy, prefix = pair.prefix)
          (source.keys + copy.keys).sorted()
              .filter { name -> source[name] != copy[name] }
      }
  }
  ```
  `R/FindSourceMarkers.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  /** Имена блоков всех источников по алфавиту, без повторов — пустой источник не даёт ложно-зелёного сравнения. */
  fun findSourceMarkers(copies: List<MarkerCopies>): List<String> {
      return copies.flatMap { pair -> readMarkerBlocks(path = pair.source, prefix = pair.prefix).keys }
          .distinct()
          .sorted()
  }
  ```
  Удалить `S/task/MarkersSpecData.kt` (`git rm`)
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :repo-checks:check :scripts:check` — `BUILD SUCCESSFUL` (нарушения — исправить в коде, `@Suppress` не писать)
- [x] 6. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: `MarkersSpec` в `:repo-checks` зелёная; тот же результат, что в `:scripts` до переноса (два теста, 9 блоков)
- [x] Крайние случаи: правка блока в `rules/bank.md` без копии в агенте роняет спеку (проверить вручную и откатить)
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 4: спека шаблонов в `repo-checks` без логики в данных
**Объём:** `TemplatesSpec`, `FindConcreteContent`, `FindTemplatesWithoutLabel`, `ReadProjectTemplate`; ≈ 4 файла (`TemplatesSpecData` удаляется)

### Задача 5: переписать и перенести спеку шаблонов
- Перенести: `S/task/TemplatesSpec.kt` → `R/TemplatesSpec.kt`
- Создать: `R/FindConcreteContent.kt`, `R/FindTemplatesWithoutLabel.kt`, `R/ReadProjectTemplate.kt`
- Удалить: `S/task/TemplatesSpecData.kt`

- [x] 1. Падающий тест: `git mv` спеки; файл целиком (вызов длиннее 120 символов — аргументы по строкам, KT-FMT-11):
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.newtask.IssueTemplate
  import io.kotest.core.spec.style.BehaviorSpec

  // Вне стандарта: спека проверяет не класс, а файлы шаблонов `templates/**` — в них нет конкретного содержимого
  // (итоги груминга попали в шаблон задачи и прошли ревью): поиск — в FindConcreteContent.
  // Второй тест: у каждого шаблона задачи есть метка типа в `labels.yml` — иначе `task new` сломается только в чужом
  // репозитории (FindTemplatesWithoutLabel). Третий — метка настоящего шаблона каждого типа (ReadProjectTemplate).
  class TemplatesSpec : BehaviorSpec({
      shouldReturnTest(
          expected = emptyMap<String, List<String>>(),
          options = TestOptions(name = "нет дат и #N вне комментариев"),
      ) {
          findConcreteContent()
      }

      shouldReturnTest(
          expected = emptyList<String>(),
          options = TestOptions(name = "метка каждого шаблона — в labels.yml"),
      ) {
          findTemplatesWithoutLabel()
      }

      // Настоящие шаблоны репозитория: у каждого типа — своя метка.
      withGivens(
          nameFn = { case -> "метка шаблона проекта: ${case.arg2}" },
          case(arg1 = "type:task", arg2 = "task"),
          case(arg1 = "type:bug", arg2 = "bug"),
          case(arg1 = "type:epic", arg2 = "epic"),
          case(arg1 = "type:research", arg2 = "research"),
      ) { expected, type ->
          shouldReturnTest(expected) {
              IssueTemplate.findTypeLabel(readProjectTemplate(type))
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*TemplatesSpec*'` — падает: `Unresolved reference: findConcreteContent`
- [x] 3. Код. `R/FindConcreteContent.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  private const val COMMENT_PATTERN = "<!--.*?-->"
  private const val CONCRETE_PATTERN = "[0-9]{4}-[0-9]{2}-[0-9]{2}|#[0-9]+"

  // Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
  /** Шаблон → даты и номера задач вне комментариев; пустая карта — шаблоны без конкретного содержимого. */
  fun findConcreteContent(): Map<String, List<String>> {
      val root = RepoRoot.path
          .toFile()
      val comment = Regex(pattern = COMMENT_PATTERN, option = RegexOption.DOT_MATCHES_ALL)
      val concrete = Regex(pattern = CONCRETE_PATTERN)
      val templates = root.resolve(relative = "templates")
          .walkTopDown()
          .filter { file -> file.isFile }
          .sortedBy { file -> file.path }
      val hits = templates.associate { file ->
          val text = comment.replace(input = file.readText(), replacement = "")
          val found = concrete.findAll(input = text)
              .map { match -> match.value }
              .toList()
          val relative = file.relativeTo(root)
              .path
          relative to found
      }
      return hits.filterValues { found -> found.isNotEmpty() }
  }
  ```
  `R/FindTemplatesWithoutLabel.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.standards.setup.LabelFacts
  import io.github.nakulov.standards.task.newtask.IssueTemplate

  private const val LABELS = "labels.yml"

  // Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
  /** Шаблоны `templates/github/ISSUE_TEMPLATE/`, чьей метки типа нет в `templates/github/labels.yml`. */
  fun findTemplatesWithoutLabel(): List<String> {
      val github = RepoRoot.path
          .resolve(/* other = */ "templates/github")
          .toFile()
      val labelsText = github.resolve(relative = LABELS)
          .readText()
      val labels = LabelFacts.parseLabels(text = labelsText, file = LABELS)
      val names = labels.map { label -> label.name }
      val templates = github.resolve(relative = "ISSUE_TEMPLATE")
          .listFiles { file -> file.extension == "md" }
          .orEmpty()
          .sortedBy { file -> file.name }
      return templates.filter { file -> IssueTemplate.findTypeLabel(file.readText()) !in names }
          .map { file -> file.name }
  }
  ```
  `R/ReadProjectTemplate.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.standards.task.newtask.IssueTemplate
  import kotlin.io.path.readText

  // Вне стандарта: функция читает шаблон репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
  /** Настоящий шаблон задачи типа [type] этого репозитория. */
  fun readProjectTemplate(type: String): String {
      return RepoRoot.path
          .resolve(IssueTemplate.FOLDER)
          .resolve(/* other = */ "$type.md")
          .readText()
  }
  ```
  Удалить `S/task/TemplatesSpecData.kt` (`git rm`)
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*TemplatesSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :repo-checks:check :scripts:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: `TemplatesSpec` в `:repo-checks` зелёная, четыре метки шаблонов и два поиска — как в `:scripts`
- [x] Крайние случаи: правка файла в `templates/` без правки кода перезапускает тест (входы `repoFiles`)
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 5: спека хука сессии в `repo-checks`
**Объём:** `SessionStartHookSpec`, `SessionStartHookSpecData`, `HookRun`, `RepoRoot`, `build.gradle.kts`; ≈ 5 файлов

### Задача 6: перенести спеку хука `session-start`
- Перенести: `S/plugin/SessionStartHookSpec.kt`, `SessionStartHookSpecData.kt`, `HookRun.kt` → `R/`
- Изменить: `R/RepoRoot.kt` — свойство `cache`; `scripts/repo-checks/build.gradle.kts` — свойство теста `task.cache`
- Добавить: `S/plugin/MakeTempDir.kt` — временная копия `makeTempDir` для Python-спек `:scripts` до PR 6

- [x] 1. Падающий тест: `git mv` трёх файлов в `R/`, пакет → `io.github.nakulov.standards.repochecks`
- [x] 2. Перевести `R/SessionStartHookSpecData.kt` на `RepoRoot` — две правки из блока «`R/SessionStartHookSpecData.kt`» шага 4; `RepoRoot.cache` ещё нет
- [x] 3. Запустить `./gradlew :repo-checks:test --tests '*SessionStartHookSpec*'` — падает: `Unresolved reference: cache`
- [x] 4. Код. `R/RepoRoot.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import java.nio.file.Path
  import kotlin.io.path.Path

  // Вне стандарта: корень репозитория и папка временных файлов — из свойств теста task.repoRoot и task.cache
  // (scripts/repo-checks/build.gradle.kts); единственное место модуля с System, спеки читают файлы от него.
  object RepoRoot {

      val path: Path = Path(System.getProperty(/* key = */ "task.repoRoot"))
      val cache: Path = Path(System.getProperty(/* key = */ "task.cache"))
  }
  ```
  `scripts/repo-checks/build.gradle.kts` — под `systemProperty("task.repoRoot", …)`:
  ```kotlin
      // Папка временных проектов и плагинов спек: внутри build/, чистится вместе со сборкой.
      systemProperty(
          /* name = */ "task.cache",
          layout.buildDirectory.dir(/* path = */ "test-cache").get().asFile.absolutePath,
      )
  ```
  `R/SessionStartHookSpecData.kt` — две правки, остальное без изменений:
  - `makeTempDir`: `val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "plugin")` →
    ```kotlin
        val base = RepoRoot.cache
            .resolve(/* other = */ "plugin")
            .toFile()
    ```
  - `makeHookPlugin`: `File(System.getProperty(/* key = */ "task.repoRoot"), /* child = */ "hooks/session-start").copyTo(target = hook)` →
    ```kotlin
        RepoRoot.path
            .resolve(/* other = */ "hooks/session-start")
            .toFile()
            .copyTo(target = hook)
    ```
- [x] 5. Запустить `./gradlew :repo-checks:test --tests '*SessionStartHookSpec*'` — `BUILD SUCCESSFUL`
- [x] 6. (по решению пользователя) `makeTempDir` остался нужен Python-спекам `:scripts` (`FindPytestFailure.kt`, `FindRuffOutput.kt`) до PR 6 — создать `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/MakeTempDir.kt` с временной копией:
  ```kotlin
  package io.github.nakulov.standards.plugin

  import java.io.File
  import java.nio.file.Files

  // Временная копия: makeTempDir перенесена в :repo-checks, а Python-спеки :scripts живут здесь до PR 6; удалить при их переносе.
  fun makeTempDir(prefix: String): File {
      val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "plugin")
      base.mkdirs()
      return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ prefix)
          .toFile()
  }
  ```
- [x] 7. Запустить `./gradlew :repo-checks:check :scripts:check` — `BUILD SUCCESSFUL`
- [x] 8. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: `SessionStartHookSpec` в `:repo-checks` зелёная
- [x] Крайние случаи: `System.getProperty` в `repo-checks` — только `RepoRoot.kt` (`grep -rn "System.getProperty" scripts/repo-checks/src`)
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 6: Python-шаблоны в `repo-checks`
**Объём:** `PythonTemplatesSpec`, `PythonTemplatesSpecData`, `FindRuffOutput`, `FindPytestFailure`, `HasRuffSeedExtend`, `WriteProjectFile`, `build.gradle.kts`; ≈ 7 файлов

### Задача 7: перенести спеки Python-шаблонов
- Перенести: `S/plugin/{PythonTemplatesSpec,PythonTemplatesSpecData,FindRuffOutput,FindPytestFailure,HasRuffSeedExtend,WriteProjectFile}.kt` → `R/`
- Изменить: `scripts/repo-checks/build.gradle.kts` — тестовые зависимости

- [x] 1. Падающий тест: `git mv` `PythonTemplatesSpec.kt`, `PythonTemplatesSpecData.kt`, пакет → `io.github.nakulov.standards.repochecks`
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*PythonTemplatesSpec*'` — падает: `Unresolved reference: findRuffOutput`
- [x] 3. Перенести `WriteProjectFile.kt` и `FindRuffOutput.kt`, `FindPytestFailure.kt`, `HasRuffSeedExtend.kt` (`git mv`, пакет). Код чтения шаблонов:
  - `FindRuffOutput.kt`: `val template = File(System.getProperty(/* key = */ "task.repoRoot"), TEMPLATE)` →
    ```kotlin
        val template = RepoRoot.path
            .resolve(TEMPLATE)
            .toFile()
    ```
  - `FindPytestFailure.kt`: две строки
    ```kotlin
        File(System.getProperty(/* key = */ "task.repoRoot"), TEMPLATE).copyTo(target = File(project, CONFIG))
        val coverage = File(System.getProperty(/* key = */ "task.repoRoot"), COVERAGE_TEMPLATE).readText()
    ```
    заменяются на
    ```kotlin
        RepoRoot.path
            .resolve(TEMPLATE)
            .toFile()
            .copyTo(target = File(project, CONFIG))
        val coverage = RepoRoot.path
            .resolve(COVERAGE_TEMPLATE)
            .readText()
    ```
    и добавляется `import kotlin.io.path.readText`
  - `HasRuffSeedExtend.kt`: `val lines = File(System.getProperty(/* key = */ "task.repoRoot"), TEMPLATE).readLines()\n        .map { line -> line.trim() }` →
    ```kotlin
        val lines = RepoRoot.path
            .resolve(TEMPLATE)
            .readLines()
            .map { line -> line.trim() }
    ```
    импорт `java.io.File` убрать, добавить `kotlin.io.path.readLines`
  - `makeTempDir` берётся из `R/SessionStartHookSpecData.kt` (PR 5)
- [x] 3а. Удалить временную копию из задачи 6, шаг 6: `git rm scripts/src/test/kotlin/io/github/nakulov/standards/plugin/MakeTempDir.kt` (`FindPytestFailure.kt` и `FindRuffOutput.kt` уже в `R/`, берут `makeTempDir` из `SessionStartHookSpecData.kt`)
- [x] 4. `scripts/repo-checks/build.gradle.kts`, блок `dependencies` — после `testImplementation(projects.core)`:
  ```kotlin
      // Спеки Python-шаблонов запускают ruff и pytest через ProcessShell.
      testImplementation(projects.adapters)
      // Аннотации конструктора ProcessShell (`@Inject`) — как у :scripts, где спеки запускали тот же ProcessShell.
      testImplementation(libs.jakarta.inject)
  ```
- [x] 5. Запустить `./gradlew :repo-checks:test --tests '*PythonTemplatesSpec*'` — `BUILD SUCCESSFUL` (нужны `uv`, сеть; нет `uv` — `не найдена команда uv` → вернуться к пользователю, «Запасной»)
- [x] 6. Запустить `./gradlew :repo-checks:check :scripts:check` — `BUILD SUCCESSFUL`
- [x] 7. Коммит — `task commit --message-file <файл>`

### Приёмка
- [x] Что даёт этот PR — проверено: `PythonTemplatesSpec` в `:repo-checks` зелёная, 10 случаев как в `:scripts`
- [x] Крайние случаи: `./gradlew :repo-checks:dependencies --configuration testRuntimeClasspath` — `:adapters` в тестовом пути; `scripts/ARCHITECTURE.md` не менялся и сверка зелёная
- [x] Полный набор тестов зелёный: `./gradlew check`

## PR 7: раздел «Доска» и сверка статусов
**Объём:** `docs/workflow.md`, `FindBoardErrors`, `FindRepoBoardErrors`, `FindBoardErrorsSpec`, `FindBoardErrorsSpecData`; ≈ 5 файлов

### Задача 8: раздел «Доска» и `FindBoardErrors`
- Изменить: `docs/workflow.md` — раздел «Доска» между «Цикл работы» и «Как начать»
- Создать: `R/FindBoardErrors.kt` — вход `findBoardErrors(workflow: String, statuses: List<String>): List<String>`
- Создать: `R/FindRepoBoardErrors.kt` — читает `docs/workflow.md` и `Status.entries`
- Создать: `R/FindBoardErrorsSpec.kt`, `R/FindBoardErrorsSpecData.kt`

- [x] 1. Падающий тест. `R/FindBoardErrorsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  const val BOARD_WORKFLOW = "## Доска\n\n| Статус | Что значит |\n|--------|------------|\n" +
      "| Backlog | задача заведена |\n| Done | PR слит |\n\n" +
      "## Дальше\n\n| Статус | Что значит |\n|--------|------------|\n| Review | не из раздела |\n"
  const val BOARD_WORKFLOW_WITHOUT_SECTION = "## Дальше\n\nТекст без раздела.\n"
  const val BOARD_WORKFLOW_ONLY_BACKLOG = "## Доска\n\n| Статус | Что значит |\n|--------|------------|\n" +
      "| Backlog | задача заведена |\n"
  const val GROOMED_UNDOCUMENTED_ERROR = "статус Groomed есть в коде, нет в разделе «Доска» docs/workflow.md"
  const val DONE_UNDOCUMENTED_ERROR = "статус Done есть в коде, нет в разделе «Доска» docs/workflow.md"
  const val BACKLOG_UNDOCUMENTED_ERROR = "статус Backlog есть в коде, нет в разделе «Доска» docs/workflow.md"
  const val DONE_UNKNOWN_ERROR = "статус Done есть в разделе «Доска» docs/workflow.md, нет в коде"
  const val BACKLOG_UNKNOWN_ERROR = "статус Backlog есть в разделе «Доска» docs/workflow.md, нет в коде"

  fun makeBacklogDoneStatuses(): List<String> {
      return listOf("Backlog", "Done")
  }

  fun makeBacklogGroomedDoneStatuses(): List<String> {
      return listOf(
          "Backlog",
          "Groomed",
          "Done",
      )
  }

  fun makeBacklogStatuses(): List<String> {
      return listOf(element = "Backlog")
  }

  fun makeDoneStatuses(): List<String> {
      return listOf(element = "Done")
  }

  fun makeGroomedUndocumentedErrors(): List<String> {
      return listOf(GROOMED_UNDOCUMENTED_ERROR)
  }

  fun makeDoneUnknownErrors(): List<String> {
      return listOf(DONE_UNKNOWN_ERROR)
  }

  fun makeAllUndocumentedErrors(): List<String> {
      return listOf(BACKLOG_UNDOCUMENTED_ERROR, DONE_UNDOCUMENTED_ERROR)
  }

  fun makeUndocumentedThenUnknownErrors(): List<String> {
      return listOf(DONE_UNDOCUMENTED_ERROR, BACKLOG_UNKNOWN_ERROR)
  }
  ```
  `R/FindBoardErrorsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FindBoardErrorsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "раздел: «${case.arg2}», статусы: ${case.arg3}" },
          case(
              arg1 = "все статусы в разделе, таблица после следующего заголовка не считается",
              arg2 = BOARD_WORKFLOW,
              arg3 = makeBacklogDoneStatuses(),
              arg4 = emptyList<String>(),
          ),
          case(
              arg1 = "статус из кода без строки в разделе",
              arg2 = BOARD_WORKFLOW,
              arg3 = makeBacklogGroomedDoneStatuses(),
              arg4 = makeGroomedUndocumentedErrors(),
          ),
          case(
              arg1 = "строка раздела без статуса в коде",
              arg2 = BOARD_WORKFLOW,
              arg3 = makeBacklogStatuses(),
              arg4 = makeDoneUnknownErrors(),
          ),
          case(
              arg1 = "раздела нет — все статусы без строки",
              arg2 = BOARD_WORKFLOW_WITHOUT_SECTION,
              arg3 = makeBacklogDoneStatuses(),
              arg4 = makeAllUndocumentedErrors(),
          ),
          case(
              arg1 = "сначала статусы без строки, потом строки без статуса",
              arg2 = BOARD_WORKFLOW_ONLY_BACKLOG,
              arg3 = makeDoneStatuses(),
              arg4 = makeUndocumentedThenUnknownErrors(),
          ),
      ) { name, workflow, statuses, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              findBoardErrors(workflow, statuses)
          }
      }

      // Вне стандарта: тест проверяет не функцию, а файлы репозитория — раздел «Доска» docs/workflow.md против
      // Status из :core: новый или переименованный статус без строки в документе иначе молча расходится с ним.
      shouldReturnTest(
          expected = emptyList<String>(),
          options = TestOptions(name = "раздел «Доска» репозитория совпадает со Status"),
      ) {
          findRepoBoardErrors()
      }
  })
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindBoardErrorsSpec*'` — падает: `Unresolved reference: findBoardErrors` — не наблюдался: файлы созданы вместе с тестом (попытка 1)
- [x] 3. Код. `R/FindBoardErrors.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  // Раздел «Доска»: от заголовка `## Доска` до следующего заголовка `## ` или конца текста; группа 1 — тело раздела.
  private const val SECTION_PATTERN = "^## Доска\\n(.*?)(?=^## |\\z)"

  // Строка таблицы `| <статус> | …`: группа 1 — первая ячейка. Разделитель `|---|` не совпадает: после `|` нет пробела.
  private const val ROW_PATTERN = "^\\| ([^|]+?) \\|"

  // Первая ячейка заголовка таблицы — не статус.
  private const val HEADER_CELL = "Статус"

  // Ошибки раздела «Доска» памятки `docs/workflow.md` против названий статусов: статус из кода без строки в разделе и
  // строка раздела без статуса в коде. Порядок: сначала статусы без строки — по списку, потом строки — по тексту.
  fun findBoardErrors(workflow: String, statuses: List<String>): List<String> {
      val options = setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL)
      val section = Regex(pattern = SECTION_PATTERN, options = options).find(input = workflow)
          ?.let { match -> match.groupValues[1] }
          .orEmpty()
      val documented = Regex(pattern = ROW_PATTERN, option = RegexOption.MULTILINE).findAll(input = section)
          .map { match -> match.groupValues[1] }
          .filterNot { cell -> cell == HEADER_CELL }
          .toList()
      val undocumented = statuses.filterNot { status -> status in documented }
          .map { status -> "статус $status есть в коде, нет в разделе «Доска» docs/workflow.md" }
      val unknown = documented.filterNot { status -> status in statuses }
          .map { status -> "статус $status есть в разделе «Доска» docs/workflow.md, нет в коде" }
      return undocumented + unknown
  }
  ```
  `R/FindRepoBoardErrors.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.standards.lifecycle.Status
  import kotlin.io.path.readText

  // Вне стандарта: функция читает файл репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
  // Ошибки раздела «Доска» `docs/workflow.md` против `Status` из :core (`Status.title` — название на доске).
  fun findRepoBoardErrors(): List<String> {
      val workflow = RepoRoot.path
          .resolve(/* other = */ "docs/workflow.md")
          .readText()
      val statuses = Status.entries
          .map { status -> status.title }
      return findBoardErrors(workflow, statuses)
  }
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindBoardErrorsSpec*'` — падает последний тест: `статус Backlog есть в коде, нет в разделе «Доска» docs/workflow.md` (раздела в документе ещё нет — ожидаемо; пять случаев `withGivens` зелёные)
- [x] 5. `docs/workflow.md` — вставить между разделами «Цикл работы» и «Как начать» (перед `## Как начать`):
  ```markdown
  ## Доска

  Статус задачи на доске проекта; переводят его команды `task`, руками двигать не нужно.

  | Статус | Что значит |
  |--------|------------|
  | Backlog | задача заведена, груминга не было — `task new` |
  | Groomed | груминг закончен, проектные решения в задаче — `task groomed` |
  | In progress | работа идёт, ветка создана — `task start` |
  | In review | PR, закрывающий задачу, переведён к ревью — `task pr --ready` |
  | Done | PR слит, ветка удалена — `task done` |
  ```
- [x] 6. Запустить `./gradlew :repo-checks:test --tests '*FindBoardErrorsSpec*' --tests '*FindWorkflowErrorsSpec*'` — `BUILD SUCCESSFUL` (спека памятки не принимает `task …` за команды скиллов)
- [x] 7. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 8. Коммит — `task commit --message-file <файл>`

### Приёмка
- [ ] Что даёт этот PR — проверено: переименование `Status.IN_REVIEW.title` ломает `FindBoardErrorsSpec` (проверить вручную и откатить)
- [ ] Крайние случаи обработаны: нет раздела, статус только в коде, строка только в документе, таблица после следующего заголовка
- [ ] Полный набор тестов зелёный: `./gradlew check`
- [ ] Документация: `docs/workflow.md` — раздел «Доска» добавлен; ссылка на команды — как в `docs/commands/*.md`

## PR 8: `:scripts` удалён
**Объём:** `modules.settings.gradle.kts`, `scripts/ARCHITECTURE.md`, `FindRepoArchitectureErrors.kt`, `FindArchitectureErrorsSpecData.kt`, `repo-checks/build.gradle.kts` (удаления не считаются); ≈ 5 файлов

### Задача 9: удалить модуль `:scripts` и бейзлайны
- Изменить: `modules.settings.gradle.kts:1-2`; `scripts/ARCHITECTURE.md` (строки таблицы `:repo-checks` и `:scripts`); `R/FindRepoArchitectureErrors.kt`; `R/FindArchitectureErrorsSpecData.kt`; `scripts/repo-checks/build.gradle.kts`
- Удалить: `scripts/build.gradle.kts`, `scripts/detekt-baseline-test.xml`, `scripts/src/` (остатки)

- [ ] 1. Падающий тест: `modules.settings.gradle.kts` — удалить две первые строки:
  ```kotlin
  // Прежний код до переноса по слоям — в папке scripts/.
  include("scripts")
  ```
  (пустая строка после них остаётся одной, перед `// Модули по слоям`)
- [ ] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `модуль :scripts есть в scripts/ARCHITECTURE.md, нет в modules.settings.gradle.kts`
- [ ] 3. `scripts/ARCHITECTURE.md`:
  - удалить строку таблицы `:scripts` (14);
  - строку `:repo-checks` (13) заменить на
    `| `:repo-checks` | спеки содержимого репозитория: банк, скиллы, шаблоны, хук сессии, шаблоны Python, доска, эта таблица | — | — |`;
  - в абзаце про порог покрытия слова про `:scripts` не встречаются — менять нечего (проверить `grep -n "scripts" scripts/ARCHITECTURE.md`: остаются только пути `scripts/…`)
- [ ] 4. `R/FindRepoArchitectureErrors.kt` — убрать чтение `scripts/build.gradle.kts` и пару `:scripts`; функция целиком:
  ```kotlin
  fun findRepoArchitectureErrors(): List<String> {
      val root = RepoRoot.path
      val scripts = root.resolve(/* other = */ "scripts")
      val builds = scripts.listDirectoryEntries()
          .filter { dir ->
              dir.resolve(/* other = */ BUILD)
                  .isRegularFile()
          }
          .associate { dir ->
              ":${dir.name}" to dir.resolve(/* other = */ BUILD)
                  .readText()
          }
      return findArchitectureErrors(
          architecture = scripts.resolve(/* other = */ "ARCHITECTURE.md")
              .readText(),
          settings = root.resolve(/* other = */ "modules.settings.gradle.kts")
              .readText(),
          builds = builds,
      )
  }
  ```
  комментарий над функцией: `// Сборка модуля: scripts/<папка>/build.gradle.kts — у :<папка>.`
- [ ] 5. `R/FindArchitectureErrorsSpecData.kt` — образцы с `:scripts` становятся образцами с `:adapters` (замены `replace_all`): `` `:scripts` | прежний код | — | — `` → `` `:adapters` | внешний мир | — | — ``; `include(\"scripts\")` → `include(\"adapters\")`; `SCRIPTS_BUILD` → `ADAPTERS_BUILD`; `":scripts" to` → `":adapters" to`
- [ ] 6. `scripts/repo-checks/build.gradle.kts` — в `fileTree("scripts")` убрать `"build.gradle.kts"`: `include("ARCHITECTURE.md", "*/build.gradle.kts")`
- [ ] 7. Удалить `scripts/build.gradle.kts`, `scripts/detekt-baseline-test.xml` и всё, что осталось в `scripts/src/` (`git rm -r scripts/src` — перед этим `git ls-files scripts/src`: только перенесённое и удалённое; остался файл — вернуться, это ошибка плана)
- [ ] 8. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 9. Запустить `./gradlew check` — `BUILD SUCCESSFUL` (все модули, без `:scripts`)
- [ ] 10. Коммит — `task commit --message-file <файл>`

### Приёмка
- [ ] Что даёт этот PR — проверено: `ls scripts` — нет `build.gradle.kts`, `src`, `detekt-baseline-*.xml`
- [ ] Крайние случаи: `grep -rn ":scripts\|projects.scripts\|include(\"scripts\")" . --include=*.kts --include=*.md --include=*.yml` — пусто (кроме истории `plans/`)
- [ ] Полный набор тестов зелёный: `./gradlew check`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам
- [ ] Документация: `scripts/ARCHITECTURE.md`, `docs/workflow.md` обновлены

## Открыто
- Порог покрытия `:scripts` 97 (`scripts/build.gradle.kts`), когда в модуле нет основного кода (после задачи 2, PR 1): упадёт ли `:scripts:check` на `koverVerify` — предполагаю, что нет (нечего считать). Упадёт — решает пользователь: порог без согласия не снижать (KT-TEST-7); варианты — удалить модуль раньше или поставить `0` — задача 2, шаг 7.

## После завершения
- Ручная проверка: `./gradlew :app:installDist`; установленный `task setup --check` в репозитории проекта — ожидаемо: отчёт сверки со стандартом, без ошибки «файл шаблона не найден».

# Модули scripts по слоям

**Цель:** разделить сборку `scripts/` на модули `:core`, `:adapters`, `:app`, `:repo-checks`, перенести точку входа `task` в `:app`, описать модули в `scripts/ARCHITECTURE.md` и сверять описание со сборкой спекой.
**Архитектура:** модули Gradle по слоям в папках `scripts/<модуль>`, пути Gradle — `:<модуль>`; граница «ядро без внешнего мира» — зависимостями сборки. Прежний модуль `:scripts` живёт до переноса кода (#166), `:app` временно зависит от него. Таблицу модулей в `ARCHITECTURE.md` сверяет с `modules.settings.gradle.kts` и `build.gradle.kts` модулей спека в `:repo-checks`.
**Стек:** Gradle (Kotlin DSL, каталог версий), Kotlin 2.4.21, KSP 2.3.14, Dagger 2.60.1, плагин `standards.kotlin` (detekt, Kover), Kotest + KotestKit 2.2.0.

---

## Ограничения
- Не трогать: код `scripts/src/` кроме `task/cli/Main.kt` (переезжает) и строки подсказки в `setup/TaskLink.kt` — перенос кода по слоям — подзадачи #162–#166.
- Не трогать: спеки `:scripts` (`BankIndexSpec`, `FindRepoWorkflowErrors` и др.) — переезжают в `:repo-checks` в #166; исключение — данные `TaskLinkSpecData.kt` и `SessionStartHookSpecData.kt` (задача 5): меняется только ожидаемая подсказка `:app:installDist`.
- Не трогать: `.claude/settings.local.json` — локальный файл пользователя.
- `:core` — только Kotlin: ни модулей, ни библиотек в `implementation`/`api`/`ksp`.
- Dagger — только в `:app`; `@Component` не заводится — его заводит #164.
- Новые модули — без файлов `detekt-baseline-*.xml`.
- Пути Gradle — `:core`, `:adapters`, `:app`, `:repo-checks` (`includeModule` в `modules.settings.gradle.kts`, папки `scripts/…`), не `:scripts:app`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: четыре новых модуля Gradle, перенос точки входа и установки `task` в `:app`, документ устройства `scripts/ARCHITECTURE.md`, строка BANK-9 оглавления банка, спека сверки документа со сборкой.
- Какую проблему решает, что даёт: граница между чистой логикой и внешним миром проверяется компилятором, а не договорённостью; устройство кода описано и не расходится со сборкой; ассистент входит в описание через оглавление банка.
- Как встраивается: подзадачи #162–#166 переносят код в готовые модули; `:app` — новая точка сборки установки и публикации.
- Критерии цели:
  - `./gradlew build` собирает `:scripts`, `:core`, `:adapters`, `:app`, `:repo-checks` — `BUILD SUCCESSFUL`;
  - `task` ставится из `:app`: `./gradlew :app:distZip` даёт архив с `bin/task`, `lib/scripts.jar`, `templates/`, `VERSION`;
  - ни одна подсказка, README и CI не вызывают `:scripts:installDist` или `:scripts:publish…`;
  - спека сверки `FindArchitectureErrorsSpec` зелёная на файлах репозитория и ловит расхождения таблицы со сборкой;
  - BANK-9 есть в `docs/README.md`, ссылка рабочая (`BankIndexSpec` зелёный).

## Контекст
- Задействованные файлы:
  - `settings.gradle.kts:30` — один `include("scripts")`;
  - `scripts/build.gradle.kts:3,5,8-69` — `application`, `maven-publish`, версия, дистрибутив с шаблонами, `installDist`, публикация; `:82-91` — исключение `MainKt` из Kover;
  - `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — точка входа; классы CLI и команд публичные, `internal` в `scripts/src/main` нет; корень установки — от jar класса `Task` (`PluginRoot.kt:8`: `lib/` → её родитель), в установке `:app` jar `:scripts` лежит там же, в `lib/`;
  - `gradle/libs.versions.toml` — каталог версий без Dagger и KSP; корневого `build.gradle.kts` и `gradle.properties` нет;
  - `.github/workflows/publish-task.yml:8-12` — пути запуска, `:35` — `:scripts:publishTaskPublicationToGitHubPackagesRepository`;
  - `README.md:58`, `hooks/session-start:17`, `scripts/src/main/.../setup/TaskLink.kt:23` — `:scripts:installDist` в подсказках; их тестовые копии — `scripts/src/test/.../setup/TaskLinkSpecData.kt:18`, `scripts/src/test/.../plugin/SessionStartHookSpecData.kt:62`;
  - `docs/README.md:9-16` — таблица «Что читать», последняя строка BANK-8;
  - `gradle-plugin/conventions/.../FindMissingSetup.kt:10` — без `coverageMinBound` сборка падает; `0` допустим; `StandardsKotlinPlugin.kt:74` — отсутствующий бейзлайн detekt пропускается.
- Паттерны:
  - спека файлов репозитория — чистая функция разбора + спека случаев + функция чтения файлов репозитория с комментарием «Вне стандарта» (`FindWorkflowErrors.kt`, `FindWorkflowErrorsSpec.kt`, `FindRepoWorkflowErrors.kt`);
  - свойство `task.repoRoot` и `inputs.files` теста — `scripts/build.gradle.kts:93-106`.
- Зависимости: проба груминга — Kotlin 2.4.21 + KSP 2.3.14 + Dagger 2.60.1 собирается; с памятью Gradle по умолчанию `compileKotlin` падает с `Metaspace`, нужны `-Xmx2g -XX:MaxMetaspaceSize=1g`.

## Структура файлов
Сборка модулей:
- Создать: `build.gradle.kts` — плагины Kotlin и KSP один раз на сборку (`apply false`)
- Создать: `gradle.properties` — память демонов Gradle и Kotlin
- Изменить: `gradle/libs.versions.toml` — версии и библиотеки Dagger, плагины KSP и `standards-kotlin`
- Изменить: `settings.gradle.kts:30` — `TYPESAFE_PROJECT_ACCESSORS`, `include("scripts")` уходит в файл модулей, `apply(from = "modules.settings.gradle.kts")`
- Создать: `modules.settings.gradle.kts` — модули `:scripts`, `:core`, `:adapters`, `:app`, `:repo-checks`: функция `includeModule(name)` ставит папку `scripts/<модуль>`
- Изменить: `scripts/build.gradle.kts:4` — плагин `standards.kotlin` через `alias`
- Создать: `scripts/core/build.gradle.kts` — модуль ядра без зависимостей, порог 100
- Создать: `scripts/adapters/build.gradle.kts` — модуль адаптеров: зависит от `:core`, `testFixtures`, порог 0

Установка `task`:
- Создать: `scripts/app/build.gradle.kts` — модуль `:app`: KSP и Dagger, установка, публикация, исключение `MainKt`
- Изменить: `scripts/build.gradle.kts:1-91` — убираются установка, публикация и исключение `MainKt`
- Переместить: `scripts/src/main/.../task/cli/Main.kt` → `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — точка входа в `:app`
- Изменить: `.github/workflows/publish-task.yml:8-12,35` — пути запуска (корневые файлы сборки, `modules.settings.gradle.kts`), задача публикации `:app`

Подсказка установки:
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskLink.kt:23` — `:app:installDist`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkSpecData.kt:18` — ожидаемая подсказка
- Изменить: `hooks/session-start:17` — `:app:installDist`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/SessionStartHookSpecData.kt:62` — ожидаемая подсказка
- Изменить: `README.md:58` — `:app:installDist`

Устройство модулей:
- Создать: `scripts/ARCHITECTURE.md` — таблица модулей и правила слоёв
- Изменить: `docs/README.md:16` — строка BANK-9
- Создать: `scripts/repo-checks/build.gradle.kts` — модуль спек содержимого репозитория: свойство `task.repoRoot`, входы теста

Сверка `ARCHITECTURE.md` со сборкой (`scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/`):
- Создать: `RepoRoot.kt` — корень репозитория из `task.repoRoot`; вход: `RepoRoot.path: Path`
- Создать: `FindArchitectureErrors.kt` — ошибки таблицы модулей против сборки; вход: `findArchitectureErrors(architecture: String, settings: String, builds: Map<String, String>): List<String>`
- Создать: `FindRepoArchitectureErrors.kt` — чтение файлов репозитория для сверки; вход: `findRepoArchitectureErrors(): List<String>`
- Создать: `FindArchitectureErrorsSpec.kt`, `FindArchitectureErrorsSpecData.kt` — случаи расхождений и сверка файлов репозитория

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — решения 1–6 #161 и пп. 1/5–5/5 журнала `groom-161.md`.
- Решения:
  - модули в `scripts/<модуль>` с путями `:<модуль>` — `projectDir` ставит функция `includeModule` в `modules.settings.gradle.kts`: груминг 2/5 («`:scripts:` → `:app:`»), ревью PR 1 — модули отдельным файлом, без повтора пары `include` + `projectDir`;
  - зависимости между модулями — `projects.<модуль>` (`TYPESAFE_PROJECT_ACCESSORS`, в Gradle 9.8.2 — превью): опечатку в имени ловит компилятор; плагин `standards.kotlin` — `alias(libs.plugins.standards.kotlin)` из каталога, запись без версии — плагин из `includeBuild("gradle-plugin")`: ревью PR 1, проверено `./gradlew build`;
  - корневой `build.gradle.kts` с `apply false` — предполагаю: без него каждый модуль грузит Kotlin Gradle Plugin своим загрузчиком классов (предупреждение «loaded multiple times»); подтверждает `./gradlew build` задачи 1;
  - `Main.kt` — в том же пакете `task.cli` в `:app`: `mainClass` установки не меняется, классы `:scripts` видны через `implementation(projects.scripts)`;
  - литералы в вызовах Java-методов в `*.kts` — с комментарием `/* имя = */` (KT-FUN-4); переносимые строки `scripts/build.gradle.kts` — как есть, без молчаливой правки;
  - сверка таблицы: модули — `include("…")` и `includeModule(name = "…")` из `modules.settings.gradle.kts`; зависимости — `projects.<имя>` (`repoChecks` → `:repo-checks`) и `libs.<имя>` в `implementation`/`api`/`ksp`; `testImplementation` не сверяется (груминг 5/5, формат);
  - сборки модулей для сверки — `scripts/build.gradle.kts` (`:scripts`) и `scripts/<папка>/build.gradle.kts` (`:<папка>`), без отдельного разбора `projectDir`: нет файла — зависимости из таблицы «нет в сборке».
- Как вписывается в систему: `task update` и CI публикуют тот же архив `task` (`groupId`, `artifactId`, имя публикации не меняются), только из `:app`.
- Обратная совместимость: не нужна — задачи Gradle вызывают README, хук и CI этого репозитория, все правятся в плане.
- Запасной: Dagger KSP перестаёт собираться — откат решения 4 к ручной сборке объектов в `:app` (без Dagger в каталоге) — переходим, если `:app:kspKotlin` падает на версиях каталога (первый запуск с исходниками — задача 4, шаг 6).
- Отклонено (груминг #161): точка входа в `:scripts` до #164 — перенос `Main.kt` никто не владел; `@Inject` в `:adapters` — второй способ подключения класса; `Path("../..")` для корня — зависит от рабочей папки; сверка только модулей проекта — правила о библиотеках остаются словами; везде порог 0 — `core` получил бы порог по замеру, а не по цели.

## Технические детали
- Структуры данных и изменения:
  - таблица модулей `ARCHITECTURE.md` — строки `| \`:<модуль>\` | <назначение> | <модули> | <библиотеки> |`; ячейки зависимостей — коды в обратных кавычках (`:core`, `libs.dagger.compiler`) или `—`;
  - `builds` — `Map<String, String>`: путь модуля Gradle (`:app`) → текст его `build.gradle.kts`.
- Параметры и форматы:
  - сообщения сверки: `модуль :x есть в modules.settings.gradle.kts, нет в scripts/ARCHITECTURE.md`; `модуль :x есть в scripts/ARCHITECTURE.md, нет в modules.settings.gradle.kts`; `:x зависит от <зависимость> в сборке, нет в scripts/ARCHITECTURE.md`; `:x зависит от <зависимость> в scripts/ARCHITECTURE.md, нет в сборке`;
  - порядок ошибок: модули без строки таблицы (по `modules.settings.gradle.kts`), строки таблицы без модуля (по таблице), затем зависимости модулей по `modules.settings.gradle.kts`: сначала из сборки, потом из таблицы.
- Поток обработки: Gradle-задача `:repo-checks:test` → `RepoRoot.path` из `task.repoRoot` → `findRepoArchitectureErrors()` читает `scripts/ARCHITECTURE.md`, `modules.settings.gradle.kts`, сборки модулей → `findArchitectureErrors(…)` → пустой список.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: пустые модули слоёв собираются
  - [x] Задача 1: Каталог и корневая сборка знают KSP и Dagger
  - [x] Задача 2: Модули `:core` и `:adapters` собираются
  - [x] Задача 3: Модуль `:app` собирается с KSP
  - [x] Приёмка
- PR 2: task ставится из модуля app
  - [x] Задача 4: Установка и публикация `task` — из `:app`
  - [x] Задача 5: Подсказки установки называют `:app:installDist`
  - [x] Задача 6: README и CI вызывают задачи `:app`
  - [x] Приёмка
- PR 3: устройство модулей описано и сверяется
  - [x] Задача 7: Модуль `:repo-checks` собирается
  - [x] Задача 8: Функция сверки таблицы модулей со сборкой
  - [x] Задача 9: `ARCHITECTURE.md` сверяется с файлами репозитория
  - [ ] Задача 10: Строка BANK-9 в оглавлении банка
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Ручная установка `task` из `:app` и запуск в клоне.
- Обновление задачи #161 на GitHub: критерии готовности.

## PR 1: пустые модули слоёв собираются
**Объём:** `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `.github/workflows/publish-task.yml`, `settings.gradle.kts`, `modules.settings.gradle.kts`, `scripts/build.gradle.kts`, `scripts/core/build.gradle.kts`, `scripts/adapters/build.gradle.kts`, `scripts/app/build.gradle.kts` — модули и библиотеки сборки; ≈ 10 файлов

### Задача 1: Каталог и корневая сборка знают KSP и Dagger
- Изменить: `gradle/libs.versions.toml` — версии `dagger`, `ksp`; библиотеки `dagger`, `dagger-compiler`; плагин `ksp`
- Создать: `build.gradle.kts` — плагины Kotlin и KSP один раз на сборку
- Создать: `gradle.properties` — память демонов
- Изменить: `.github/workflows/publish-task.yml:8-12` — корневые файлы сборки запускают публикацию

Тест: не применим — конфигурация сборки без логики; проверка — сборка `:scripts` на новой корневой сборке.

- [x] 1. `gradle/libs.versions.toml` — в `[versions]` после `mockk = "1.14.9"`:
  ```toml
  dagger = "2.60.1"
  ksp = "2.3.14"
  ```
  в `[libraries]` после `detekt-gradle-plugin`:
  ```toml
  dagger = { module = "com.google.dagger:dagger", version.ref = "dagger" }
  dagger-compiler = { module = "com.google.dagger:dagger-compiler", version.ref = "dagger" }
  ```
  в `[plugins]` после `kotlin-jvm`:
  ```toml
  ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
  standards-kotlin = { id = "standards.kotlin" }
  ```
  (`standards-kotlin` — правка по ревью PR 1: без версии, плагин из `includeBuild("gradle-plugin")`; `scripts/build.gradle.kts:4` — `alias(libs.plugins.standards.kotlin)` вместо `id("standards.kotlin")`)
- [x] 2. Создать `build.gradle.kts`:
  ```kotlin
  // Плагины модулей — один раз на сборку: без apply false каждый модуль грузит Kotlin Gradle Plugin своим загрузчиком
  // классов, и модули видят разные копии плагина.
  plugins {
      alias(libs.plugins.kotlin.jvm) apply false
      alias(libs.plugins.ksp) apply false
  }
  ```
- [x] 3. Создать `gradle.properties`:
  ```properties
  # Память демонов: с памятью по умолчанию compileKotlin модуля с KSP падает с Metaspace (проба Dagger KSP на Kotlin 2.4.21).
  org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g
  kotlin.daemon.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g
  ```
- [x] 4. `.github/workflows/publish-task.yml` — в `paths` после `- settings.gradle.kts`:
  ```yaml
        - build.gradle.kts
        - gradle.properties
  ```
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`; в выводе нет «Kotlin Gradle plugin was loaded multiple times»
- [x] 6. Коммит — каталог, корневая сборка, память, пути CI

### Задача 2: Модули `:core` и `:adapters` собираются
- Изменить: `settings.gradle.kts:30` — `TYPESAFE_PROJECT_ACCESSORS`, модули из `modules.settings.gradle.kts`
- Создать: `modules.settings.gradle.kts` — `:scripts`, `:core`, `:adapters`; `:core`, `:adapters` в `scripts/core`, `scripts/adapters`
- Изменить: `.github/workflows/publish-task.yml:8-14` — `modules.settings.gradle.kts` в путях запуска
- Создать: `scripts/core/build.gradle.kts` — ядро: только Kotlin, порог 100
- Создать: `scripts/adapters/build.gradle.kts` — адаптеры: зависят от `:core`, `testFixtures`, порог 0

Тест: не применим — модули без кода; проверка — `check` модулей (detekt, Kover).

- [x] 1. `settings.gradle.kts` — перед `rootProject.name`:
  ```kotlin
  // Ссылки на модули без строк: projects.core вместо project(":core"); опечатку ловит компилятор.
  enableFeaturePreview(/* name = */ "TYPESAFE_PROJECT_ACCESSORS")
  ```
  строку `include("scripts")` заменить на:
  ```kotlin
  // Модули сборки — отдельным файлом: его же читает сверка scripts/ARCHITECTURE.md.
  apply(from = "modules.settings.gradle.kts")
  ```
  создать `modules.settings.gradle.kts`:
  ```kotlin
  // Прежний код до переноса по слоям — в папке scripts/.
  include("scripts")

  // Модули по слоям — в папках scripts/<модуль>, пути Gradle — :<модуль>.
  fun includeModule(name: String) {
      include(name)
      project(/* path = */ ":$name").projectDir = rootDir.resolve(relative = "scripts/$name")
  }

  includeModule(name = "core")
  includeModule(name = "adapters")
  ```
  `.github/workflows/publish-task.yml` — в `paths` после `- settings.gradle.kts`:
  ```yaml
        - modules.settings.gradle.kts
  ```
- [x] 2. Создать `scripts/core/build.gradle.kts`:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      alias(libs.plugins.standards.kotlin)
  }

  // Ядро — чистая логика без внешнего мира: цель покрытия — всё (KT-TEST-7), порог не снижается.
  standards {
      coverageMinBound = 100
  }
  ```
- [x] 3. Создать `scripts/adapters/build.gradle.kts`:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      `java-test-fixtures`
      alias(libs.plugins.standards.kotlin)
  }

  dependencies {
      implementation(projects.core)
  }

  // Порог — 0: модуль пуст; замер ставит подзадача, которая заполняет модуль (KT-TEST-7).
  standards {
      coverageMinBound = 0
  }
  ```
- [x] 4. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`; падение `coverageMinBound` — блок `standards` не подхватился
- [x] 5. Проверить, что бейзлайнов нет: `ls scripts/core scripts/adapters` — только `build.gradle.kts` (и `build/`)
- [x] 6. Коммит — `settings.gradle.kts`, `modules.settings.gradle.kts`, пути CI и сборки двух модулей

### Задача 3: Модуль `:app` собирается с KSP
- Изменить: `modules.settings.gradle.kts` — `:app` в `scripts/app`
- Создать: `scripts/app/build.gradle.kts` — KSP и Dagger, зависимости от `:core` и `:adapters`, порог 0

Тест: не применим — модуль без кода; проверка — `check` модуля, KSP выполняется.

- [x] 1. `modules.settings.gradle.kts` — после `includeModule(name = "adapters")`:
  ```kotlin
  includeModule(name = "app")
  ```
- [x] 2. Создать `scripts/app/build.gradle.kts`:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      alias(libs.plugins.ksp)
      alias(libs.plugins.standards.kotlin)
  }

  // Dagger — только здесь: классы :core и :adapters без аннотаций, сюда они подключаются через @Provides.
  dependencies {
      implementation(projects.core)
      implementation(projects.adapters)
      implementation(libs.dagger)
      ksp(libs.dagger.compiler)
  }

  // Порог — 0: модуль пуст; замер ставит подзадача, которая переносит команды (KT-TEST-7).
  standards {
      coverageMinBound = 0
  }
  ```
- [x] 3. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`; `:app:kspKotlin` — `NO-SOURCE`: исходников в модуле нет, первый настоящий запуск KSP — задача 4
- [x] 4. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 5. Коммит — `modules.settings.gradle.kts` и сборка `:app`

### Приёмка
- [x] Пустые модули слоёв собираются: `./gradlew build` — `BUILD SUCCESSFUL`
- [x] Крайние случаи: в новых модулях нет `detekt-baseline-*.xml`; `:core` без зависимостей
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: task ставится из модуля app
**Объём:** `scripts/app/build.gradle.kts`, `scripts/build.gradle.kts`, `Main.kt` → `scripts/app/…`, `.github/workflows/publish-task.yml`, `README.md`, `hooks/session-start`, `TaskLink.kt`, `TaskLinkSpecData.kt`, `SessionStartHookSpecData.kt` — установка и публикация из `:app`; ≈ 9 файлов

### Задача 4: Установка и публикация `task` — из `:app`
- Изменить: `scripts/app/build.gradle.kts` — `application`, версия, файл `VERSION`, дистрибутив с шаблонами, `installDist`, публикация, зависимость от `:scripts`, исключение `MainKt`
- Изменить: `scripts/build.gradle.kts:1-91` — убрать `application`, `maven-publish`, строки 8–69 и блок `kover`
- Переместить: `scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` → `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt` — содержимое без изменений

Тест: не применим — перенос конфигурации сборки и файла без правки кода; проверка — состав архива установки и `check` обоих модулей.

- [x] 1. Переместить файл: `git mv scripts/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt scripts/app/src/main/kotlin/io/github/nakulov/standards/task/cli/Main.kt`
- [x] 2. Запустить `./gradlew :app:compileKotlin` — падает: `Unresolved reference` на импортах `io.github.nakulov.standards.setup…` и `…task.command…` (`:app` ещё не видит `:scripts`)
- [x] 3. `scripts/app/build.gradle.kts` — целиком:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      alias(libs.plugins.ksp)
      application
      alias(libs.plugins.standards.kotlin)
      `maven-publish`
  }

  // Номер версии установки: CI передаёт номер выпуска (-Ptask.version=1.0.<номер запуска>); локальная сборка — 1.0.0,
  // младше любого выпуска: task update ставит поверх неё опубликованную версию.
  version = providers.gradleProperty(/* propertyName = */ "task.version")
      .getOrElse(/* defaultValue = */ "1.0.0")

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

  // Dagger — только здесь: классы :core и :adapters без аннотаций, сюда они подключаются через @Provides.
  dependencies {
      implementation(projects.core)
      implementation(projects.adapters)
      // Прежний код до переноса по слоям: команды и setup, которые собирает Main.kt.
      implementation(projects.scripts)
      implementation(libs.dagger)
      ksp(libs.dagger.compiler)
  }

  // Порог — 0: в модуле только точка входа, она исключена ниже; замер ставит подзадача, которая переносит команды
  // (KT-TEST-7).
  standards {
      coverageMinBound = 0
  }

  // Точки входа: exitProcess завершает JVM, в тестах их не вызвать (KT-TEST-7); проверяются запуском установленного task.
  kover {
      reports {
          filters {
              excludes {
                  classes("io.github.nakulov.standards.task.cli.MainKt")
              }
          }
      }
  }
  ```
- [x] 4. `scripts/build.gradle.kts` — целиком:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      alias(libs.plugins.standards.kotlin)
  }

  dependencies {
      testImplementation(libs.jimfs)
      testImplementation(libs.kotestkit)
      testImplementation(libs.mockk)
  }

  // Порог покрытия — замер scripts/ с округлением вниз (KT-TEST-7); поднимает #107, не снижаем.
  standards {
      coverageMinBound = 97
  }

  tasks.test {
      useJUnitPlatform()
      systemProperty("task.repoRoot", rootProject.projectDir.absolutePath)
      systemProperty("task.prTemplate", rootProject.file("templates/github/pull_request_template.md").absolutePath)
      systemProperty("task.cache", layout.buildDirectory.dir("test-cache").get().asFile.absolutePath)
      // Спеки читают эти файлы через task.repoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
      inputs.files(
          rootProject.files(
              "skills", "agents", "rules", "docs", "templates", ".github",
              "hooks/session-start",
          ),
      )
          .withPropertyName(/* propertyName = */ "repoFiles")
  }
  ```
- [x] 5. Запустить `./gradlew :app:distZip` и `unzip -l scripts/app/build/distributions/task-1.0.0.zip` — в списке `task-1.0.0/bin/task`, `task-1.0.0/lib/scripts.jar`, `task-1.0.0/templates/github/labels.yml`, `task-1.0.0/VERSION`
- [x] 6. Запустить `./gradlew :scripts:check :app:check` — `BUILD SUCCESSFUL`; порог `:scripts` 97 держится: `MainKt` и раньше был исключён. Здесь KSP с Dagger впервые обрабатывает исходники: в выводе `:app:kspKotlin` выполнена (не `NO-SOURCE`). Падение `Metaspace` — `gradle.properties` перекрыт `org.gradle.jvmargs` из `~/.gradle/gradle.properties` (⚠️, к пользователю); падение `:app:kspKotlin` на версиях каталога — условие запасного варианта (⚠️, к пользователю)
- [x] 7. Коммит — сборки `:app`, `:scripts` и перенос `Main.kt`

### Задача 5: Подсказки установки называют `:app:installDist`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/TaskLinkSpecData.kt:18` — ожидаемая подсказка
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/plugin/SessionStartHookSpecData.kt:62` — ожидаемая подсказка хука
- Изменить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/TaskLink.kt:23` — подсказка `task setup`
- Изменить: `hooks/session-start:17` — подсказка хука сессии

- [x] 1. Падающий тест — ожидаемые подсказки с `:app:installDist`:
  `TaskLinkSpecData.kt:18`:
  ```kotlin
  const val NOT_INSTALLED_TEXT = "task не установлен — в клоне стандарта: ./gradlew :app:installDist"
  ```
  `SessionStartHookSpecData.kt:62`:
  ```kotlin
      val hint = "`task` не установлен — ./gradlew -p ${plugin.path} :app:installDist, затем " +
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*TaskLinkSpec*' --tests '*SessionStartHookSpec*'` — падает: случаи «task не установлен» — ожидается `:app:installDist`, получено `:scripts:installDist`
- [x] 3. Минимальный код:
  `TaskLink.kt:23`:
  ```kotlin
  private const val NOT_INSTALLED = "task не установлен — в клоне стандарта: ./gradlew :app:installDist"
  ```
  `hooks/session-start:17`:
  ```sh
    echo "\`task\` не установлен — ./gradlew -p $root :app:installDist, затем ~/.local/share/engineering-standards/task/bin/task setup"
  ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*TaskLinkSpec*' --tests '*SessionStartHookSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :scripts:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — данные спек, `TaskLink.kt`, хук

### Задача 6: README и CI вызывают задачи `:app`
- Изменить: `README.md:58` — первая установка
- Изменить: `.github/workflows/publish-task.yml:35` — задача публикации

Тест: не применим — текст и конфигурация CI; проверка — поиск старых путей задач.

- [x] 1. `README.md:58`:
  ```
      ./gradlew :app:installDist
  ```
- [x] 2. `.github/workflows/publish-task.yml:35`:
  ```yaml
            ./gradlew :app:publishTaskPublicationToGitHubPackagesRepository
  ```
- [x] 3. Запустить `./gradlew :app:tasks --all` — в выводе `publishTaskPublicationToGitHubPackagesRepository`, `installDist`
- [x] 4. Поиск Grep по репозиторию (без `.git`, `build`, `plans`, `.claude`) шаблона `:scripts:(installDist|publish)` — совпадений нет
- [x] 5. Коммит — README и CI

### Приёмка
- [x] `task` ставится из `:app`: архив `:app:distZip` содержит `bin/task`, `lib/scripts.jar`, `templates/`, `VERSION`
- [x] Крайние случаи: корень установки — `findPluginRoot` от jar класса `Task` в `lib/` установки (`unzip -l` — `lib/scripts.jar`)
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: устройство модулей описано и сверяется
**Объём:** `modules.settings.gradle.kts`, `scripts/repo-checks/build.gradle.kts`, `RepoRoot.kt`, `FindArchitectureErrors.kt`, `FindArchitectureErrorsSpec.kt`, `FindArchitectureErrorsSpecData.kt`, `FindRepoArchitectureErrors.kt`, `scripts/ARCHITECTURE.md`, `docs/README.md` — описание модулей и его сверка; ≈ 9 файлов

### Задача 7: Модуль `:repo-checks` собирается
- Изменить: `modules.settings.gradle.kts` — `:repo-checks` в `scripts/repo-checks`
- Создать: `scripts/repo-checks/build.gradle.kts` — тесты KotestKit, свойство `task.repoRoot`, входы теста, порог 0

Тест: не применим — модуль без кода; проверка — `check` модуля.

- [x] 1. `modules.settings.gradle.kts` — после `includeModule(name = "app")`:
  ```kotlin
  includeModule(name = "repo-checks")
  ```
- [x] 2. Создать `scripts/repo-checks/build.gradle.kts`:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      alias(libs.plugins.standards.kotlin)
  }

  dependencies {
      testImplementation(libs.kotestkit)
  }

  // Порог — 0: рабочего кода нет, в модуле только спеки содержимого репозитория.
  standards {
      coverageMinBound = 0
  }

  tasks.test {
      useJUnitPlatform()
      // Корень репозитория для спек: читает его только RepoRoot.
      systemProperty(/* name = */ "task.repoRoot", rootProject.projectDir.absolutePath)
      // Спеки читают эти файлы через task.repoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
      inputs.files(
          rootProject.file(/* path = */ "modules.settings.gradle.kts"),
          rootProject.fileTree(/* baseDir = */ "scripts") {
              include("ARCHITECTURE.md", "build.gradle.kts", "*/build.gradle.kts")
          },
      )
          .withPropertyName(/* propertyName = */ "repoFiles")
  }
  ```
- [x] 3. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 4. Коммит — `modules.settings.gradle.kts` и сборка `:repo-checks`

### Задача 8: Функция сверки таблицы модулей со сборкой
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindArchitectureErrors.kt` — ошибки таблицы против сборки
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindArchitectureErrorsSpec.kt` — случаи расхождений
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindArchitectureErrorsSpecData.kt` — таблицы, `settings`, сборки, ожидаемые ошибки

- [x] 1. Падающий тест.
  `FindArchitectureErrorsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  const val MODULE_TABLE = "| Модуль | Назначение | Модули | Библиотеки |\n" +
      "|--------|------------|--------|------------|\n" +
      "| `:scripts` | прежний код | — | — |\n" +
      "| `:core` | ядро | — | — |\n" +
      "| `:app` | команды | `:core` | `libs.dagger`, `libs.dagger.compiler` |\n"
  const val MODULE_TABLE_WITHOUT_CORE = "| Модуль | Назначение | Модули | Библиотеки |\n" +
      "|--------|------------|--------|------------|\n" +
      "| `:scripts` | прежний код | — | — |\n" +
      "| `:app` | команды | `:core` | `libs.dagger`, `libs.dagger.compiler` |\n"
  const val SETTINGS = "include(\"scripts\")\nincludeModule(name = \"core\")\nincludeModule(name = \"app\")\n"
  const val SETTINGS_WITHOUT_APP = "include(\"scripts\")\nincludeModule(name = \"core\")\n"
  const val SCRIPTS_BUILD = "plugins {\n    alias(libs.plugins.standards.kotlin)\n}\n"
  const val CORE_BUILD = "dependencies {\n    testImplementation(libs.kotestkit)\n}\n"
  const val APP_BUILD = "dependencies {\n" +
      "    implementation(projects.core)\n" +
      "    implementation(libs.dagger)\n" +
      "    ksp(libs.dagger.compiler)\n" +
      "}\n"
  const val APP_BUILD_WITH_REPO_CHECKS = "dependencies {\n" +
      "    implementation(projects.core)\n" +
      "    implementation(projects.repoChecks)\n" +
      "    implementation(libs.dagger)\n" +
      "    ksp(libs.dagger.compiler)\n" +
      "}\n"
  const val APP_BUILD_WITHOUT_DAGGER_COMPILER = "dependencies {\n" +
      "    implementation(projects.core)\n" +
      "    implementation(libs.dagger)\n" +
      "}\n"
  const val CORE_WITHOUT_ROW_ERROR = "модуль :core есть в modules.settings.gradle.kts, нет в scripts/ARCHITECTURE.md"
  const val APP_WITHOUT_INCLUDE_ERROR = "модуль :app есть в scripts/ARCHITECTURE.md, нет в modules.settings.gradle.kts"
  const val UNDOCUMENTED_REPO_CHECKS_ERROR = ":app зависит от :repo-checks в сборке, нет в scripts/ARCHITECTURE.md"
  const val UNBUILT_CORE_ERROR = ":app зависит от :core в scripts/ARCHITECTURE.md, нет в сборке"
  const val UNBUILT_DAGGER_ERROR = ":app зависит от libs.dagger в scripts/ARCHITECTURE.md, нет в сборке"
  const val UNBUILT_DAGGER_COMPILER_ERROR = ":app зависит от libs.dagger.compiler в scripts/ARCHITECTURE.md, " +
      "нет в сборке"

  fun makeBuilds(): Map<String, String> {
      return mapOf(
          ":scripts" to SCRIPTS_BUILD,
          ":core" to CORE_BUILD,
          ":app" to APP_BUILD,
      )
  }

  fun makeBuildsWithRepoChecks(): Map<String, String> {
      return mapOf(
          ":scripts" to SCRIPTS_BUILD,
          ":core" to CORE_BUILD,
          ":app" to APP_BUILD_WITH_REPO_CHECKS,
      )
  }

  fun makeBuildsWithoutDaggerCompiler(): Map<String, String> {
      return mapOf(
          ":scripts" to SCRIPTS_BUILD,
          ":core" to CORE_BUILD,
          ":app" to APP_BUILD_WITHOUT_DAGGER_COMPILER,
      )
  }

  fun makeBuildsWithoutApp(): Map<String, String> {
      return mapOf(":scripts" to SCRIPTS_BUILD, ":core" to CORE_BUILD)
  }

  fun makeCoreWithoutRowErrors(): List<String> {
      return listOf(CORE_WITHOUT_ROW_ERROR)
  }

  fun makeAppWithoutIncludeErrors(): List<String> {
      return listOf(APP_WITHOUT_INCLUDE_ERROR)
  }

  fun makeUndocumentedRepoChecksErrors(): List<String> {
      return listOf(UNDOCUMENTED_REPO_CHECKS_ERROR)
  }

  fun makeUnbuiltDaggerCompilerErrors(): List<String> {
      return listOf(UNBUILT_DAGGER_COMPILER_ERROR)
  }

  fun makeAppWithoutBuildErrors(): List<String> {
      return listOf(
          UNBUILT_CORE_ERROR,
          UNBUILT_DAGGER_ERROR,
          UNBUILT_DAGGER_COMPILER_ERROR,
      )
  }

  fun makeModuleErrors(): List<String> {
      return listOf(CORE_WITHOUT_ROW_ERROR, APP_WITHOUT_INCLUDE_ERROR)
  }
  ```
  `FindArchitectureErrorsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FindArchitectureErrorsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "сборки: ${case.arg4.keys}" },
          case(
              arg1 = "таблица совпадает со сборкой, testImplementation не сверяется",
              arg2 = MODULE_TABLE,
              arg3 = SETTINGS,
              arg4 = makeBuilds(),
              arg5 = emptyList<String>(),
          ),
          case(
              arg1 = "модуль сборки без строки таблицы",
              arg2 = MODULE_TABLE_WITHOUT_CORE,
              arg3 = SETTINGS,
              arg4 = makeBuilds(),
              arg5 = makeCoreWithoutRowErrors(),
          ),
          case(
              arg1 = "строка таблицы без модуля сборки",
              arg2 = MODULE_TABLE,
              arg3 = SETTINGS_WITHOUT_APP,
              arg4 = makeBuilds(),
              arg5 = makeAppWithoutIncludeErrors(),
          ),
          case(
              arg1 = "зависимость сборки без таблицы, projects.repoChecks — модуль :repo-checks",
              arg2 = MODULE_TABLE,
              arg3 = SETTINGS,
              arg4 = makeBuildsWithRepoChecks(),
              arg5 = makeUndocumentedRepoChecksErrors(),
          ),
          case(
              arg1 = "библиотека ksp из таблицы без сборки",
              arg2 = MODULE_TABLE,
              arg3 = SETTINGS,
              arg4 = makeBuildsWithoutDaggerCompiler(),
              arg5 = makeUnbuiltDaggerCompilerErrors(),
          ),
          case(
              arg1 = "нет файла сборки модуля — все зависимости таблицы без сборки",
              arg2 = MODULE_TABLE,
              arg3 = SETTINGS,
              arg4 = makeBuildsWithoutApp(),
              arg5 = makeAppWithoutBuildErrors(),
          ),
          case(
              arg1 = "модуль без строки и строка без модуля — сначала по settings",
              arg2 = MODULE_TABLE_WITHOUT_CORE,
              arg3 = SETTINGS_WITHOUT_APP,
              arg4 = makeBuilds(),
              arg5 = makeModuleErrors(),
          ),
      ) { name, architecture, settings, builds, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              findArchitectureErrors(
                  architecture = architecture,
                  settings = settings,
                  builds = builds,
              )
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `Unresolved reference 'findArchitectureErrors'`
- [x] 3. Минимальный код — `FindArchitectureErrors.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  private const val ARCHITECTURE = "scripts/ARCHITECTURE.md"
  private const val SETTINGS_FILE = "modules.settings.gradle.kts"

  // Строка таблицы модулей `| `:модуль` | назначение | модули | библиотеки |`: группа 1 — имя модуля, 2 и 3 — ячейки
  // зависимостей.
  private const val ROW_PATTERN = "^\\| `:([a-z-]+)` \\|[^|]*\\|([^|]*)\\|([^|]*)\\|$"

  // Код в обратных кавычках ячейки: группа 1 — `:модуль` или `libs.<имя>`.
  private const val CODE_PATTERN = "`([^`]+)`"

  // include("модуль") или includeModule(name = "модуль") в modules.settings.gradle.kts: группа 1 — имя модуля.
  // include(name) в теле includeModule — без кавычек и не совпадает.
  private const val INCLUDE_PATTERN = "include(?:Module)?\\((?:name = )?\"([a-z-]+)\"\\)"

  // Зависимость implementation, api или ksp: группа 1 — имя модуля из projects.<имя>, группа 2 — `libs.<имя>`.
  // testImplementation — другое слово (заглавная I) и не совпадает.
  private const val DEPENDENCY_PATTERN =
      "\\b(?:implementation|api|ksp)\\((?:projects\\.([a-zA-Z]+)|(libs\\.[a-z.]+))\\)"

  // Заглавная буква в имени модуля из projects.<имя>: Gradle пишет repo-checks как repoChecks.
  private const val CAPITAL_PATTERN = "[A-Z]"

  // Ошибки таблицы модулей scripts/ARCHITECTURE.md против сборки: модуль только в modules.settings.gradle.kts или
  // только в таблице; зависимость модуля только в его build.gradle.kts ([builds]: путь модуля → текст сборки) или
  // только в таблице. Порядок: модули без строки — по modules.settings.gradle.kts, строки без модуля — по таблице,
  // затем зависимости модулей по modules.settings.gradle.kts — сначала из сборки, потом из таблицы.
  fun findArchitectureErrors(
      architecture: String,
      settings: String,
      builds: Map<String, String>,
  ): List<String> {
      val table = parseModuleTable(architecture)
      val modules = Regex(pattern = INCLUDE_PATTERN).findAll(input = settings)
          .map { match -> ":${match.groupValues[1]}" }
          .toList()
      val modulesWithoutRow = modules.filterNot { module -> module in table }
          .map { module -> "модуль $module есть в $SETTINGS_FILE, нет в $ARCHITECTURE" }
      val rowsWithoutModule = table.keys
          .filterNot { module -> module in modules }
          .map { module -> "модуль $module есть в $ARCHITECTURE, нет в $SETTINGS_FILE" }
      val dependencyErrors = modules.filter { module -> module in table }
          .flatMap { module ->
              findDependencyErrors(
                  module = module,
                  documented = table.getValue(module),
                  build = builds[module].orEmpty(),
              )
          }
      return modulesWithoutRow + rowsWithoutModule + dependencyErrors
  }

  // Таблица модулей: путь модуля → коды ячеек «Модули» и «Библиотеки».
  private fun parseModuleTable(architecture: String): Map<String, List<String>> {
      return Regex(pattern = ROW_PATTERN, option = RegexOption.MULTILINE).findAll(input = architecture)
          .associate { match ->
              val (name, modulesCell, librariesCell) = match.destructured
              ":$name" to findCodes(modulesCell + librariesCell)
          }
  }

  private fun findCodes(cells: String): List<String> {
      return Regex(pattern = CODE_PATTERN).findAll(input = cells)
          .map { match -> match.groupValues[1] }
          .toList()
  }

  private fun findDependencyErrors(
      module: String,
      documented: List<String>,
      build: String,
  ): List<String> {
      val built = Regex(pattern = DEPENDENCY_PATTERN).findAll(input = build)
          .map { match ->
              val accessor = match.groupValues[1]
              if (accessor.isEmpty()) {
                  match.groupValues[2]
              } else {
                  toModulePath(accessor)
              }
          }
          .distinct()
          .toList()
      val undocumented = built.filterNot { dependency -> dependency in documented }
          .map { dependency -> "$module зависит от $dependency в сборке, нет в $ARCHITECTURE" }
      val unbuilt = documented.filterNot { dependency -> dependency in built }
          .map { dependency -> "$module зависит от $dependency в $ARCHITECTURE, нет в сборке" }
      return undocumented + unbuilt
  }

  // Путь модуля из имени в projects.<имя>: repoChecks → :repo-checks (KT-NAME-1).
  private fun toModulePath(accessor: String): String {
      val name = Regex(pattern = CAPITAL_PATTERN).replace(input = accessor) { capital ->
          "-${capital.value.lowercase()}"
      }
      return ":$name"
  }
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`, 7 случаев
- [x] 5. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — функция сверки, спека, данные

### Задача 9: `ARCHITECTURE.md` сверяется с файлами репозитория
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/RepoRoot.kt` — корень репозитория
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindRepoArchitectureErrors.kt` — чтение файлов для сверки
- Изменить: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindArchitectureErrorsSpec.kt` — случай файлов репозитория
- Создать: `scripts/ARCHITECTURE.md` — таблица модулей и правила слоёв

- [x] 1. Падающий тест — в `FindArchitectureErrorsSpec.kt` после `withGivens(…) { … }`:
  ```kotlin

      // Вне стандарта: тест проверяет не функцию, а файлы репозитория — scripts/ARCHITECTURE.md против
      // modules.settings.gradle.kts и build.gradle.kts модулей: новый модуль или зависимость без строки иначе молча
      // расходятся с документом.
      shouldReturnTest(
          emptyList<String>(),
          options = TestOptions(name = "таблица модулей репозитория совпадает со сборкой"),
      ) {
          findRepoArchitectureErrors()
      }
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `Unresolved reference 'findRepoArchitectureErrors'`
- [x] 3. Код чтения.
  `RepoRoot.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import java.nio.file.Path
  import kotlin.io.path.Path

  // Вне стандарта: корень репозитория — из свойства теста task.repoRoot (scripts/repo-checks/build.gradle.kts);
  // единственное место модуля с System, спеки читают файлы от него через Path.
  object RepoRoot {

      val path: Path = Path(System.getProperty(/* key = */ "task.repoRoot"))
  }
  ```
  `FindRepoArchitectureErrors.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import kotlin.io.path.isRegularFile
  import kotlin.io.path.listDirectoryEntries
  import kotlin.io.path.name
  import kotlin.io.path.readText

  private const val BUILD = "build.gradle.kts"

  // Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
  // Сборка модуля: scripts/build.gradle.kts — у :scripts, scripts/<папка>/build.gradle.kts — у :<папка>.
  fun findRepoArchitectureErrors(): List<String> {
      val root = RepoRoot.path
      val scripts = root.resolve(/* other = */ "scripts")
      val nested = scripts.listDirectoryEntries()
          .filter { dir ->
              dir.resolve(/* other = */ BUILD)
                  .isRegularFile()
          }
          .associate { dir ->
              ":${dir.name}" to dir.resolve(/* other = */ BUILD)
                  .readText()
          }
      val scriptsBuild = scripts.resolve(/* other = */ BUILD)
          .readText()
      return findArchitectureErrors(
          architecture = scripts.resolve(/* other = */ "ARCHITECTURE.md")
              .readText(),
          settings = root.resolve(/* other = */ "modules.settings.gradle.kts")
              .readText(),
          builds = nested + (":scripts" to scriptsBuild),
      )
  }
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: `NoSuchFileException: …/scripts/ARCHITECTURE.md`
- [x] 5. Создать `scripts/ARCHITECTURE.md`:
  ```markdown
  # Устройство scripts/

  Код программы `task` — модули Gradle по слоям, каждый в папке `scripts/<модуль>`, путь Gradle — `:<модуль>`. Граница
  слоёв держится сборкой: модуль видит только то, от чего зависит в своём `build.gradle.kts`.

  ## Модули

  | Модуль | Назначение | Модули | Библиотеки |
  |--------|------------|--------|------------|
  | `:core` | чистое ядро: решения команд, setup, правил, цикла задачи и действий — пакеты `task/`, `setup/`, `rules/`, `lifecycle/`, `action/` | — | — |
  | `:adapters` | внешний мир: файлы, процессы, git, GitHub, доска, исполнитель, сбор фактов; тестовые реализации — в `testFixtures` | `:core` | — |
  | `:app` | команды, точка входа `task` с подкомандой `setup`, сборка объектов; установка и публикация архива | `:core`, `:adapters`, `:scripts` | `libs.dagger`, `libs.dagger.compiler` |
  | `:repo-checks` | спеки содержимого репозитория: банк, скиллы, эта таблица | — | — |
  | `:scripts` | прежний код до переноса по слоям; уходит, когда код перенесён | — | — |

  «Модули» и «Библиотеки» — зависимости `implementation`, `api` и `ksp` из `build.gradle.kts` модуля; тестовые
  (`testImplementation`) не пишутся. Таблицу сверяет со сборкой `FindArchitectureErrorsSpec` (`:repo-checks`): модуль
  или зависимость без строки роняют `./gradlew build` — новая зависимость пишется сюда в том же PR.

  ## Правила

  - `:core` — только Kotlin: ни модулей, ни библиотек. Ядро не читает диск, не запускает процессы и не знает git —
    это интерфейсы, их реализует `:adapters`.
  - `:adapters` зависит только от `:core`.
  - Dagger — только в `:app`: классы `:core` и `:adapters` без аннотаций, в `:app` они подключаются `@Provides`,
    команды — `@Provides @IntoSet`.
  - Новый модуль — без файла бейзлайна detekt: долг не переезжает в новый код.
  - Порог покрытия (KT-TEST-7): `:core` — 100; `:adapters`, `:app` — замер после переноса кода; `:repo-checks` — 0,
    рабочего кода нет.
  ```
- [x] 6. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`, 8 случаев; падение со списком ошибок — таблица расходится со сборкой: исправить таблицу, не спеку
- [x] 7. Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 8. Коммит — `RepoRoot.kt`, чтение файлов, случай спеки, `ARCHITECTURE.md`

### Задача 10: Строка BANK-9 в оглавлении банка
- Изменить: `docs/README.md:16` — строка BANK-9 после BANK-8

Тест: проверка формата — `BankIndexSpec` (`:scripts`) ловит битую ссылку оглавления.

- [ ] 1. `docs/README.md` — после строки BANK-8:
  ```markdown
  | BANK-9 | пишешь или правишь код в `scripts/` — в плане или в файлах | [../scripts/ARCHITECTURE.md](../scripts/ARCHITECTURE.md), затем BANK-1 / BANK-2 |
  ```
- [ ] 2. Запустить `./gradlew :scripts:test --tests '*BankIndexSpec*'` — `BUILD SUCCESSFUL`; падение `битая ссылка: ../scripts/ARCHITECTURE.md` — неверный путь ссылки
- [ ] 3. Коммит — строка BANK-9

### Приёмка
- [ ] Устройство модулей описано и сверяется: `FindArchitectureErrorsSpec` зелёный, 8 случаев
- [ ] Крайние случаи: `testImplementation` не сверяется; зависимость `ksp` сверяется; модуль без файла сборки — зависимости таблицы «нет в сборке»
- [ ] Полный набор тестов зелёный: `./gradlew build`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам
- [ ] Документация: `scripts/ARCHITECTURE.md`, BANK-9 в `docs/README.md` — сделаны задачами 9 и 10

## Открыто
- нет

## После завершения
- Ручная проверка: в клоне `./gradlew :app:installDist`, затем `~/.local/share/engineering-standards/task/bin/task setup --check` — проходит, как до переноса; `task update` после слияния ставит версию, опубликованную из `:app`.

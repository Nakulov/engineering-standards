# Плагин standards.kotlin публикуется в GitHub Packages

**Цель:** сторонний проект подключает плагин `standards.kotlin` из GitHub Packages строкой `id("standards.kotlin") version "1.0.N"` и своим токеном.
**Архитектура:** модули `conventions` и `detekt-rules` сборки `gradle-plugin/` получают `maven-publish` и репозиторий GitHub Packages этого репозитория. Маркер плагина создаёт `java-gradle-plugin`. Новый workflow публикует их при слиянии в `dev`, как `publish-task.yml`. Корневая сборка по-прежнему подключает плагин через `includeBuild` и перестаёт падать без `gpr.user`/`gpr.key`.
**Стек:** Gradle Kotlin DSL, `maven-publish`, `java-gradle-plugin`, GitHub Actions, GitHub Packages (Maven).

---

## Ограничения
- Не трогать: `settings.gradle.kts:3` `includeBuild("gradle-plugin")` — engineering-standards остаётся на сборке из исходников (груминг, решение 4).
- Не трогать: id плагина `standards.kotlin` в `gradle-plugin/conventions/build.gradle.kts:31` (груминг, решение 3).
- Публикация только в GitHub Packages: ни Gradle Plugin Portal, ни Maven Central (груминг, решения 1 и 2).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: публикация `conventions`, `detekt-rules` и маркера плагина `standards.kotlin` в GitHub Packages, workflow публикации, инструкция подключения в README. Корневая сборка без учётных данных проходит настройку.
- Какую проблему решает, что даёт: правила банка по Kotlin проверяются автоматически в любом проекте, а не только здесь. Разблокирует пилот #377 и закрывает проблему #33: настройка падала без `gpr.*`.
- Как встраивается: рядом с публикацией `task` — тот же реестр, та же схема версий `1.0.<номер запуска>`, те же `gpr.user`/`gpr.key`.
- Критерии цели:
  - пробный проект вне репозитория с `id("standards.kotlin") version "<версия>"` получает плагин из репозитория Maven, и `check` падает на находке своего правила `NoImplicitIt`;
  - при слиянии в `dev` с изменениями в `gradle-plugin/**` или `gradle/**` workflow публикует версию `1.0.<номер запуска>`;
  - корневая сборка проходит настройку без `gpr.user`/`gpr.key`;
  - в README «Подключение» есть блок подключения плагина в проект: репозиторий, токен локально и в CI.

## Контекст
- Задействованные файлы:
  - `gradle-plugin/conventions/build.gradle.kts` — плагин `standards.kotlin` (`java-gradle-plugin`), зависимость `project(":detekt-rules")`;
  - `gradle-plugin/detekt-rules/build.gradle.kts` — свои правила detekt;
  - `gradle-plugin/settings.gradle.kts:22-29` — образец чтения `gpr.*` через `orNull`;
  - `settings.gradle.kts:19-25` — репозиторий KotestKit с `.get()`, без учётных данных падает настройка;
  - `scripts/app/build.gradle.kts:50-70` — образец блока `publishing` с репозиторием `gitHubPackages`;
  - `.github/workflows/publish-task.yml` — образец workflow публикации;
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:123-132` — `findRulesJar()` ищет jar правил на classpath плагина. Jar из кэша Gradle — тоже `JarURLConnection`, код не меняется; проверяет пробный проект (задача 1).
- Паттерны: `publishing { repositories { maven { name = "gitHubPackages" … } } }` как в `scripts/app/build.gradle.kts:60-69`, но учётные данные через `orNull`. Сборку `gradle-plugin/` подключает `includeBuild` корня, и с `.get()` она падала бы на настройке без токена.
- Зависимости: `java-gradle-plugin` вместе с `maven-publish` сам создаёт публикацию `pluginMaven` и маркер `standards.kotlin:standards.kotlin.gradle.plugin`. `version` задаётся свойством `-Pversion` из командной строки, Gradle сам ставит его в `project.version`.

## Структура файлов
- Изменить: `gradle-plugin/detekt-rules/build.gradle.kts` — публикация правил detekt отдельным артефактом.
- Изменить: `gradle-plugin/conventions/build.gradle.kts` — публикация плагина и маркера.
- Создать: `.github/workflows/publish-gradle-plugin.yml` — публикация при слиянии в `dev`.
- Изменить: `settings.gradle.kts:22-23` — чтение `gpr.*` без падения.
- Изменить: `README.md:74` — подключение плагина `standards.kotlin` в проект.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — всё в GitHub Packages, как `task` и KotestKit.
- Подход и архитектура: `maven-publish` в двух модулях, общий реестр `https://maven.pkg.github.com/Nakulov/engineering-standards`. Группа — `io.github.nakulov.standards`, как у `task`. Артефакты — `conventions` и `detekt-rules` по именам модулей.
- Решения:
  - блок `repositories` публикации повторён в двух модулях, без общего блока `subprojects {}` в `gradle-plugin/build.gradle.kts`. Gradle не советует настраивать модули из корня (cross-project configuration), а для двух модулей отдельный плагин соглашений дороже повтора;
  - версия — `-Pversion`, без своего свойства вроде `task.version`. Gradle сам ставит его в `project.version` всех модулей, и POM `conventions` ссылается на `detekt-rules` той же версии. Локально версия — `unspecified`, через `includeBuild` она не используется;
  - группа задаётся в обоих модулях. Без неё POM `conventions` ссылался бы на `detekt-rules` без группы, и проект не нашёл бы правила;
  - учётные данные — `orNull`: без них сборка настраивается, а публикация отказывает сама.
- Как вписывается в систему: второй workflow рядом с `publish-task.yml`, свои номера запусков.
- Обратная совместимость: не нужна — раньше плагин никуда не публиковался.
- Решение 5 груминга — изменено при плане: проверка, читает ли `GITHUB_TOKEN` пакет другого репозитория, — в пилоте #377 (CI KotestKit). У этого репозитория CI с KotestKit нет (#10): здесь от решения 5 остаётся только `orNull` (задача 3).
- Запасной: нет — решения груминга без запасного.
- Отклонено:
  - Gradle Plugin Portal — пользователь не хочет публиковать вне GitHub (груминг);
  - Maven Central для KotestKit — пользователь не хочет им заниматься (груминг);
  - JitPack — сторонний сервис собирает по запросу, и в каждом проекте нужен `resolutionStrategy` (груминг);
  - общий блок `subprojects {}` для публикации — настройка модулей из корня, Gradle её не советует.

## Технические детали
- Артефакты (группа `io.github.nakulov.standards`, версия `1.0.<номер запуска>`):
  - `io.github.nakulov.standards:detekt-rules` — jar правил;
  - `io.github.nakulov.standards:conventions` — jar плагина, в POM — `detekt-rules`, `detekt-gradle-plugin`, `kover-gradle-plugin`;
  - `standards.kotlin:standards.kotlin.gradle.plugin` — маркер, в POM — `conventions`.
- Команда публикации: `./gradlew -p gradle-plugin publishAllPublicationsToGitHubPackagesRepository -Pversion=… -Pgpr.user=… -Pgpr.key=…`.
- Поток проекта-потребителя: `pluginManagement.repositories` (репозиторий GitHub Packages, Plugin Portal, Maven Central) → маркер → `conventions` → `detekt-rules` из POM. `findRulesJar()` находит jar `detekt-rules` в кэше Gradle и отдаёт его в `detektPlugins`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: плагин standards.kotlin публикуется в GitHub Packages
  - [x] Задача 1: публикация `detekt-rules` и `conventions`
  - [x] Задача 2: workflow публикации плагина
  - [x] Задача 3: настройка корневой сборки без `gpr.*`
  - [ ] Задача 4: README — подключение плагина в проект
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- запуск workflow «Публикация плагина standards.kotlin» после слияния и проверка пакетов на странице репозитория;
- пилот #377: KotestKit подключает плагин из GitHub Packages; там же проверяется, читает ли `GITHUB_TOKEN` пакет чужого репозитория.

## PR 1: плагин standards.kotlin публикуется в GitHub Packages
**Объём:** `gradle-plugin/detekt-rules/build.gradle.kts`, `gradle-plugin/conventions/build.gradle.kts` — публикация; `.github/workflows/publish-gradle-plugin.yml` — CI; `settings.gradle.kts` — `orNull`; `README.md` — подключение; ≈ 5 файлов

### Задача 1: публикация `detekt-rules` и `conventions` — плагин и правила попадают в репозиторий Maven
- Изменить: `gradle-plugin/detekt-rules/build.gradle.kts` — `maven-publish`, группа, публикация `detektRules`, репозиторий `gitHubPackages`
- Изменить: `gradle-plugin/conventions/build.gradle.kts` — `maven-publish`, группа, репозиторий `gitHubPackages`

Тест: модульный не применим — это конфигурация сборки. Проверка — публикация в `mavenLocal` и пробный проект вне репозитория.

- [x] 1. Падающая проверка: пробный проект в `<папка сессии>/consumer/` — `<папка сессии>` здесь и в задаче 3 — временная папка сессии исполнителя, путь подставляется при выполнении (вне репозитория, не коммитится), по образцу `gradle-plugin/conventions/src/test/fixtures/violation/`.
  `consumer/settings.gradle.kts`:
  ```kotlin
  pluginManagement {
      repositories {
          mavenLocal()
          gradlePluginPortal()
          mavenCentral()
      }
  }

  dependencyResolutionManagement {
      repositories {
          mavenCentral()
      }
  }

  rootProject.name = "consumer"
  ```
  `consumer/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.jvm") version "2.4.21"
      id("standards.kotlin") version "1.0.0-local"
  }

  // Тестов в образце нет: порог 0, чтобы check падал только на находке detekt.
  standards {
      coverageMinBound = 0
  }
  ```
  `consumer/src/main/kotlin/sample/Names.kt`:
  ```kotlin
  package sample

  internal fun trimmed(names: List<String>): List<String> {
      return names.map { it.trim() }
  }
  ```
- [x] 2. Запустить `./gradlew -p <папка сессии>/consumer check` — падает: `Plugin [id: 'standards.kotlin', version: '1.0.0-local'] was not found`
- [x] 3. Минимальный код.
  `gradle-plugin/detekt-rules/build.gradle.kts` — целиком:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      `maven-publish`
  }

  // Группа — та же, что у conventions: плагин тянет правила по своему POM. Версию задаёт CI: -Pversion=1.0.<номер запуска>.
  group = "io.github.nakulov.standards"

  dependencies {
      compileOnly(libs.detekt.api)

      testImplementation(libs.detekt.api)
      testImplementation(libs.detekt.test)
      testImplementation(libs.kotestkit)
  }

  tasks.test {
      useJUnitPlatform()
  }

  // Правила — отдельным артефактом: проект получает их зависимостью плагина conventions. Публикует CI
  // (.github/workflows/publish-gradle-plugin.yml).
  publishing {
      publications {
          create<MavenPublication>(/* name = */ "detektRules") {
              from(components["java"])
          }
      }
      repositories {
          maven {
              name = "gitHubPackages"
              url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
              // orNull: сборку подключает includeBuild корня, без токена она должна настраиваться — токен нужен только публикации.
              credentials {
                  username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                      .orNull
                  password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                      .orNull
              }
          }
      }
  }
  ```
  `gradle-plugin/conventions/build.gradle.kts` — блок `plugins` и группа:
  ```kotlin
  plugins {
      alias(libs.plugins.kotlin.jvm)
      `java-gradle-plugin`
      `maven-publish`
  }

  // Группа — та же, что у detekt-rules: POM плагина ссылается на правила. Версию задаёт CI: -Pversion=1.0.<номер запуска>.
  group = "io.github.nakulov.standards"
  ```
  в конец файла, после `tasks.test { … }`:
  ```kotlin

  // Публикации — от java-gradle-plugin: jar плагина (pluginMaven) и маркер standards.kotlin для plugins { id(…) version … }.
  // Публикует CI (.github/workflows/publish-gradle-plugin.yml).
  publishing {
      repositories {
          maven {
              name = "gitHubPackages"
              url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
              // orNull: сборку подключает includeBuild корня, без токена она должна настраиваться — токен нужен только публикации.
              credentials {
                  username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                      .orNull
                  password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                      .orNull
              }
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin publishToMavenLocal -Pversion=1.0.0-local` — `BUILD SUCCESSFUL`; затем `./gradlew -p <папка сессии>/consumer check` — падает уже на правиле: в выводе `NoImplicitIt` и `BUILD FAILED`. Плагин, маркер и правила взяты из репозитория Maven, `findRulesJar()` нашёл jar в кэше. Проверить POM: `grep -n "detekt-rules" ~/.m2/repository/io/github/nakulov/standards/conventions/1.0.0-local/conventions-1.0.0-local.pom` — строка `<artifactId>detekt-rules</artifactId>`.
- [x] 5. Проверки: `./gradlew -p gradle-plugin check` — `BUILD SUCCESSFUL` (тесты TestKit со сборкой через `includeBuild` не сломаны); `./gradlew :app:check` — `BUILD SUCCESSFUL` (корень подключает плагин через `includeBuild`)
- [x] 6. Коммит — оба файла сборки

### Задача 2: workflow публикации плагина — новая версия при слиянии в `dev`
- Создать: `.github/workflows/publish-gradle-plugin.yml` — публикация `conventions`, `detekt-rules` и маркера

Тест: не применим — workflow без логики, проверка — запуск после слияния («После завершения»). Команду публикации проверяет задача 1 (`publishToMavenLocal` — те же публикации).

- [x] 1. Файл:
  ```yaml
  # Публикация плагина standards.kotlin в GitHub Packages при слиянии в dev: jar плагина, маркер и правила detekt.
  # Версия — 1.0.<номер запуска>, как у task. Тесты здесь не запускаются: проверки идут до PR.
  name: Публикация плагина standards.kotlin

  on:
    push:
      branches: [dev]
      paths:
        - gradle-plugin/**
        - gradle/**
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
            ./gradlew -p gradle-plugin publishAllPublicationsToGitHubPackagesRepository
            -Pversion="$VERSION" -Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin tasks --all` — в выводе есть `publishAllPublicationsToGitHubPackagesRepository` (имя задачи из workflow существует)
- [x] 3. Коммит

### Задача 3: настройка корневой сборки без `gpr.*` — сборка без токена не падает
- Изменить: `settings.gradle.kts:19-25` — `.get()` → `orNull`, комментарий-причина
- Изменить: `scripts/app/build.gradle.kts:65-66` — `publishing.repositories`: `.get()` → `orNull`, комментарий-причина

- [x] 1. Падающая проверка: настройка без учётных данных — отдельный дом Gradle без `~/.gradle/gradle.properties`.
- [x] 2. Запустить `./gradlew -g <папка сессии>/gradle-home help` — падает: `Cannot query the value of Gradle property 'gpr.user' because it has no value available`. Первый запуск с пустым домом Gradle скачивает дистрибутив и зависимости настройки: падение на сети или скачивании — не та причина, разобраться до кода
- [x] 3. Минимальный код — `settings.gradle.kts`, блок репозитория KotestKit:
  ```kotlin
          // KotestKit нужен только тестам: без учётных данных настройка не падает — так собираются task и плагин в CI.
          maven {
              url = uri("https://maven.pkg.github.com/Nakulov/KotestKit")
              credentials {
                  username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                      .orNull
                  password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                      .orNull
              }
          }
  ```
  и `scripts/app/build.gradle.kts`, блок `publishing.repositories`:
  ```kotlin
          maven {
              name = "gitHubPackages"
              url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
              // Учётные данные нужны только публикации: без них настройка не падает — сборка без токена.
              credentials {
                  username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                      .orNull
                  password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                      .orNull
              }
          }
  ```
- [x] 4. Запустить `./gradlew -g <папка сессии>/gradle-home help` — `BUILD SUCCESSFUL`
- [x] 5. Проверки: `./gradlew :app:check` — `BUILD SUCCESSFUL` (с токеном KotestKit по-прежнему читается)
- [x] 6. Коммит

### Задача 4: README — подключение плагина в проект
- Изменить: `README.md:74` — подраздел перед строкой «Как работать дальше»

Тест: не применим — текст документации.

- [ ] 1. Вставить перед строкой `Как работать дальше — [docs/workflow.md](docs/workflow.md).`:
  ````markdown
  ### Плагин Gradle `standards.kotlin`

  Проект на Kotlin проверяет правила банка знаний сборкой: detekt с конфигом стандарта и своими правилами, ktlint, порог
  покрытия Kover. CI публикует плагин в GitHub Packages при слиянии в `dev`, если изменились `gradle-plugin/` или `gradle/`.
  Версия — `1.0.<номер запуска>`, последняя — в пакетах репозитория.

  `settings.gradle.kts` проекта:

      pluginManagement {
          repositories {
              gradlePluginPortal()
              mavenCentral()
              maven {
                  url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
                  credentials {
                      username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                          .orNull
                      password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                          .orNull
                  }
              }
          }
      }

  `build.gradle.kts` модуля:

      plugins {
          id("org.jetbrains.kotlin.jvm") version "<версия Kotlin>"
          id("standards.kotlin") version "1.0.<N>"
      }

  Токен — тот же, что у `task`: `gpr.user` и `gpr.key` с правом `read:packages` в `~/.gradle/gradle.properties`. GitHub
  Packages требует токен и для публичных пакетов. В CI проекта — `-Pgpr.user` и `-Pgpr.key` из секрета репозитория с
  токеном `read:packages`.

  В этом репозитории плагин собирается из исходников: `includeBuild("gradle-plugin")` в `settings.gradle.kts`.

  ````
- [ ] 2. Проверить: блок кода `settings.gradle.kts` из README совпадает с репозиторием публикации задачи 1 (`https://maven.pkg.github.com/Nakulov/engineering-standards`, `gpr.user`, `gpr.key`)
- [ ] 3. Коммит

### Приёмка
- [ ] Пробный проект получает плагин из репозитория Maven, и `check` падает на `NoImplicitIt` (задача 1, шаг 4)
- [ ] Крайние случаи: сборка без токена настраивается (задача 3); POM `conventions` ссылается на `detekt-rules` той же версии (задача 1, шаг 4)
- [ ] Полный набор тестов зелёный: `./gradlew check` и `./gradlew -p gradle-plugin check` — `BUILD SUCCESSFUL`
- [ ] Критерии цели из «Обзора» — по пунктам. Критерий 1 закрыт через `mavenLocal`. Публикация через workflow, приём маркера GitHub Packages и блок README с токеном проверяются после слияния — «После завершения»
- [ ] Документация: README «Подключение» — задача 4

## Открыто
- Принимает ли GitHub Packages маркер с группой `standards.kotlin` — первая публикация workflow после слияния; отказ — новый круг с пользователем.
- Читает ли `GITHUB_TOKEN` пакеты другого репозитория — проверка в пилоте #377 (CI KotestKit). Нет — пользователь заводит PAT `read:packages` в секретах KotestKit до пилота.

## После завершения
- Ручная проверка: после слияния в `dev` — Actions → «Публикация плагина standards.kotlin» прошёл; в пакетах репозитория есть `io.github.nakulov.standards.conventions`, `io.github.nakulov.standards.detekt-rules` и `standards.kotlin.standards.kotlin.gradle.plugin` версии `1.0.1`. Пробный проект задачи 1 с `pluginManagement` из README (репозиторий GitHub Packages вместо `mavenLocal()`) и версией `1.0.1`: `check` падает на `NoImplicitIt`.
- Пилот #377: KotestKit подключает `id("standards.kotlin") version "1.0.<N>"` из GitHub Packages; CI KotestKit гоняет `check`.

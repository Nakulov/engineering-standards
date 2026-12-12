# Поддержка Kotlin Multiplatform в standards.kotlin

**Цель:** `standards.kotlin` подключается к модулю Kotlin Multiplatform с целями JVM и Android-KMP и проверяет его тем же стандартом: detekt с анализом типов, свои правила, ktlint, порог Kover.
**Архитектура:** плагин реагирует на `kotlin("jvm")` и `kotlin("multiplatform")`; работа с целями KMP — в своём классе `MultiplatformTargets`: цели — из API Kotlin-плагина (`compileOnly`) тем же условием, что у detekt (`platformType` `jvm` или `androidJvm`); `check` зависит от `detekt<Компиляция><Цель>` каждой компиляции таких целей, бейзлайн — свой на задачу. Kover — без изменений: общий `koverVerify`.
**Стек:** Gradle 9.8.2, Kotlin 2.4.21, detekt 2.0.0-alpha.6, Kover 0.9.11, AGP 9.4.1 (`com.android.kotlin.multiplatform.library`), TestKit, Kotest + KotestKit 2.3.0.

---

## Ограничения
- Не трогать: `docs/code-style/kotlin/README.md` — маска `detekt-baseline-*.xml` уже покрывает бейзлайны целей (груминг).
- Плагин сам Kotlin не применяет — версия и toolchain остаются в проекте (KDoc `StandardsKotlinPlugin.kt:31-36`); Kotlin-плагин — только `compileOnly`.
- Классы плагина — `languageVersion`/`apiVersion` 2.2 (`gradle-plugin/conventions/build.gradle.kts:13-18`): не менять.
- Примеры в README и фикстурах — абстрактные, без названий продуктов: репозиторий публичный.
- Без `@Suppress` (KT-DOC-7).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: включение плагина на `org.jetbrains.kotlin.multiplatform`; ошибка для KMP без цели JVM или Android; detekt с анализом типов на каждую компиляцию целей JVM и Android с бейзлайном на задачу; проверка тремя KMP-фикстурами TestKit.
- Какую проблему решает, что даёт: сейчас в KMP-модуле плагин падает ошибкой «требует kotlin("jvm")» (`StandardsKotlinPlugin.kt:17,43,50-56`), а `detektMain`/`detektTest` в KMP нет (`:109-114`) — стандарт не подключить; после — KMP-модуль с целями `jvm` и Android-KMP подключает `standards.kotlin` одной строкой в `plugins`.
- Как встраивается: ветка `kotlin("jvm")` не меняется (`detektMain`, `detektTest`, бейзлайн `detekt-baseline-main.xml` / `-test.xml`); KMP — вторая ветка того же плагина.
- Критерии цели:
  - KMP-модуль с целями `jvm("desktop")` и Android-KMP проходит `check`; в графе `detektMainDesktop`, `detektMainAndroid`, `koverVerify`; простого `detekt` в графе нет;
  - нарушение в `androidMain` роняет `check` на `detektMainAndroid`;
  - бейзлайн задачи — `detekt-baseline-<компиляция><Цель>.xml`: `detekt-baseline-mainAndroid.xml` держит находку `androidMain`, `detektBaselineMainAndroid` создаёт `detekt-baseline-mainAndroid.xml`, а не `-main.xml`;
  - KMP только с JS — ошибка «нет цели JVM или Android»; модуль без Kotlin — ошибка с обоими id;
  - JVM-фикстуры (`clean`, `violation`, `no-bound`, `low-coverage`) — как раньше;
  - README: примеры JVM и KMP, бейзлайн на задачу, тесты плагина требуют Android SDK.

## Контекст
- Задействованные файлы:
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt` — плагин: `withPlugin` (:42-46), `checkSetup` (:50-57), `applyDetekt` (:59-89), `applyKover` (:92-103), `dependOnTypedDetekt` (:109-114); 8 функций
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt` — текст ошибки настройки
  - `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — запуск фикстур TestKit (исключение KT-TEST-6)
  - `gradle-plugin/conventions/build.gradle.kts` — `testPluginClasspath` (:20-30, :41-43)
  - `gradle-plugin/settings.gradle.kts` — репозитории сборки (:17-31)
  - `gradle/libs.versions.toml` — каталог версий
  - `README.md:113-159` — раздел «Плагин Gradle `standards.kotlin`»
- Паттерны:
  - фикстура TestKit — папка `conventions/src/test/fixtures/<имя>` со своими `settings.gradle.kts` и `build.gradle.kts`; плагины — с classpath TestKit (`withPluginClasspath`), без версий;
  - падение фикстуры — `findFailedCheckLines(fixture, mark)` → строки вывода с меткой без абсолютного пути; успех — `findCheckOutcome`;
  - образец `StandardsKotlinPluginSpec.kt:14-16` и `FindMissingSetupSpec.kt:11-13` нарушает KT-FMT-11 (три аргумента `case` одной строкой) — новые и изменённые `case` пишем по банку, каждый аргумент с новой строки; старые строки не трогаем.
- Проверки языка: в сборке `gradle-plugin/` нет detekt (`gradle-plugin/build.gradle.kts`, `conventions/build.gradle.kts`) — `:conventions:check` запускает только тесты. Стиль (KT-FMT, KT-FUN-7, KT-CLASS-10, `TooManyFunctions` из `detekt.yml:15`) сборка не ловит — код плана написан по банку, отклонение исполнителя видит только ревью.
- Зависимости (факты из исходников detekt 2.0.0-alpha.6 и спайков 2026-12-12):
  - detekt регистрирует KMP-задачи в `DetektKmpJvmCompilations.kt`: `targets.matching { it.platformType in setOf(jvm, androidJvm) }.configureEach { target.compilations.configureEach { … } }` — задача на каждую компиляцию; имя — `detekt` + компиляция + Цель (`SharedTasks.kt`); классы задач `dev.detekt.gradle.Detekt` и `DetektCreateBaselineTask`;
  - бейзлайн по умолчанию — `existingVariantOrBaseFile(compilation.name)`: имя без цели, цели делят один файл;
  - спайк `baseline-spike`: задачи `detektMainDesktop`, `detektTestDesktop`, `detektMainAndroid`, с `withHostTest { }` — `detektHostTestAndroid` (компиляция `hostTest`, не `test`); `detektBaselineMainAndroid` пишет `<ID>NoImplicitIt:Names.kt:{ it.trim() }</ID>`; с `baseline` = `detekt-baseline-mainAndroid.xml` `detektMainAndroid` проходит; несуществующий файл через `layout.file(provider { … takeIf exists })` — `detektMainDesktop` не падает; `tasks.withType(…).named { … }` работает в Gradle 9.8.2;
  - detekt на Android-цели с памятью демона по умолчанию падает `OutOfMemoryError: Metaspace` — фикстурам с Android нужен `gradle.properties` с `org.gradle.jvmargs` (как в корневом `gradle.properties:2`);
  - Android SDK: локально `ANDROID_HOME` с `android-36`; на `ubuntu-latest` — предполагаю, проверяет CI блока PR 2.

## Структура файлов
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt` — ошибка «нет цели JVM или Android», текст «нет Kotlin» с обоими id; вход: `findMissingSetup(hasKotlin, hasJvmTarget, coverageMinBound): String?`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindMissingSetupSpec.kt`, `FindMissingSetupSpecData.kt` — случаи ошибок настройки
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt` — ветки JVM и KMP, проверка настройки
- Создать: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/MultiplatformTargets.kt` — цели JVM и Android модуля KMP для стандарта; вход: `MultiplatformTargets(project).hasJvmTarget(): Boolean`, `.dependCheckOnDetekt(check: TaskProvider<Task>)`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt`, `StandardsKotlinPluginSpecData.kt` — случаи KMP-фикстур
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — запуск фикстур TestKit; входы: `findCheckOutcomes(fixture, paths): List<TaskOutcome?>`, `findCreatedBaselines(fixture, task): List<String>`
- Изменить: `gradle-plugin/conventions/build.gradle.kts` — `compileOnly` Kotlin-плагина, AGP в `testPluginClasspath`
- Изменить: `gradle-plugin/settings.gradle.kts` — `google()` для AGP
- Изменить: `gradle/libs.versions.toml` — версия и библиотека AGP
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-no-jvm-target/` — `build.gradle.kts`, `settings.gradle.kts`: KMP только с JS
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-clean/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/commonMain/kotlin/sample/Greeting.kt`, `src/androidMain/kotlin/sample/Names.kt`, `detekt-baseline-mainAndroid.xml`: KMP-модуль с целями JVM и Android, проходит `check`
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-violation/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/androidMain/kotlin/sample/Names.kt`: нарушение в `androidMain`
- Изменить: `README.md:138-143,159` — примеры JVM и KMP, бейзлайн на задачу, Android SDK для тестов плагина

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: `jvm` или `multiplatform` — другого нет (груминг 1/4); в KMP — detekt с анализом типов на каждую цель JVM и Android (груминг 2/4); Kover — общий `koverVerify` (груминг 3/4); проверка — фикстуры с `jvm("desktop")` и Android-KMP (груминг 4/4).
- Решения:
  - цели — из `KotlinTargetsContainer` Kotlin-плагина (`compileOnly`) — то же условие и та же формула имени задачи, что в detekt (`DetektKmpJvmCompilations.kt`, `SharedTasks.kt`); задача есть на каждую компиляцию, на которую ставится зависимость `check`; цели из скрипта сборки известны к `afterEvaluate`;
  - работа с целями KMP — в `MultiplatformTargets`, а не в плагине: плагин остаётся при 10 функциях (`TooManyFunctions`), класс создаётся только при `kotlin("multiplatform")` — ветка JVM классов Kotlin-плагина не касается;
  - `afterEvaluate` с проверкой настройки регистрируется до `withPlugin` — ошибка настройки раньше `afterEvaluate` detekt и Kover (предполагаю: без цели JVM их настройка может упасть первой с непонятной ошибкой);
  - простой `detekt` убирается из `check` в `applyDetekt` — для обеих веток;
  - бейзлайн `detekt-baseline-<компиляция><Цель>.xml` задаётся обеим задачам — `Detekt` (только если файл есть) и `DetektCreateBaselineTask` — иначе цели перезаписывают `detekt-baseline-main.xml`;
  - host-тесты Android (`withHostTest { }`) — компиляция `hostTest`: `detektHostTestAndroid` и `detekt-baseline-hostTestAndroid.xml` появятся сами через `configureEach` по компиляциям (спайк).
- Как вписывается в систему: ветка JVM прежняя; корневой `./gradlew check` уже запускает `:conventions:check` (`build.gradle.kts:12-16`).
- Обратная совместимость: нужна для JVM-проектов — имена задач и бейзлайна не меняются; новый текст ошибки «нет Kotlin» — сообщение, а не API.
- Запасной: поиск задач detekt по имени (`tasks.withType(Detekt)`, `detekt(Main|Test)<Цель>`) без Kotlin-плагина — переходим, если `compileOnly` Kotlin-плагина не собирается с `languageVersion` 2.2.
- Отклонено:
  - поиск задач detekt по имени основным путём — копия формулы имени разбором строк; не проверено, что компиляции Android-KMP есть к `afterEvaluate`; JS-модуль тоже даёт задачи `…SourceSet`;
  - анализ типов только на одной цели (груминг) — `androidMain` без правил с анализом типов;
  - порог Kover только по целям с тестами (груминг) — `androidMain` выпадает из порога без причины;
  - фикстуры только с `jvm` (груминг) — Android-ветки проверены только спайком.

## Технические детали
- Структуры данных и изменения: `findMissingSetup` получает третий вход `hasJvmTarget`; порядок проверок: нет Kotlin → нет цели JVM/Android → нет порога.
- Параметры и форматы:
  - id: `org.jetbrains.kotlin.jvm`, `org.jetbrains.kotlin.multiplatform`;
  - платформы целей: `KotlinPlatformType.jvm`, `KotlinPlatformType.androidJvm`;
  - имя задачи: `detekt` + (компиляция + Цель с заглавной) с заглавной — `detektMainDesktop`; создание бейзлайна — `detektBaseline` + то же;
  - бейзлайн: `detekt-baseline-` + компиляция + Цель + `.xml` — `detekt-baseline-mainDesktop.xml`.
- Поток обработки (KMP): `withPlugin(multiplatform)` → detekt (простой `detekt` вон из `check`) и Kover как в JVM → `MultiplatformTargets.dependCheckOnDetekt` → цели `jvm|androidJvm` → `compilations.configureEach` → `check.dependsOn(detekt…)`, бейзлайн задачам `detekt…` и `detektBaseline…`; `afterEvaluate` → `findMissingSetup` → `GradleException`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: KMP без цели JVM или Android получает понятную ошибку
  - [x] Задача 1: ошибка настройки знает о цели JVM или Android
  - [x] Задача 2: плагин подключается к `kotlin("multiplatform")`
  - [x] Приёмка
- PR 2: тесты плагина собирают KMP-модуль с целью Android
  - [x] Задача 3: фикстура `kmp-clean` с AGP в тестах плагина
  - [x] Приёмка
- PR 3: `check` зависит от detekt с анализом типов каждой цели JVM и Android
  - [x] Задача 4: detekt каждой компиляции целей в `check`
  - [x] Приёмка
- PR 4: у каждой задачи detekt цели свой бейзлайн
  - [x] Задача 5: бейзлайн `detekt-baseline-<компиляция><Цель>.xml`
  - [x] Задача 6: README — подключение к KMP
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- подключить выпуск плагина в KMP-модуле с целями `jvm` и Android-KMP другого проекта и прогнать `check`.

## PR 1: KMP без цели JVM или Android получает понятную ошибку
**Объём:** `FindMissingSetup.kt` + спека + данные, `StandardsKotlinPlugin.kt`, `MultiplatformTargets.kt`, `conventions/build.gradle.kts`, `StandardsKotlinPluginSpec.kt` + данные, фикстура `kmp-no-jvm-target` (2 файла); ≈ 10 файлов

### Задача 1: ошибка настройки знает о цели JVM или Android
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt` — вход `hasJvmTarget`, ошибка «нет цели JVM или Android», «нет Kotlin» с обоими id
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:55` — вызов с новым входом
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindMissingSetupSpec.kt`, `FindMissingSetupSpecData.kt` — четыре случая

Сигнатура меняется: тест на старом коде не компилируется — шаги нового кода.

- [x] 1. Тест: четыре случая — нет Kotlin, нет цели, нет порога, всё есть.
  `FindMissingSetupSpecData.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.gradle

  const val COVERAGE_MIN_BOUND = 80
  const val NO_KOTLIN_ERROR = "standards.kotlin требует kotlin(\"jvm\") или kotlin(\"multiplatform\"): " +
      "примените его в plugins рядом со standards.kotlin."
  const val NO_JVM_TARGET_ERROR = "standards.kotlin: нет цели JVM или Android — " +
      "добавьте jvm() или android { } в kotlin { }."
  const val NO_BOUND_ERROR = "standards.kotlin: задайте порог покрытия — " +
      "standards { coverageMinBound = <замер, %> } (KT-TEST-7)."
  ```
  `FindMissingSetupSpec.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.gradle

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class FindMissingSetupSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "kotlin: ${case.arg2}, цель JVM: ${case.arg3}, порог: ${case.arg4}" },
          case(
              arg1 = NO_KOTLIN_ERROR,
              arg2 = false,
              arg3 = false,
              arg4 = COVERAGE_MIN_BOUND,
          ),
          case(
              arg1 = NO_JVM_TARGET_ERROR,
              arg2 = true,
              arg3 = false,
              arg4 = COVERAGE_MIN_BOUND,
          ),
          case(
              arg1 = NO_BOUND_ERROR,
              arg2 = true,
              arg3 = true,
              arg4 = null,
          ),
          case(
              arg1 = null,
              arg2 = true,
              arg3 = true,
              arg4 = COVERAGE_MIN_BOUND,
          ),
      ) { expected, hasKotlin, hasJvmTarget, coverageMinBound ->
          shouldReturnTest(expected) {
              findMissingSetup(
                  hasKotlin,
                  hasJvmTarget,
                  coverageMinBound,
              )
          }
      }
  })
  ```
- [x] 2. Минимальный код: `FindMissingSetup.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.gradle

  private const val PLUGIN_ID = "standards.kotlin"
  private const val NO_KOTLIN = "$PLUGIN_ID требует kotlin(\"jvm\") или kotlin(\"multiplatform\"): " +
      "примените его в plugins рядом со $PLUGIN_ID."

  // Только на целях JVM и Android detekt анализирует с типами и Kover считает покрытие: без них check молча пуст.
  private const val NO_JVM_TARGET = "$PLUGIN_ID: нет цели JVM или Android — добавьте jvm() или android { } в kotlin { }."
  private const val NO_BOUND = "$PLUGIN_ID: задайте порог покрытия — " +
      "standards { coverageMinBound = <замер, %> } (KT-TEST-7)."

  internal fun findMissingSetup(
      hasKotlin: Boolean,
      hasJvmTarget: Boolean,
      coverageMinBound: Int?,
  ): String? {
      if (!hasKotlin) return NO_KOTLIN
      if (!hasJvmTarget) return NO_JVM_TARGET
      if (coverageMinBound == null) return NO_BOUND
      return null
  }
  ```
  `StandardsKotlinPlugin.kt:55` — вызов иначе не компилируется; до задачи 2 цель JVM есть всегда (плагин работает только с `kotlin("jvm")`):
  ```kotlin
          val problem = findMissingSetup(
              hasKotlin,
              hasJvmTarget = true,
              coverageMinBound,
          ) ?: return
  ```
- [x] 3. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*FindMissingSetupSpec*'` — `BUILD SUCCESSFUL`
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL` (JVM-фикстуры прежние: текст `NO_KOTLIN` в них не проверяется)
- [x] 5. Коммит — тест и код вместе

### Задача 2: плагин подключается к `kotlin("multiplatform")`
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:15-89` — id обоих Kotlin-плагинов, ветки JVM и KMP, проверка цели, KDoc
- Создать: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/MultiplatformTargets.kt` — цели JVM и Android модуля KMP; вход: `MultiplatformTargets(project).hasJvmTarget(): Boolean`
- Изменить: `gradle-plugin/conventions/build.gradle.kts:23-30` — `compileOnly(libs.kotlin.gradle.plugin)`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt`, `StandardsKotlinPluginSpecData.kt` — случай `kmp-no-jvm-target`
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-no-jvm-target/build.gradle.kts`, `settings.gradle.kts` — KMP только с JS

- [x] 1. Падающий тест: фикстура и случай спеки.
  `kmp-no-jvm-target/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          mavenCentral()
      }
  }

  rootProject.name = "kmp-no-jvm-target"
  ```
  `kmp-no-jvm-target/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.multiplatform")
      id("standards.kotlin")
  }

  // Только JS: detekt с анализом типов и Kover работают на целях JVM и Android — плагин стандарта отказывает.
  kotlin {
      js {
          nodejs()
      }
  }

  standards {
      coverageMinBound = 0
  }
  ```
  `StandardsKotlinPluginSpecData.kt` — добавить в конец:
  ```kotlin

  fun makeNoJvmTargetOutput(): List<String> {
      return listOf(
          "> standards.kotlin: нет цели JVM или Android — добавьте jvm() или android { } в kotlin { }.",
      )
  }
  ```
  `StandardsKotlinPluginSpec.kt:16` — после случая `low-coverage`:
  ```kotlin
          case(
              arg1 = makeNoJvmTargetOutput(),
              arg2 = "kmp-no-jvm-target",
              arg3 = "standards.kotlin:",
          ),
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падает случай `образец: kmp-no-jvm-target`: `expected:<[> standards.kotlin: нет цели JVM или Android — …]> but was:<[]>` (плагин KMP не видит, ошибка — «требует kotlin(…)», в ней нет метки `standards.kotlin:`)
- [x] 3. Минимальный код.
  `conventions/build.gradle.kts` — в `dependencies` после `implementation(libs.kover.gradle.plugin)`:
  ```kotlin
      // Цели KMP — из API Kotlin-плагина проекта: плагин стандарта Kotlin не применяет и не тянет свою версию.
      compileOnly(libs.kotlin.gradle.plugin)
  ```
  `MultiplatformTargets.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.gradle

  import org.gradle.api.NamedDomainObjectCollection
  import org.gradle.api.Project
  import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
  import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
  import org.jetbrains.kotlin.gradle.plugin.KotlinTargetsContainer

  // Как у detekt (DetektKmpJvmCompilations.kt): только на этих целях detekt анализирует с типами.
  private val JVM_PLATFORMS = setOf(KotlinPlatformType.jvm, KotlinPlatformType.androidJvm)

  // Цели JVM и Android модуля KMP. Читает API Kotlin-плагина — создаётся только при kotlin("multiplatform").
  internal class MultiplatformTargets(
      private val project: Project,
  ) {

      fun hasJvmTarget(): Boolean {
          return findJvmTargets().isNotEmpty()
      }

      private fun findJvmTargets(): NamedDomainObjectCollection<KotlinTarget> {
          return project.extensions
              .getByType(KotlinTargetsContainer::class.java)
              .targets
              .matching { target -> target.platformType in JVM_PLATFORMS }
      }
  }
  ```
  `StandardsKotlinPlugin.kt` — `KOTLIN_PLUGIN` (:17) заменить:
  ```kotlin
  private const val KOTLIN_JVM = "org.jetbrains.kotlin.jvm"
  private const val KOTLIN_MULTIPLATFORM = "org.jetbrains.kotlin.multiplatform"
  ```
  после последней константы (`DETEKT_TEST`, :29):
  ```kotlin

  private val KOTLIN_PLUGINS = listOf(KOTLIN_JVM, KOTLIN_MULTIPLATFORM)
  ```
  KDoc (:31-36) — целиком:
  ```kotlin
  /**
   * Плагин соглашений Kotlin `standards.kotlin`: detekt с конфигом стандарта, своими правилами и ktlint,
   * и Kover с порогом проекта `standards { coverageMinBound }`.
   * Kotlin не применяет — версия, toolchain и `languageVersion` остаются в проекте.
   * Подключается к `kotlin("jvm")` или `kotlin("multiplatform")`; в KMP нужна цель JVM или Android.
   * Без Kotlin, без такой цели или без порога `standards { coverageMinBound }` — ошибка конфигурации.
   */
  ```
  `apply` и `checkSetup` (:39-57) — заменить на:
  ```kotlin
      override fun apply(project: Project) {
          val standards = project.extensions
              .create(EXTENSION, StandardsExtension::class.java)
          // Проверка настройки — раньше afterEvaluate detekt и Kover: без цели JVM их настройка может упасть первой.
          project.afterEvaluate { evaluated -> checkSetup(evaluated, standards) }
          project.pluginManager
              .withPlugin(KOTLIN_JVM) { _ -> applyJvmStandards(project, standards) }
          project.pluginManager
              .withPlugin(KOTLIN_MULTIPLATFORM) { _ -> applyMultiplatformStandards(project, standards) }
      }

      private fun checkSetup(project: Project, standards: StandardsExtension) {
          val hasKotlin = KOTLIN_PLUGINS.any { id ->
              project.pluginManager
                  .hasPlugin(id)
          }
          val isMultiplatform = project.pluginManager
              .hasPlugin(KOTLIN_MULTIPLATFORM)
          // kotlin("jvm") — сам цель JVM; API Kotlin-плагина читается только в KMP.
          val hasJvmTarget = !isMultiplatform || MultiplatformTargets(project).hasJvmTarget()
          val coverageMinBound = standards.coverageMinBound
              .orNull
          val problem = findMissingSetup(
              hasKotlin,
              hasJvmTarget,
              coverageMinBound,
          ) ?: return
          throw GradleException(problem)
      }

      private fun applyJvmStandards(project: Project, standards: StandardsExtension) {
          applyDetekt(project)
          // NamedArguments и NamedLiteralArgument работают только с анализом типов: check — detektMain и detektTest.
          project.tasks
              .named(CHECK) { check -> dependOnTypedDetekt(check) }
          applyKover(project, standards)
      }

      private fun applyMultiplatformStandards(project: Project, standards: StandardsExtension) {
          applyDetekt(project)
          applyKover(project, standards)
      }
  ```
  `applyDetekt` (:86-88) — удалить три последние строки (переехали в `applyJvmStandards`):
  ```kotlin
          // NamedArguments и NamedLiteralArgument работают только с анализом типов: check — detektMain и detektTest.
          project.tasks
              .named(CHECK) { check -> dependOnTypedDetekt(check) }
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL` (пять случаев, JVM-фикстуры прежние)
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`; `compileOnly` с `languageVersion` 2.2 не собирается — ⚠️ и запасной подход, с пользователем
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [x] Что даёт этот PR — проверено: `kmp-no-jvm-target` падает с «нет цели JVM или Android»
- [x] Крайние случаи обработаны: JVM-фикстуры `clean`, `violation`, `no-bound`, `low-coverage` — без изменений; модуль без Kotlin — `NO_KOTLIN` с обоими id (спека `FindMissingSetupSpec`)

## PR 2: тесты плагина собирают KMP-модуль с целью Android
**Объём:** `libs.versions.toml`, `gradle-plugin/settings.gradle.kts`, `conventions/build.gradle.kts`, `StandardsKotlinPluginSpec.kt`, фикстура `kmp-clean` (4 файла), `README.md`; ≈ 9 файлов

### Задача 3: фикстура `kmp-clean` с AGP в тестах плагина
- Изменить: `gradle/libs.versions.toml` — версия `agp`, библиотека `android-gradle-plugin`
- Изменить: `gradle-plugin/settings.gradle.kts:17-19` — `google()`
- Изменить: `gradle-plugin/conventions/build.gradle.kts:20-30` — AGP в `testPluginClasspath`
- Изменить: `StandardsKotlinPluginSpec.kt:10` — `clean` и `kmp-clean` одним набором
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-clean/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/commonMain/kotlin/sample/Greeting.kt`
- Изменить: `README.md:159` — Android SDK для тестов плагина

Плагин не меняется: изменение — сборка тестов; тест компилируется на старом коде — шаги изменения поведения.

- [x] 1. Падающий тест.
  `kmp-clean/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          google()
          mavenCentral()
      }
  }

  rootProject.name = "kmp-clean"
  ```
  `kmp-clean/gradle.properties`:
  ```properties
  # Память демона TestKit: detekt с анализом типов Android-цели с памятью по умолчанию падает с Metaspace.
  org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g
  ```
  `kmp-clean/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.multiplatform")
      id("com.android.kotlin.multiplatform.library")
      id("standards.kotlin")
  }

  // Чистый KMP-модуль с целями JVM и Android: check проходит.
  kotlin {
      jvm("desktop")
      android {
          namespace = "sample.clean"
          compileSdk = 36
          minSdk = 23
      }
  }

  // Тестов в образце нет: порог 0 — образец проверяет состав check, а не покрытие.
  standards {
      coverageMinBound = 0
  }
  ```
  `kmp-clean/src/commonMain/kotlin/sample/Greeting.kt`:
  ```kotlin
  package sample

  internal fun greeting(name: String): String {
      return "Привет, $name"
  }
  ```
  `StandardsKotlinPluginSpec.kt:10` — `shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture = "clean") }` заменить (два однотипных случая — `withGivens`, KT-KIT-7):
  ```kotlin
      withGivens(
          nameFn = { case -> "образец: ${case.arg1}" },
          case(arg1 = "clean"),
          case(arg1 = "kmp-clean"),
      ) { fixture ->
          shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture) }
      }
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падает случай `образец: kmp-clean`: `UnexpectedBuildFailure` с `Plugin [id: 'com.android.kotlin.multiplatform.library'] was not found` (AGP нет на classpath TestKit)
- [x] 3. Минимальный код.
  `gradle/libs.versions.toml` — в `[versions]` после `kotlin = "2.4.21"`:
  ```toml
  agp = "9.4.1"
  ```
  в `[libraries]` первой строкой (по алфавиту):
  ```toml
  android-gradle-plugin = { module = "com.android.tools.build:gradle", version.ref = "agp" }
  ```
  `gradle-plugin/settings.gradle.kts` — в `dependencyResolutionManagement.repositories` первой строкой:
  ```kotlin
          // AGP для KMP-фикстур TestKit — только в Google Maven.
          google()
  ```
  `conventions/build.gradle.kts` — комментарий над `testPluginClasspath` (:20):
  ```kotlin
  // Плагины Kotlin и AGP для проектов-образцов TestKit: на одном classpath с плагином, иначе detekt не видит их классы.
  val testPluginClasspath: Configuration by configurations.creating
  ```
  после `testPluginClasspath(libs.kotlin.gradle.plugin)`:
  ```kotlin
      testPluginClasspath(libs.android.gradle.plugin)
  ```
  `README.md:159` — после строки «В этом репозитории плагин собирается из исходников: …» новый абзац:
  ```markdown

  Тесты плагина собирают образцы с целью Android: нужен Android SDK с платформой 36 — путь в `ANDROID_HOME`. В CI
  (`ubuntu-latest`) SDK уже установлен.
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL`; `OutOfMemoryError: Metaspace` или «SDK location not found» — ⚠️, разобраться до коммита
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [x] Что даёт этот PR — проверено: `kmp-clean` с целями `jvm("desktop")` и Android-KMP проходит `check`
- [x] Крайние случаи обработаны: CI PR (`ubuntu-latest`) прошёл с Android-фикстурой — нет SDK или платформы `android-36` — ⚠️, шаг установки SDK в `.github/workflows/check.yml` с пользователем

## PR 3: `check` зависит от detekt с анализом типов каждой цели JVM и Android
**Объём:** `StandardsKotlinPlugin.kt`, `MultiplatformTargets.kt`, `StandardsKotlinPluginSpec.kt` + данные, `FindFailedCheckLines.kt`, фикстура `kmp-violation` (4 файла); ≈ 9 файлов

### Задача 4: detekt каждой компиляции целей в `check`
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt` — простой `detekt` вон из `check` в `applyDetekt`, ветка KMP вызывает `dependCheckOnDetekt`
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/MultiplatformTargets.kt` — `dependCheckOnDetekt`, `addDetekt`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — `findCheckOutcomes`
- Изменить: `StandardsKotlinPluginSpec.kt`, `StandardsKotlinPluginSpecData.kt` — исходы задач `kmp-clean`, случай `kmp-violation`
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-violation/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/androidMain/kotlin/sample/Names.kt`

- [x] 1. Падающий тест.
  `kmp-violation/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          google()
          mavenCentral()
      }
  }

  rootProject.name = "kmp-violation"
  ```
  `kmp-violation/gradle.properties`:
  ```properties
  # Память демона TestKit: detekt с анализом типов Android-цели с памятью по умолчанию падает с Metaspace.
  org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g
  ```
  `kmp-violation/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.multiplatform")
      id("com.android.kotlin.multiplatform.library")
      id("standards.kotlin")
  }

  // Нарушение только в androidMain: check падает на detektMainAndroid — Android-цель анализируется с типами.
  kotlin {
      jvm("desktop")
      android {
          namespace = "sample.violation"
          compileSdk = 36
          minSdk = 23
      }
  }

  // Тестов в образце нет: порог 0, чтобы check падал только на находке detekt.
  standards {
      coverageMinBound = 0
  }
  ```
  `kmp-violation/src/androidMain/kotlin/sample/Names.kt`:
  ```kotlin
  package sample

  internal fun trimmed(names: List<String>): List<String> {
      return names.map { it.trim() }
  }
  ```
  `FindFailedCheckLines.kt` — после `findCheckOutcome` (помощник теста, без него спека не компилируется):
  ```kotlin

  // Исключение KT-TEST-6: исходы задач — в результате прогона TestKit; тест сравнивает исходы нужных задач списком,
  // null — задачи нет в графе check.
  internal fun findCheckOutcomes(fixture: String, paths: List<String>): List<TaskOutcome?> {
      val project = File(System.getProperty(FIXTURES), fixture)
      val result = checkRunner(project).build()
      return paths.map { path -> result.task(path)?.outcome }
  }
  ```
  `StandardsKotlinPluginSpecData.kt` — импорт `org.gradle.testkit.runner.TaskOutcome` и в конец:
  ```kotlin

  fun makeKmpCheckTaskPaths(): List<String> {
      return listOf(
          ":detektMainDesktop",
          ":detektMainAndroid",
          ":koverVerify",
          ":detekt",
      )
  }

  fun makeKmpCleanOutcomes(): List<TaskOutcome?> {
      return listOf(
          TaskOutcome.SUCCESS,
          TaskOutcome.SUCCESS,
          TaskOutcome.SUCCESS,
          null,
      )
  }

  fun makeKmpViolationFindings(): List<String> {
      return listOf(
          "e: /src/androidMain/kotlin/sample/Names.kt:4:22 KT-FUN-6. Лямбда с неявным it: назовите параметр (`{ item -> … }`). [NoImplicitIt]",
      )
  }
  ```
  `StandardsKotlinPluginSpec.kt` — набор `clean`/`kmp-clean` из задачи 3 заменить (у `kmp-clean` теперь своя проверка — один случай, `withGivens` не нужен):
  ```kotlin
      shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture = "clean") }

      shouldReturnTest(makeKmpCleanOutcomes()) {
          findCheckOutcomes(fixture = "kmp-clean", paths = makeKmpCheckTaskPaths())
      }
  ```
  после случая `kmp-no-jvm-target`:
  ```kotlin
          case(
              arg1 = makeKmpViolationFindings(),
              arg2 = "kmp-violation",
              arg3 = ".kt:",
          ),
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падают два теста: `kmp-clean` — `expected:<[SUCCESS, SUCCESS, SUCCESS, null]> but was:<[null, null, SUCCESS, NO_SOURCE]>` (в `check` простой `detekt`, задач целей нет); `образец: kmp-violation` — `UnexpectedBuildSuccess: Unexpected build execution success`
- [x] 3. Минимальный код.
  `MultiplatformTargets.kt` — импорты добавить:
  ```kotlin
  import org.gradle.api.Task
  import org.gradle.api.tasks.TaskProvider
  import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
  ```
  константа — над `JVM_PLATFORMS`:
  ```kotlin
  private const val DETEKT_TASK = "detekt"
  ```
  после `hasJvmTarget`:
  ```kotlin

      // check — detekt с анализом типов каждой компиляции цели JVM или Android: detektMainDesktop, detektMainAndroid.
      // detekt регистрирует задачу на каждую такую компиляцию (DetektKmpJvmCompilations.kt) — те же цели, что здесь.
      fun dependCheckOnDetekt(check: TaskProvider<Task>) {
          findJvmTargets().configureEach { target ->
              target.compilations
                  .configureEach { compilation -> addDetekt(check, compilation) }
          }
      }
  ```
  после `findJvmTargets`:
  ```kotlin

      // Имя задачи — как у detekt (SharedTasks.kt): компиляция + цель.
      private fun addDetekt(check: TaskProvider<Task>, compilation: KotlinCompilation<*>) {
          val target = compilation.target
              .name
              .replaceFirstChar { char -> char.uppercase() }
          val variant = compilation.name + target
          val suffix = variant.replaceFirstChar { char -> char.uppercase() }
          check.configure { task -> task.dependsOn(DETEKT_TASK + suffix) }
      }
  ```
  `StandardsKotlinPlugin.kt` — `applyDetekt`, в конец (после `addProvider(DETEKT_PLUGINS, ktlintWrapper)`):
  ```kotlin
          // Простой detekt — без анализа типов, а в KMP ещё и NO-SOURCE: check его не ждёт.
          project.tasks
              .named(CHECK) { check -> removePlainDetekt(check) }
  ```
  `applyJvmStandards` — вызов `dependOnTypedDetekt` заменить:
  ```kotlin
          // NamedArguments и NamedLiteralArgument работают только с анализом типов: check — detektMain и detektTest.
          project.tasks
              .named(CHECK) { check -> check.dependsOn(DETEKT_MAIN, DETEKT_TEST) }
  ```
  `applyMultiplatformStandards` — целиком:
  ```kotlin
      private fun applyMultiplatformStandards(project: Project, standards: StandardsExtension) {
          applyDetekt(project)
          val check = project.tasks
              .named(CHECK)
          MultiplatformTargets(project).dependCheckOnDetekt(check)
          applyKover(project, standards)
      }
  ```
  `dependOnTypedDetekt` (:109-114) — заменить (зависимости от `detektMain`/`detektTest` — в `applyJvmStandards`):
  ```kotlin
      private fun removePlainDetekt(check: Task) {
          val dependencies = check.dependsOn
              .filterNot { dependency -> (dependency as? TaskProvider<*>)?.name == PLAIN_DETEKT }
          check.setDependsOn(dependencies)
      }
  ```
  Функций в плагине — 10: `apply`, `checkSetup`, `applyJvmStandards`, `applyMultiplatformStandards`, `applyDetekt`, `applyKover`, `addCoverageRule`, `removePlainDetekt`, `getConfigText`, `findRulesJar`.
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе
- [x] 7. `FindFailedCheckLines.kt` — `checkRunner` перезапускает задачи образца:
  ```kotlin
  private const val RERUN_TASKS = "--rerun-tasks"
  ```
  ```kotlin
  // --rerun-tasks: TestKit собирает образец на месте, build/ остаётся от прошлого прогона — без флага задачи
  // образца UP_TO_DATE и исходы SUCCESS в тестах не сходятся.
  private fun checkRunner(project: File): GradleRunner {
      return GradleRunner.create()
          .withProjectDir(project)
          .withPluginClasspath()
          .withArguments(CHECK, RERUN_TASKS)
  }
  ```
- [x] 8. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*' --rerun` дважды подряд — оба раза `BUILD SUCCESSFUL`
- [x] 9. Коммит

### Приёмка
- [x] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [x] Что даёт этот PR — проверено: в графе `check` у `kmp-clean` — `detektMainDesktop`, `detektMainAndroid`, `koverVerify`, без простого `detekt`; `kmp-violation` падает находкой `androidMain` на `detektMainAndroid`
- [x] Крайние случаи обработаны: JVM-фикстуры прежние — `check` по-прежнему ждёт `detektMain` и `detektTest`, без простого `detekt`

## PR 4: у каждой задачи detekt цели свой бейзлайн
**Объём:** `MultiplatformTargets.kt`, `FindFailedCheckLines.kt`, `StandardsKotlinPluginSpec.kt` + данные, фикстура `kmp-clean` (3 файла: новые `Names.kt`, бейзлайн, комментарий в `build.gradle.kts`), `README.md`; ≈ 8 файлов

### Задача 5: бейзлайн `detekt-baseline-<компиляция><Цель>.xml`
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/MultiplatformTargets.kt` — `setBaseline`, `setExistingBaseline`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — `findCreatedBaselines`, `checkRunner` → `createRunner(project, task)`
- Изменить: `StandardsKotlinPluginSpec.kt`, `StandardsKotlinPluginSpecData.kt` — созданный бейзлайн
- Изменить: `gradle-plugin/conventions/src/test/fixtures/kmp-clean/build.gradle.kts` — комментарий
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-clean/src/androidMain/kotlin/sample/Names.kt`, `detekt-baseline-mainAndroid.xml` — находка `androidMain` в бейзлайне цели

- [x] 1. Падающий тест.
  `kmp-clean/src/androidMain/kotlin/sample/Names.kt`:
  ```kotlin
  package sample

  internal fun trimmed(names: List<String>): List<String> {
      return names.map { it.trim() }
  }
  ```
  `kmp-clean/detekt-baseline-mainAndroid.xml` (ID — из спайка `detektBaselineMainAndroid`):
  ```xml
  <?xml version="1.0" ?>
  <SmellBaseline>
    <ManuallySuppressedIssues/>
    <CurrentIssues>
      <ID>NoImplicitIt:Names.kt:{ it.trim() }</ID>
    </CurrentIssues>
  </SmellBaseline>
  ```
  `kmp-clean/build.gradle.kts` — комментарий над `kotlin {`:
  ```kotlin
  // KMP-модуль с целями JVM и Android: check проходит; находку androidMain держит бейзлайн своей задачи —
  // detekt-baseline-mainAndroid.xml.
  ```
  `FindFailedCheckLines.kt` — импорт `kotlin.io.path.createTempDirectory`, константа и функции; `checkRunner(project)` (:28-33) заменить на `createRunner(project, task)`, вызовы — `createRunner(project, CHECK)`:
  ```kotlin
  private const val BASELINE_PREFIX = "detekt-baseline"
  ```
  ```kotlin

  // Исключение KT-TEST-6: задача пишет бейзлайн в папку проекта — образец копируется во временную папку, чтобы
  // не менять исходники теста; тест сравнивает имена созданных файлов бейзлайна.
  internal fun findCreatedBaselines(fixture: String, task: String): List<String> {
      val project = createTempDirectory(prefix = fixture).toFile()
      File(System.getProperty(FIXTURES), fixture).copyRecursively(target = project)
      createRunner(project, task).build()
      return project.listFiles()
          .orEmpty()
          .map { file -> file.name }
          .filter { name -> name.startsWith(BASELINE_PREFIX) }
          .sorted()
  }
  ```
  ```kotlin
  private fun createRunner(project: File, task: String): GradleRunner {
      return GradleRunner.create()
          .withProjectDir(project)
          .withPluginClasspath()
          .withArguments(task)
  }
  ```
  `StandardsKotlinPluginSpecData.kt` — в конец:
  ```kotlin

  fun makeTargetBaselines(): List<String> {
      return listOf("detekt-baseline-mainAndroid.xml")
  }
  ```
  `StandardsKotlinPluginSpec.kt` — после теста исходов `kmp-clean`:
  ```kotlin

      shouldReturnTest(makeTargetBaselines()) {
          findCreatedBaselines(fixture = "kmp-violation", task = "detektBaselineMainAndroid")
      }
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падают два теста: исходы `kmp-clean` — `UnexpectedBuildFailure` с находкой `NoImplicitIt` в `detektMainAndroid` (бейзлайн цели не подключён); созданный бейзлайн — `expected:<["detekt-baseline-mainAndroid.xml"]> but was:<["detekt-baseline-main.xml"]>`
- [x] 3. Минимальный код в `MultiplatformTargets.kt`.
  Импорты добавить:
  ```kotlin
  import dev.detekt.gradle.Detekt
  import dev.detekt.gradle.DetektCreateBaselineTask
  import java.io.File
  ```
  Константы — после `DETEKT_TASK`:
  ```kotlin
  private const val DETEKT_BASELINE_TASK = "detektBaseline"
  private const val TARGET_BASELINE = "detekt-baseline-%s.xml"
  ```
  `addDetekt` — последней строкой:
  ```kotlin
          setBaseline(variant, suffix)
  ```
  после `addDetekt`:
  ```kotlin

      // Бейзлайн — свой на задачу: по умолчанию detekt берёт detekt-baseline-<компиляция>.xml без цели,
      // и цели перезаписывают один файл.
      private fun setBaseline(variant: String, suffix: String) {
          val baseline = project.file(TARGET_BASELINE.format(variant))
          project.tasks
              .withType(Detekt::class.java)
              .named { name -> name == DETEKT_TASK + suffix }
              .configureEach { detekt -> setExistingBaseline(detekt, baseline) }
          project.tasks
              .withType(DetektCreateBaselineTask::class.java)
              .named { name -> name == DETEKT_BASELINE_TASK + suffix }
              .configureEach { task ->
                  task.baseline
                      .set(baseline)
              }
      }

      // Отсутствующий файл detekt не принимает как бейзлайн: передаётся, только если он есть.
      private fun setExistingBaseline(detekt: Detekt, baseline: File) {
          val existing = project.provider { baseline.takeIf { file -> file.exists() } }
          val file = project.layout
              .file(existing)
          detekt.baseline
              .set(file)
      }
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: README — подключение к KMP
- Изменить: `README.md:138-143` — примеры JVM и KMP, бейзлайн на задачу

Тест: не применим — текст документации; проверки языка — не применимы.

- [x] 1. `README.md:138-143` — блок от «`build.gradle.kts` модуля:» до закрывающей `}` примера заменить на:
  ```markdown
  `build.gradle.kts` модуля на JVM:

      plugins {
          id("org.jetbrains.kotlin.jvm") version "<версия Kotlin>"
          id("standards.kotlin") version "<версия выпуска>"
      }

  Модуль Kotlin Multiplatform — с целью JVM или Android, без неё ошибка конфигурации:

      plugins {
          id("org.jetbrains.kotlin.multiplatform") version "<версия Kotlin>"
          id("com.android.kotlin.multiplatform.library") version "<версия AGP>"
          id("standards.kotlin") version "<версия выпуска>"
      }

      kotlin {
          jvm("desktop")
          android {
              namespace = "<пакет>"
              compileSdk = <версия SDK>
          }
      }

  В KMP detekt с анализом типов работает на каждой компиляции целей JVM и Android: `check` зависит от
  `detektMainDesktop`, `detektTestDesktop`, `detektMainAndroid`, с host-тестами Android — ещё `detektHostTestAndroid`.
  Бейзлайн — свой у каждой задачи: `detekt-baseline-mainDesktop.xml`, `-testDesktop.xml`, `-mainAndroid.xml`,
  `-hostTestAndroid.xml`; в общем `detekt-baseline-main.xml` цели перезаписывали бы находки друг друга. Нарушение в
  `commonMain` попадает в отчёт и бейзлайн каждой цели. Порог покрытия — общий `koverVerify` по всем целям:
  непокрытый код `androidMain` снижает замер.
  ```
- [x] 2. Коммит

### Приёмка
- [x] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [x] Что даёт этот PR — проверено: находка `androidMain` в `detekt-baseline-mainAndroid.xml` не роняет `check`; `detektBaselineMainAndroid` создаёт `detekt-baseline-mainAndroid.xml`
- [x] Крайние случаи обработаны: `detekt-baseline-mainDesktop.xml` нет — `detektMainDesktop` не падает (`kmp-clean`)
- [x] Последний блок: критерии цели из «Обзора» — по пунктам
- [x] Документация: `README.md` — примеры JVM и KMP, бейзлайн на задачу

## Открыто
- Есть ли Android SDK с платформой `android-36` на `ubuntu-latest` — ассистент — CI блока PR 2; нет — шаг установки в `.github/workflows/check.yml` с пользователем
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: в KMP-модуле другого проекта с целями `jvm("desktop")` и Android-KMP подключить выпуск `standards.kotlin` → `./gradlew check` проходит; `./gradlew detektBaselineMainAndroid` создаёт `detekt-baseline-mainAndroid.xml`.

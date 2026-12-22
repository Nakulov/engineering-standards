# Android-модули со встроенным Kotlin подключают `standards.kotlin`

**Цель:** модуль `com.android.application` или `com.android.library` на AGP 9 подключает `standards.kotlin` без плагина Kotlin и проверяется стандартом во всех вариантах сборки.
**Архитектура:** плагин реагирует на два id Android и вызывает готовую ветку `applyJvmStandards`: detekt даёт в таком модуле те же сводные `detektMain` и `detektTest`. Отключённый встроенный Kotlin распознаётся по отсутствию расширения `kotlin` и даёт понятную ошибку.
**Стек:** Kotlin 2.4.21 (код плагина — `languageVersion` 2.2), AGP 9.4.1, detekt 2.0.0-alpha.6, Kover 0.9.11, Gradle TestKit, KotestKit.

---

## Ограничения
- Не входит: `kotlin("android")` на AGP 8, `com.android.test`, `com.android.dynamic-feature` — модулей с такой потребностью нет (груминг).
- Плагин стандарта Kotlin сам не применяет — `StandardsKotlinPlugin.kt:37`.
- Поведение в модулях JVM и KMP не меняется.
- Код плагина — в пределах Kotlin 2.2: `gradle-plugin/conventions/build.gradle.kts`, `languageVersion`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: подключение `standards.kotlin` к Android-модулю со встроенным Kotlin AGP 9.
- Какую проблему решает, что даёт: сейчас сборка такого модуля падает на конфигурации, и стандарт в нём не подключить.
- Как встраивается: два новых `withPlugin` рядом с ветками JVM и KMP, проверка настройки — в том же `checkSetup`.
- Критерии цели:
  - в чистом Android-модуле `check` проходит и запускает `detektDebug`, `detektRelease`, `detektTest`, `koverVerify`, простой `detekt` — нет;
  - нарушение только в `src/release` роняет `check`;
  - бейзлайн — свой у варианта: `detekt-baseline-release.xml`;
  - `android.builtInKotlin=false` — ошибка конфигурации с подсказкой;
  - README показывает подключение Android-модуля.

## Контекст
- Задействованные файлы:
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:32,43,54,73` — список плагинов Kotlin, подключение веток, проверка настройки, ветка JVM
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt:4` — текст ошибки «нет Kotlin»
  - `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — готовые `findCheckOutcomes`, `findFailedCheckLines`, `findCreatedBaselines`: вызываем, не меняем
- Паттерны: образец — папка в `gradle-plugin/conventions/src/test/fixtures/`, случай — строка `case` в `StandardsKotlinPluginSpec.kt`.
- Опыт (копия `gradle-plugin/` во временной папке, AGP 9.4.1):
  - со встроенным Kotlin есть расширение `kotlin` (`KotlinAndroidProjectExtension`), при `android.builtInKotlin=false` его нет; `pluginManager.hasPlugin("com.android.built-in-kotlin")` — `false` в обоих случаях, для проверки не годится;
  - без проверки отключённый Kotlin даёт непонятное «Task with name 'detektTest' not found»;
  - приложению нужен `src/main/AndroidManifest.xml`, иначе падает `processDebugMainManifest`; библиотеке — нет.
- Образец `StandardsKotlinPluginSpec.kt:16-34` нарушает KT-KIT-7 (однотипные случаи отдельными тестами), пишем по банку: эти пять тестов и новые случаи Android — в двух `withGivens`.
- Образец `StandardsKotlinPluginSpecData.kt` нарушает KT-FMT-12 (строки длиннее 120), пишем по банку: новая длинная строка разбита, старые не трогаем.
- Образцы `StandardsKotlinPluginSpec.kt` и `StandardsKotlinPluginSpecData.kt` нарушают KT-CLASS-3 (повторы `".kt:"` и путей задач), пишем по банку: повторы, которые продолжил бы новый код, — в константы.
- Модуль с `kotlin("android")` проверку настройки проходит (есть id Android и расширение `kotlin`), ошибки нет: режим не проверен, README говорит об этом (решение пользователя на ревью плана).
- Зависимости: Android SDK с платформой 36 (`ANDROID_HOME`), `google()` и AGP на `testPluginClasspath` уже подключены для KMP.
- Модули `gradle-plugin/` сами detekt не проверяются: в них `check` — это тесты. Стиль нового кода — глазами по банку.

## Структура файлов
Подключение Android-модуля:
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:32` — подключает стандарт к модулю
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt:10` — случаи Android
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpecData.kt:105` — ожидаемые значения Android
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-clean/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/main/AndroidManifest.xml`, `src/main/kotlin/sample/Greeting.kt` — приложение без нарушений
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-violation/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `src/release/kotlin/sample/Names.kt` — библиотека с нарушением в `release`

Ошибка настройки:
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt:4` — текст ошибки «нет Kotlin»
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindMissingSetupSpecData.kt:4` — ожидаемый текст
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-no-kotlin/` — `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` — библиотека с отключённым Kotlin

Документация:
- Изменить: `README.md:186` — подключение Android-модуля

≈ 18 файлов → один PR.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — только встроенный Kotlin AGP 9.
- Решения:
  - `check` ждёт `detektMain` и `detektTest` — все варианты сборки; готовая ветка JVM, новых классов нет.
  - Kotlin есть, если применён поддерживаемый плагин и есть расширение `kotlin`. Одного расширения мало: у `com.android.dynamic-feature` оно тоже может быть, а ветки для него нет — `check` молча остался бы пустым.
  - Нарушение образца — в `src/release`: одна находка и доказательство, что проверяется не только `debug`.
- Как вписывается в систему: ветки JVM и KMP прежние.
- Обратная совместимость: нужна — модули JVM и KMP подключены в проектах; меняется только текст ошибки «нет Kotlin».
- Запасной: нет — подход проверен опытом.
- Отклонено: `kotlin("android")` на AGP 8 — нужны образцы на второй версии AGP, модуля с такой потребностью нет.
- Отклонено: проверять только `debug` — `src/release` молча не проверяется, с flavors нужен свой выбор варианта.

## Технические детали
- Поток обработки: `withPlugin("com.android.…")` → `applyJvmStandards` → detekt и Kover; в `afterEvaluate` — `checkSetup`, раньше графа задач.
- Находка из `src/main` печатается и попадает в бейзлайн каждого варианта: `detekt-baseline-debug.xml`, `detekt-baseline-release.xml`.
- Порог Kover — один на модуль, по всем вариантам.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: Android-модуль со встроенным Kotlin проверяется стандартом
  - [x] Задача 1: Android-модуль подключает стандарт
  - [ ] Задача 2: Отключённый встроенный Kotlin — понятная ошибка
  - [ ] Задача 3: README показывает подключение Android-модуля
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- После выпуска — Nakulov/android-arch#271: подключить `standards.kotlin` к `sample/app-android`

Требования → задачи: состав `check`, находка в `release`, бейзлайн варианта → задача 1; понятная ошибка → задача 2; README → задача 3.

## PR 1: Android-модуль со встроенным Kotlin проверяется стандартом
**Объём:** `gradle-plugin/conventions/` — плагин, спеки, образцы; `README.md` — подключение; ≈ 18 файлов

### Задача 1: Android-модуль подключает стандарт
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt:32` — два id Android
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt:10` — случаи Android
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpecData.kt:105` — ожидаемые значения
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-clean/` — приложение без нарушений
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-violation/` — библиотека с нарушением в `release`

- [x] 1. Падающий тест: состав `check`, находка в `release`, бейзлайн варианта

  `gradle-plugin/conventions/src/test/fixtures/android-clean/build.gradle.kts`:
  ```kotlin
  plugins {
      id("com.android.application")
      id("standards.kotlin")
  }

  // Приложение на встроенном Kotlin AGP 9, без плагина Kotlin: check проходит и анализирует оба варианта сборки.
  android {
      namespace = "sample.clean"
      compileSdk = 36
      defaultConfig {
          minSdk = 23
      }
  }

  // Тестов в образце нет: порог 0 — образец проверяет состав check, а не покрытие.
  standards {
      coverageMinBound = 0
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-clean/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          google()
          mavenCentral()
      }
  }

  rootProject.name = "android-clean"
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-clean/gradle.properties`:
  ```properties
  # Память демона TestKit: detekt с анализом типов Android-модуля с памятью по умолчанию падает с Metaspace.
  org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=1g
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-clean/src/main/AndroidManifest.xml`:
  ```xml
  <?xml version="1.0" encoding="utf-8"?>
  <manifest />
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-clean/src/main/kotlin/sample/Greeting.kt`:
  ```kotlin
  package sample

  internal fun greeting(name: String): String {
      return "Привет, $name"
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-violation/build.gradle.kts`:
  ```kotlin
  plugins {
      id("com.android.library")
      id("standards.kotlin")
  }

  // Нарушение только в src/release: check падает на detektRelease — анализируется не только debug.
  android {
      namespace = "sample.violation"
      compileSdk = 36
      defaultConfig {
          minSdk = 23
      }
  }

  // Тестов в образце нет: порог 0, чтобы check падал только на находке detekt.
  standards {
      coverageMinBound = 0
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-violation/settings.gradle.kts` — как у `android-clean`, последняя строка:
  ```kotlin
  rootProject.name = "android-violation"
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-violation/gradle.properties` — как у `android-clean`.

  `gradle-plugin/conventions/src/test/fixtures/android-violation/src/release/kotlin/sample/Names.kt`:
  ```kotlin
  package sample

  internal fun trimmed(names: List<String>): List<String> {
      return names.map { it.trim() }
  }
  ```

  `StandardsKotlinPluginSpec.kt` — константы под `KMP_VIOLATION`:
  ```kotlin
  private const val CLEAN = "clean"
  private const val KMP_DESKTOP = "kmp-desktop"
  private const val ANDROID_VIOLATION = "android-violation"
  private const val KT_LINE_MARK = ".kt:"
  ```
  В двух существующих случаях (`violation`, `KMP_VIOLATION`) `arg3 = ".kt:"` → `arg3 = KT_LINE_MARK`.

  `StandardsKotlinPluginSpec.kt:14-34` — вместо шести тестов от `findCheckOutcome` до `detektBaselineMainDesktop`:
  ```kotlin
      shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(CLEAN) }

      withGivens(
          nameFn = { case -> "состав check: ${case.arg2}" },
          case(
              arg1 = makeJvmCleanOutcomes(),
              arg2 = CLEAN,
              arg3 = makeJvmCheckTaskPaths(),
          ),
          case(
              arg1 = makeKmpCleanOutcomes(),
              arg2 = "kmp-clean",
              arg3 = makeKmpCheckTaskPaths(),
          ),
          case(
              arg1 = makeDesktopCleanOutcomes(),
              arg2 = KMP_DESKTOP,
              arg3 = makeDesktopCheckTaskPaths(),
          ),
          case(
              arg1 = makeAndroidCleanOutcomes(),
              arg2 = "android-clean",
              arg3 = makeAndroidCheckTaskPaths(),
          ),
      ) { expected, fixture, paths ->
          shouldReturnTest(expected) { findCheckOutcomes(fixture, paths) }
      }

      withGivens(
          nameFn = { case -> "бейзлайн: ${case.arg3}" },
          case(
              arg1 = makeTargetBaselines(),
              arg2 = KMP_VIOLATION,
              arg3 = "detektBaselineMainAndroid",
          ),
          case(
              arg1 = makeDesktopBaselines(),
              arg2 = KMP_DESKTOP,
              arg3 = "detektBaselineMainDesktop",
          ),
          case(
              arg1 = makeReleaseBaselines(),
              arg2 = ANDROID_VIOLATION,
              arg3 = "detektBaselineRelease",
          ),
      ) { expected, fixture, task ->
          shouldReturnTest(expected) { findCreatedBaselines(fixture, task) }
      }
  ```

  `StandardsKotlinPluginSpec.kt` — в последний `withGivens`, после случая `KMP_VIOLATION`:
  ```kotlin
          case(
              arg1 = makeAndroidViolationFindings(),
              arg2 = ANDROID_VIOLATION,
              arg3 = KT_LINE_MARK,
          ),
  ```

  `StandardsKotlinPluginSpecData.kt` — константы под `CLOCK_FINDING`:
  ```kotlin
  private const val DETEKT_MAIN_DESKTOP_PATH = ":detektMainDesktop"
  private const val DETEKT_TEST_PATH = ":detektTest"
  private const val KOVER_VERIFY_PATH = ":koverVerify"
  private const val PLAIN_DETEKT_PATH = ":detekt"
  ```

  `StandardsKotlinPluginSpecData.kt` — три существующие функции, повторы — константами:
  ```kotlin
  fun makeKmpCheckTaskPaths(): List<String> {
      return listOf(
          DETEKT_MAIN_DESKTOP_PATH,
          ":detektTestDesktop",
          ":detektMainAndroid",
          KOVER_VERIFY_PATH,
          PLAIN_DETEKT_PATH,
      )
  }

  fun makeJvmCheckTaskPaths(): List<String> {
      return listOf(
          ":detektMain",
          DETEKT_TEST_PATH,
          KOVER_VERIFY_PATH,
          PLAIN_DETEKT_PATH,
      )
  }

  fun makeDesktopCheckTaskPaths(): List<String> {
      return listOf(
          DETEKT_MAIN_DESKTOP_PATH,
          KOVER_VERIFY_PATH,
          PLAIN_DETEKT_PATH,
      )
  }
  ```

  `StandardsKotlinPluginSpecData.kt` — в конец файла:
  ```kotlin
  fun makeAndroidCheckTaskPaths(): List<String> {
      return listOf(
          ":detektDebug",
          ":detektRelease",
          DETEKT_TEST_PATH,
          KOVER_VERIFY_PATH,
          PLAIN_DETEKT_PATH,
      )
  }

  // detektTest — сводная задача вариантов: тестов в образце нет, поэтому UP_TO_DATE.
  fun makeAndroidCleanOutcomes(): List<TaskOutcome?> {
      return listOf(
          TaskOutcome.SUCCESS,
          TaskOutcome.SUCCESS,
          TaskOutcome.UP_TO_DATE,
          TaskOutcome.SUCCESS,
          null,
      )
  }

  fun makeAndroidViolationFindings(): List<String> {
      return listOf(
          "e: /src/release/kotlin/sample/Names.kt:4:22 KT-FUN-6. Лямбда с неявным it: " +
              "назовите параметр (`{ item -> … }`). [NoImplicitIt]",
      )
  }

  fun makeReleaseBaselines(): List<String> {
      return listOf("detekt-baseline-release.xml")
  }
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падают три случая Android: у `android-clean` и бейзлайна сборка образца падает с «standards.kotlin требует kotlin("jvm") или kotlin("multiplatform")», у `android-violation` вместо находки — пустой список
- [x] 3. Минимальный код: плагин реагирует на два id Android

  `StandardsKotlinPlugin.kt:32` — вместо `KOTLIN_PLUGINS`:
  ```kotlin
  private const val ANDROID_APPLICATION = "com.android.application"
  private const val ANDROID_LIBRARY = "com.android.library"

  private val SUPPORTED_PLUGINS = listOf(
      KOTLIN_JVM,
      KOTLIN_MULTIPLATFORM,
      ANDROID_APPLICATION,
      ANDROID_LIBRARY,
  )
  ```
  Пустой строки между `DETEKT_TEST` и `ANDROID_APPLICATION` нет.

  `StandardsKotlinPlugin.kt:38-39` — две последние строки KDoc:
  ```kotlin
   * Подключается к `kotlin("jvm")`, `kotlin("multiplatform")` или к `com.android.application` и `com.android.library`
   * со встроенным Kotlin AGP 9; в KMP нужна цель JVM или Android.
   * Без Kotlin, без такой цели или без порога `standards { coverageMinBound }` — ошибка конфигурации.
  ```

  `StandardsKotlinPlugin.kt:49` — в `apply`, между ветками JVM и KMP:
  ```kotlin
          // Встроенный Kotlin AGP 9 даёт те же detektMain и detektTest, что kotlin("jvm"): в них — все варианты сборки.
          project.pluginManager
              .withPlugin(ANDROID_APPLICATION) { _ -> applyJvmStandards(project, standards) }
          project.pluginManager
              .withPlugin(ANDROID_LIBRARY) { _ -> applyJvmStandards(project, standards) }
  ```

  `StandardsKotlinPlugin.kt:55` — в `checkSetup`:
  ```kotlin
          val hasKotlin = SUPPORTED_PLUGINS.any { id ->
              project.pluginManager
                  .hasPlugin(id)
          }
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: Отключённый встроенный Kotlin — понятная ошибка
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt` — проверка расширения `kotlin` в `checkSetup`
- Изменить: `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/FindMissingSetup.kt:4` — текст ошибки
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindMissingSetupSpecData.kt:4` — ожидаемый текст
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt` — случай `android-no-kotlin`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpecData.kt` — ожидаемый вывод
- Создать: `gradle-plugin/conventions/src/test/fixtures/android-no-kotlin/` — библиотека с отключённым Kotlin

- [ ] 1. Падающий тест: Android-модуль с `android.builtInKotlin=false`

  `gradle-plugin/conventions/src/test/fixtures/android-no-kotlin/build.gradle.kts`:
  ```kotlin
  plugins {
      id("com.android.library")
      id("standards.kotlin")
  }

  // Встроенный Kotlin отключён в gradle.properties: плагин называет причину, а не падает на ненайденной detektTest.
  android {
      namespace = "sample.nokotlin"
      compileSdk = 36
      defaultConfig {
          minSdk = 23
      }
  }

  standards {
      coverageMinBound = 0
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-no-kotlin/settings.gradle.kts` — как у `android-clean`, последняя строка:
  ```kotlin
  rootProject.name = "android-no-kotlin"
  ```

  `gradle-plugin/conventions/src/test/fixtures/android-no-kotlin/gradle.properties`:
  ```properties
  android.builtInKotlin=false
  ```

  `FindMissingSetupSpecData.kt:4` — вместо `NO_KOTLIN_ERROR`:
  ```kotlin
  const val NO_KOTLIN_ERROR = "standards.kotlin требует Kotlin: примените в plugins " +
      "kotlin(\"jvm\"), kotlin(\"multiplatform\") или com.android.application / com.android.library " +
      "на AGP 9 без android.builtInKotlin=false."
  ```

  `StandardsKotlinPluginSpecData.kt` — в конец файла:
  ```kotlin
  fun makeNoKotlinOutput(): List<String> {
      return listOf("> $NO_KOTLIN_ERROR")
  }
  ```

  `StandardsKotlinPluginSpec.kt` — в последний `withGivens`, после случая `ANDROID_VIOLATION`:
  ```kotlin
          case(
              arg1 = makeNoKotlinOutput(),
              arg2 = "android-no-kotlin",
              arg3 = "standards.kotlin требует",
          ),
  ```
- [ ] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*' --tests '*FindMissingSetupSpec*'` — падают два случая: `android-no-kotlin` — вместо ошибки плагина пустой список (сборка образца падает на «Task with name 'detektTest' not found»); `FindMissingSetupSpec` — прежний текст ошибки
- [ ] 3. Минимальный код: Kotlin есть, только если есть расширение `kotlin`

  `StandardsKotlinPlugin.kt` — константа под `ANDROID_LIBRARY`:
  ```kotlin
  private const val KOTLIN_EXTENSION = "kotlin"
  ```

  `StandardsKotlinPlugin.kt` — в `checkSetup` вместо `val hasKotlin = …`:
  ```kotlin
          val hasSupportedPlugin = SUPPORTED_PLUGINS.any { id ->
              project.pluginManager
                  .hasPlugin(id)
          }
          // android.builtInKotlin=false: плагин Android есть, Kotlin нет — нет и расширения kotlin.
          val hasKotlinExtension = project.extensions
              .findByName(KOTLIN_EXTENSION) != null
          val hasKotlin = hasSupportedPlugin && hasKotlinExtension
  ```

  `FindMissingSetup.kt:4` — вместо `NO_KOTLIN`:
  ```kotlin
  private const val NO_KOTLIN = "$PLUGIN_ID требует Kotlin: примените в plugins " +
      "kotlin(\"jvm\"), kotlin(\"multiplatform\") или com.android.application / com.android.library " +
      "на AGP 9 без android.builtInKotlin=false."
  ```
- [ ] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*' --tests '*FindMissingSetupSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Задача 3: README показывает подключение Android-модуля
- Изменить: `README.md:186` — раздел про Android после абзацев о KMP; `README.md:204` — образцы с Android

Тест: не применим — документация без логики; проверки языка — тоже не применимы.

- [ ] 1. Вставить после абзаца, который заканчивается «непокрытый код `androidMain` снижает замер.» (`README.md:186`):
  ````markdown
  Модуль Android на AGP 9 — `com.android.application` или `com.android.library` со встроенным Kotlin, без плагина Kotlin:

      plugins {
          id("com.android.library") version "<версия AGP>"
          id("standards.kotlin") version "<версия выпуска>"
      }

  `check` зависит от `detektMain` и `detektTest` — в них все варианты сборки: `detektDebug`, `detektRelease` и их тесты.
  Бейзлайн — свой у каждого варианта: `detekt-baseline-debug.xml`, `detekt-baseline-release.xml`; нарушение в `src/main`
  попадает в оба. Порог покрытия — общий `koverVerify` по всем вариантам. С `android.builtInKotlin=false` — ошибка
  конфигурации; `kotlin("android")` на AGP 8 не проверялся.
  ````
- [ ] 2. В `README.md:204` заменить «Тесты плагина собирают образцы с целью Android:» на «Тесты плагина собирают образцы Android и KMP с целью Android:», переносы абзаца — до 120 символов
- [ ] 3. Коммит

### Приёмка
- [ ] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: Android-модуль со встроенным Kotlin проверяется стандартом
- [ ] Крайние случаи обработаны: нарушение только в `release`, отключённый встроенный Kotlin, модули JVM и KMP без изменений
- [ ] Критерии цели из «Обзора» — по пунктам
- [ ] Документация: `README.md`, раздел «Плагин Gradle `standards.kotlin`»

## Открыто
- Нет

## После завершения
- Ручная проверка после выпуска (Nakulov/android-arch#271): в `sample/app-android` подключить `standards.kotlin` новой версии с порогом 0, запустить `check` модуля — `detektDebug`, `detektRelease` и `koverVerify` выполняются, находки — настоящие нарушения, а не ошибка конфигурации.

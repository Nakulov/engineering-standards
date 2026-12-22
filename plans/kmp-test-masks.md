# Маски тестов покрывают source set'ы KMP

**Цель:** правила и исключения стандарта для тестов действуют и в source set'ах KMP (`src/commonTest`, `src/desktopTest`, `src/androidHostTest`).
**Архитектура:** маска тестов в `detekt.yml` — одна, с привязкой к `src`, пять правил берут её через YAML-якорь. В `.editorconfig` и его шаблоне для проектов — две секции с теми же путями. Поведение проверяют два новых проекта-образца KMP.
**Стек:** detekt 2.0.0-alpha.6 с обёрткой ktlint, Gradle TestKit, KotestKit.

---

## Ограничения
- Не трогать: `gradle-plugin/detekt-rules/` — правила верны, ошибка в масках.
- Не трогать: `gradle-plugin/conventions/src/main/kotlin/` — плагин только передаёт `detekt.yml`.
- Не трогать: репозиторий android-arch — локальный обход там убирают после обновления стандарта.
- В образцах вместо Kotest и MockK — свои `BehaviorSpec` и `every`: правила узнают их по короткому имени (`FindSpecSuperType.kt:6`, `StubsInMockBlock.kt:18`).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: маска `['**/src/test/**', '**/src/*Test/**']` вместо `**/test/**` в `detekt.yml`; те же пути в `.editorconfig` и `templates/project/editorconfig`.
- Какую проблему решает, что даёт: спека KMP `class … : BehaviorSpec({` одной строкой больше не роняет detekt (#431); `BehaviorSpecOnly`, `SpecDataContent`, `StubsInMockBlock` проверяют тесты KMP (#432); пакет `test` в основном коде не считается тестами.
- Как встраивается: проекты получают `detekt.yml` вместе с плагином `standards.kotlin`, `.editorconfig` — через `setup` из `templates/project/editorconfig` (`scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/FileFacts.kt:32`).
- Критерии цели:
  - образцы `kmp-tests-clean` и `kmp-tests-violation` падают на старой маске и проходят на новой;
  - `.editorconfig` и `templates/project/editorconfig` совпадают, в обоих — секции `src/test` и `src/*Test`;
  - PR закрывает #431 и #432.

## Контекст
- Задействованные файлы:
  - `gradle-plugin/conventions/src/main/resources/standards/detekt.yml` — конфиг detekt стандарта; маска `**/test/**` в строках 79, 102, 105, 108; `TooManyFunctions` (строка 18) берёт исключения из конфига detekt по умолчанию;
  - `.editorconfig:32-34`, `templates/project/editorconfig:32-34` — секция тестов, файлы совпадают;
  - `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — запуск образцов через TestKit;
  - `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt`, `StandardsKotlinPluginSpecData.kt` — спека плагина и её данные.
- Паттерны: образец — отдельный проект в `gradle-plugin/conventions/src/test/fixtures/<имя>`; копия образца во временной папке — `findCreatedBaselines` (`FindFailedCheckLines.kt:41`).
- Образец `FindFailedCheckLines.kt:28` нарушает KT-FMT-2 (цепочка в одну строку), `StandardsKotlinPluginSpecData.kt:19` — KT-FMT-12 (длинная строка), `FindFailedCheckLines.kt` целиком — KT-NAME-3 (несколько функций в файле), `kmp-desktop/build.gradle.kts` — KT-FUN-4 (`jvm("desktop")` без имени параметра); новый код пишем по банку, старые строки не трогаем.
- Зависимости: новых нет.
- Код задачи 1 проверен опытом на копии репозитория: на старой маске падают три новых случая из 14, на новой `:conventions:check` проходит.

## Структура файлов
Маски detekt:
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:3,18,79,102,105,108` — одна маска тестов для пяти правил
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — `FIXTURES` и `createRunner` доступны соседним файлам теста
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/CopyFixture.kt` — копия образца во временной папке; вход: `copyFixture(fixture: String): File`
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyTaskOutcome.kt` — исход задачи на копии образца; вход: `findCopyTaskOutcome(fixture: String, task: String): TaskOutcome?`
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyFindings.kt` — находки detekt на копии образца; вход: `findCopyFindings(fixture: String, task: String): List<String>`
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt` — случаи тестов KMP
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpecData.kt` — ожидаемые находки

Образец без находок — `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/`:
- Создать: `settings.gradle.kts` — репозитории образца
- Создать: `build.gradle.kts` — модуль KMP с целью JVM
- Создать: `src/desktopTest/kotlin/sample/BehaviorSpec.kt` — замена класса Kotest
- Создать: `src/desktopTest/kotlin/sample/CalendarSpec.kt` — спека одной строкой
- Создать: `src/desktopTest/kotlin/sample/CalendarSpecData.kt` — 21 функция `make…`

Образец с находками — `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/`:
- Создать: `settings.gradle.kts` — репозитории образца
- Создать: `build.gradle.kts` — модуль KMP с целью JVM
- Создать: `src/commonMain/kotlin/sample/test/Clock.kt` — основной код в пакете `test`
- Создать: `src/desktopTest/kotlin/sample/BehaviorSpec.kt` — замена класса Kotest
- Создать: `src/desktopTest/kotlin/sample/Every.kt` — замена функции MockK
- Создать: `src/desktopTest/kotlin/sample/NamesSpec.kt` — заглушка вне блока мока

Секции `.editorconfig`:
- Изменить: `.editorconfig:32-34` — секции тестов этого репозитория
- Изменить: `templates/project/editorconfig:32-34` — секции тестов для проектов

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — маска с привязкой к `src`.
- Решения:
  - одна маска через якорь `testFiles` — пять правил не разойдутся при следующей правке;
  - `TooManyFunctions` получает ту же маску — в исключениях detekt по умолчанию нет `desktopTest` и `androidHostTest`;
  - образцы запускаются из копии во временной папке — путь `src/test/fixtures/…` сам подходит под маску `**/src/test/**`;
  - образцы запускают `detektTestDesktop` и `detektMainDesktop`, а не `check` — в образце нет настоящих тестов, проверяется только detekt;
  - `BehaviorSpecOnly` и `SpecDataContent` отдельно не проверяются — маска у них общая через якорь;
  - `templates/project/editorconfig` добавлен при плане — груминг его пропустил, а проекты получают именно его.
- Как вписывается в систему: код правил и плагина не меняется, новая маска приходит с обновлением стандарта.
- Обратная совместимость: не нужна — в проектах KMP появятся новые находки в тестах, это и есть цель #432.
- Запасной: нет — выбранная маска проверена опытом.
- Отклонено: `['**/test/**', '**/*Test/**']` — пакет `test` основного кода по-прежнему считался бы тестами.

## Технические детали
- `**/src/test/**` — JVM-модули; `**/src/*Test/**` — `commonTest`, `desktopTest`, `androidHostTest`.
- `.editorconfig`: путь — своя секция, поэтому секций две, с одинаковой настройкой (решение груминга).
- detekt пишет находку строкой `e: <полный путь>:<строка>:<столбец> <сообщение> [<правило>]`; тест убирает путь копии.
- В macOS временная папка — ссылка (`/var` → `/private/var`), detekt пишет настоящий путь — поэтому `canonicalFile`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: правила стандарта для тестов действуют в source set'ах KMP
  - [x] Задача 1: Маска тестов в `detekt.yml`
  - [x] Задача 2: Секции тестов в `.editorconfig`
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- проверка форматирования в IDE и `check` в android-arch без локального обхода

## PR 1: правила стандарта для тестов действуют в source set'ах KMP
**Объём:** `detekt.yml`, `.editorconfig` и его шаблон — маски; тесты плагина и два образца — проверка масок; 20 файлов

### Задача 1: Маска тестов в `detekt.yml`
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:3,18,79,102,105,108` — одна маска тестов для пяти правил
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt` — `FIXTURES` и `createRunner` доступны соседним файлам теста
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/CopyFixture.kt` — копия образца во временной папке
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyTaskOutcome.kt` — исход задачи на копии образца
- Создать: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyFindings.kt` — находки detekt на копии образца
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpec.kt` — случаи тестов KMP
- Изменить: `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPluginSpecData.kt` — ожидаемые находки
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/` — 5 файлов образца без находок
- Создать: `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/` — 6 файлов образца с находками

- [x] 1. Падающий тест: спека и данные KMP без находок, заглушка в `desktopTest`, пакет `test` в основном коде

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          google()
          mavenCentral()
      }
  }

  rootProject.name = "kmp-tests-clean"
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.multiplatform")
      id("standards.kotlin")
  }

  // Тесты KMP лежат в src/desktopTest: спека одной строкой и файл данных больше чем с 20 функциями проходят detekt.
  kotlin {
      jvm(name = "desktop")
  }

  // Образец проверяет только detekt тестов: порог 0.
  standards {
      coverageMinBound = 0
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/src/desktopTest/kotlin/sample/BehaviorSpec.kt`:
  ```kotlin
  package sample

  // Вместо Kotest: правила стандарта узнают спеку по короткому имени супертипа, библиотека образцу не нужна.
  open class BehaviorSpec(
      bodyConsumer: BehaviorSpec.() -> Unit,
  ) {

      init {
          bodyConsumer()
      }
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/src/desktopTest/kotlin/sample/CalendarSpec.kt`:
  ```kotlin
  package sample

  class CalendarSpec : BehaviorSpec({
      check(makeJanuaryNames() != makeMondayNames())
  })
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-clean/src/desktopTest/kotlin/sample/CalendarSpecData.kt`:
  ```kotlin
  package sample

  // 21 функция — на одну больше порога TooManyFunctions.
  fun makeJanuaryNames(): List<String> {
      return listOf("январь", "янв")
  }

  fun makeFebruaryNames(): List<String> {
      return listOf("февраль", "фев")
  }

  fun makeMarchNames(): List<String> {
      return listOf("март", "мар")
  }

  fun makeAprilNames(): List<String> {
      return listOf("апрель", "апр")
  }

  fun makeMayNames(): List<String> {
      return listOf("май", "мая")
  }

  fun makeJuneNames(): List<String> {
      return listOf("июнь", "июн")
  }

  fun makeJulyNames(): List<String> {
      return listOf("июль", "июл")
  }

  fun makeAugustNames(): List<String> {
      return listOf("август", "авг")
  }

  fun makeSeptemberNames(): List<String> {
      return listOf("сентябрь", "сен")
  }

  fun makeOctoberNames(): List<String> {
      return listOf("октябрь", "окт")
  }

  fun makeNovemberNames(): List<String> {
      return listOf("ноябрь", "ноя")
  }

  fun makeDecemberNames(): List<String> {
      return listOf("декабрь", "дек")
  }

  fun makeMondayNames(): List<String> {
      return listOf("понедельник", "пн")
  }

  fun makeTuesdayNames(): List<String> {
      return listOf("вторник", "вт")
  }

  fun makeWednesdayNames(): List<String> {
      return listOf("среда", "ср")
  }

  fun makeThursdayNames(): List<String> {
      return listOf("четверг", "чт")
  }

  fun makeFridayNames(): List<String> {
      return listOf("пятница", "пт")
  }

  fun makeSaturdayNames(): List<String> {
      return listOf("суббота", "сб")
  }

  fun makeSundayNames(): List<String> {
      return listOf("воскресенье", "вс")
  }

  fun makeWinterNames(): List<String> {
      return listOf("зима", "зимой")
  }

  fun makeSummerNames(): List<String> {
      return listOf("лето", "летом")
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/settings.gradle.kts`:
  ```kotlin
  dependencyResolutionManagement {
      repositories {
          google()
          mavenCentral()
      }
  }

  rootProject.name = "kmp-tests-violation"
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/build.gradle.kts`:
  ```kotlin
  plugins {
      id("org.jetbrains.kotlin.multiplatform")
      id("standards.kotlin")
  }

  // Заглушка вне блока мока в src/desktopTest — находка правил тестов; пакет test в src/commonMain — основной код,
  // исключения для тестов на него не действуют.
  kotlin {
      jvm(name = "desktop")
  }

  // Образец проверяет только detekt: порог 0.
  standards {
      coverageMinBound = 0
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/src/commonMain/kotlin/sample/test/Clock.kt`:
  ```kotlin
  package sample.test

  class Clock(val zone: String)
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/src/desktopTest/kotlin/sample/BehaviorSpec.kt` — тот же код, что в `kmp-tests-clean`.

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/src/desktopTest/kotlin/sample/Every.kt`:
  ```kotlin
  package sample

  // Вместо MockK: StubsInMockBlock узнаёт заглушку по имени вызова, библиотека образцу не нужна.
  fun every(stubAction: () -> Unit) {
      stubAction()
  }
  ```

  `gradle-plugin/conventions/src/test/fixtures/kmp-tests-violation/src/desktopTest/kotlin/sample/NamesSpec.kt`:
  ```kotlin
  package sample

  class NamesSpec : BehaviorSpec({
      val names = listOf("Аня", "Боря")
      every { check(names.isNotEmpty()) }
  })
  ```

  `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindFailedCheckLines.kt`:
  - `private const val FIXTURES` → `internal const val FIXTURES`;
  - `private fun createRunner` → `internal fun createRunner`;
  - импорт `kotlin.io.path.createTempDirectory` убрать;
  - в `findCreatedBaselines` две первые строки тела (`createTempDirectory…` и `copyRecursively…`) — на одну:
  ```kotlin
      val project = copyFixture(fixture)
  ```

  `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/CopyFixture.kt`:
  ```kotlin
  package io.github.nakulov.standards.gradle

  import java.io.File
  import kotlin.io.path.createTempDirectory

  // Исключение KT-TEST-6: образец копируется во временную папку — прогон не меняет исходники теста, а путь образца
  // в репозитории (src/test/fixtures) сам подходит под маску тестов.
  // canonicalFile: в macOS временная папка — ссылка, а в находках detekt — настоящий путь.
  internal fun copyFixture(fixture: String): File {
      val project = createTempDirectory(prefix = fixture).toFile()
          .canonicalFile
      File(System.getProperty(FIXTURES), fixture).copyRecursively(target = project)
      return project
  }
  ```

  `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyTaskOutcome.kt`:
  ```kotlin
  package io.github.nakulov.standards.gradle

  import org.gradle.testkit.runner.TaskOutcome

  // Исключение KT-TEST-6: исход одной задачи — в результате прогона TestKit на копии образца (copyFixture);
  // копия удаляется и после упавшего прогона.
  internal fun findCopyTaskOutcome(fixture: String, task: String): TaskOutcome? {
      val project = copyFixture(fixture)
      try {
          return createRunner(project, task).build()
              .task(":$task")
              ?.outcome
      } finally {
          project.deleteRecursively()
      }
  }
  ```

  `gradle-plugin/conventions/src/test/kotlin/io/github/nakulov/standards/gradle/FindCopyFindings.kt`:
  ```kotlin
  package io.github.nakulov.standards.gradle

  private const val FINDING_MARK = ".kt:"

  // Исключение KT-TEST-6: находки detekt — строки «.kt:» вывода Gradle на копии образца (copyFixture), без её пути;
  // копия удаляется и после упавшего прогона.
  internal fun findCopyFindings(fixture: String, task: String): List<String> {
      val project = copyFixture(fixture)
      try {
          return createRunner(project, task).buildAndFail()
              .output
              .lines()
              .filter { line -> FINDING_MARK in line }
              .map { line -> line.replace(project.path, newValue = "") }
      } finally {
          project.deleteRecursively()
      }
  }
  ```

  `StandardsKotlinPluginSpec.kt` — константа над `KMP_VIOLATION`:
  ```kotlin
  private const val DETEKT_TEST_DESKTOP = "detektTestDesktop"
  ```
  случаи — перед `withGivens` с именем «образец: …»:
  ```kotlin
      shouldReturnTest(TaskOutcome.SUCCESS) {
          findCopyTaskOutcome(fixture = "kmp-tests-clean", DETEKT_TEST_DESKTOP)
      }

      withGivens(
          nameFn = { case -> "образец с тестами KMP: ${case.arg2}" },
          case(arg1 = makeKmpTestFindings(), arg2 = DETEKT_TEST_DESKTOP),
          case(arg1 = makeTestPackageFindings(), arg2 = "detektMainDesktop"),
      ) { expected, task ->
          shouldReturnTest(expected) { findCopyFindings(fixture = "kmp-tests-violation", task) }
      }
  ```

  `StandardsKotlinPluginSpecData.kt` — константа после импорта:
  ```kotlin
  private const val CLOCK_FINDING = "e: /src/commonMain/kotlin/sample/test/Clock.kt"
  ```
  данные — после `makeKmpViolationFindings`:
  ```kotlin
  fun makeKmpTestFindings(): List<String> {
      return listOf(
          "e: /src/desktopTest/kotlin/sample/NamesSpec.kt:5:5 KT-KIT-13. Заглушка верхнего уровня спеки — " +
              "в блоке при создании мока `mockk<T> { … }`. [StubsInMockBlock]",
      )
  }

  fun makeTestPackageFindings(): List<String> {
      return listOf(
          "$CLOCK_FINDING:3:13 Newline expected after opening parenthesis [ClassSignature]",
          "$CLOCK_FINDING:3:29 Newline expected before closing parenthesis [ClassSignature]",
      )
  }
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — падает: `14 tests completed, 3 failed`. Причины (полный текст — в `gradle-plugin/conventions/build/test-results/test/*.xml`):
  - `kmp-tests-clean`: `UnexpectedBuildFailure`, находки `CalendarSpec.kt:3:22 Super type should start on a newline [ClassSignature]` и `CalendarSpecData.kt:1:1 … [TooManyFunctions]`;
  - `detektTestDesktop`: ожидалась находка `[StubsInMockBlock]`, получена `NamesSpec.kt:3:19 Super type should start on a newline [ClassSignature]`;
  - `detektMainDesktop`: `UnexpectedBuildSuccess` — пакет `test` основного кода исключён из `ClassSignature`.
- [x] 3. Минимальный код: одна маска тестов в `detekt.yml`

  Строки 3–4, было:
  ```yaml
  # Тесты проверяются наравне с кодом: у активных правил сняты исключения '**/test/**' конфига по умолчанию;
  # исключения не по тестам ('**/*.kts') оставлены.
  ```
  стало:
  ```yaml
  # Тесты проверяются наравне с кодом: у активных правил сняты исключения тестов из конфига по умолчанию;
  # исключения не по тестам ('**/*.kts') оставлены. Где тесты отличаются, маска одна — якорь testFiles: src/test и
  # source set'ы KMP (src/commonTest, src/desktopTest). Привязка к src: пакет test в основном коде — не тесты.
  ```
  `TooManyFunctions` (строка 18) — новый комментарий и якорь:
  ```yaml
    TooManyFunctions: # KT-CLASS-13; тесты исключены: KT-TEST-4 — в файле данных make… на каждый контекст
      active: true
      excludes: &testFiles ['**/src/test/**', '**/src/*Test/**']
      allowedFunctionsPerClass: 20
  ```
  `ClassSignature` (строка 79) — вместо `excludes: ['**/test/**']`:
  ```yaml
      excludes: *testFiles
  ```
  `BehaviorSpecOnly`, `SpecDataContent`, `StubsInMockBlock` (строки 102, 105, 108) — вместо `includes: ['**/test/**']`:
  ```yaml
      includes: *testFiles
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :conventions:test --tests '*StandardsKotlinPluginSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew -p gradle-plugin :conventions:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 2: Секции тестов в `.editorconfig`
- Изменить: `.editorconfig:32-34` — секции тестов этого репозитория
- Изменить: `templates/project/editorconfig:32-34` — секции тестов для проектов

Тест: не применим — настройка IDE, detekt берёт маску из `detekt.yml`; проверки языка не применимы. Совпадение файлов — шаг 2.

- [x] 1. Две секции вместо одной — одинаково в обоих файлах

  Было:
  ```ini
  # Спека — `class … : BehaviorSpec({` одной строкой: class-signature переносит супертип при многострочном аргументе.
  [**/test/**.{kt,kts}]
  ktlint_standard_class-signature = disabled
  ```
  стало:
  ```ini
  # Спека — `class … : BehaviorSpec({` одной строкой: class-signature переносит супертип при многострочном аргументе.
  # Пути — как в detekt стандарта: src/test и source set'ы KMP (src/commonTest, src/desktopTest).
  [**/src/test/**.{kt,kts}]
  ktlint_standard_class-signature = disabled

  [**/src/*Test/**.{kt,kts}]
  ktlint_standard_class-signature = disabled
  ```
- [x] 2. Запустить `diff .editorconfig templates/project/editorconfig` — пустой вывод, код выхода 0
- [x] 3. Коммит

### Приёмка
- [x] Запустить `./gradlew check` — `BUILD SUCCESSFUL`
- [x] Запустить `diff .editorconfig templates/project/editorconfig` — код выхода 0
- [x] Запустить `grep -qF '[**/src/*Test/**.{kt,kts}]' templates/project/editorconfig` — код выхода 0
- [x] Что даёт этот PR — проверено: случаи `kmp-tests-clean` и `kmp-tests-violation` зелёные
- [x] Крайние случаи обработаны: пакет `test` в `src/commonMain` проверяется как основной код
- [x] В теле PR — строка `Closes #432`: `task pr` сам добавляет только `Closes #431` — ✋ вручную: не автоматизируется, проверяет человек
- [x] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
Нет.

## После завершения
- Проверка в IDE: открыть спеку из `src/desktopTest`, отформатировать файл — `class … : BehaviorSpec({` остаётся одной строкой.
- android-arch после обновления стандарта: убрать локальную маску из `detekt-project.yml` и `.editorconfig`, запустить `check`; посмотреть `ScreenTestScope.kt:44` — возможна новая находка.

# Подключение плагина по схеме ядра

**Цель:** шаг подключения плагина в `.claude/settings.json` работает по схеме ядра «факты → `decidePluginSettings` → действия `FileAction`», файл читает и пишет kotlinx.serialization в `:adapters`, свой JSON-парсер удалён.
**Архитектура:** `:adapters` читает `settings.json` деревом `JsonObject` (`PluginSettingsFile`) и манифест плагина, сборщик `SettingsFacts` переводит их в `PluginSettingsFacts` ядра; чистое `decidePluginSettings` возвращает действия `AddMarketplace`, `ReplaceMarketplace` (удаляющее), `EnablePlugin`, `AddAllow`; `FileActionHandler` на каждое действие перечитывает файл, дописывает своё поле и пишет с отступом 2. `SetupModule` ставит шаг `Core(…)` на место `Legacy(PluginSettings(…))`.
**Стек:** Kotlin 2.4.21, kotlinx-serialization-json 1.12.0 (только дерево `JsonElement`, без плагина компилятора), Kotest + KotestKit 2.2.0, MockK, Jimfs, Dagger 2.

---

## Ограничения
- kotlinx.serialization — только в `:adapters`; `:core` без модулей и библиотек (`scripts/ARCHITECTURE.md`, «Правила»).
- Плагин компилятора `kotlin.plugin.serialization` не подключается: классов `@Serializable` в задаче нет — решение пользователя при плане (изменено при плане, решение 1 задачи).
- `@OptIn(ExperimentalSerializationApi::class)` — только на конфигурации `Json` в `PluginSettingsFile.kt` (согласие пользователя 2026-12-03); других `@Suppress`/`@OptIn` нет (KT-DOC-7).
- Все сбои — `TaskError.Failure` (код 2), новых кодов нет.
- Удалённые файлы не считаются в лимит 10 файлов PR — разрешение пользователя при плане.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: шаг `setup` «подключение» на схеме ядра; разбор и запись `settings.json` — kotlinx; признак репозитория стандарта — из `.claude-plugin/plugin.json` от корня git.
- Какую проблему решает, что даёт: уходит свой парсер на 242 строки (`JsonParser.kt`, `JsonValue.kt`) и шаг, который сам решает и пишет файл; решение — чистая функция ядра со спекой без диска.
- Как встраивается: факты — новый порт `SettingsFactSource` в `FactSource`; действия — область `FileAction`, обработчик — `FileActionHandler`; шаг — `SetupEntry.Core` в `SetupModule` на месте `Legacy(PluginSettings(…))`.
- Критерии цели:
  - `JsonParser.kt` и `JsonValue.kt` удалены;
  - спека обработчика на Jimfs: чужие ключи и их порядок сохраняются;
  - `FindArchitectureErrorsSpec` зелёный с новой библиотекой `:adapters`;
  - `task setup --check` в настроенном репозитории — `[ok] подключение`;
  - проект без `Edit(/plans/journal/**)` → `task setup` → в `git diff` только добавленные строки;
  - в репозитории стандарта — `[заметка] подключение: … репозиторий стандарта …`.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettings.kt` — нынешний шаг: тексты строк (48–102), сбои формы (26, 92, 112)
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/JsonParser.kt`, `JsonValue.kt` — свой парсер
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/StandardRepository.kt` — `findStandardRepository`, ищет манифест подстрокой
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — область файлов
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt` — образец фактов и решения
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt` — порты областей
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt` — обработчик области
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/LinkFacts.kt` — образец отдельного сборщика
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — делегирование портов
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:73,78` — `sessionPlugin`, `Legacy(PluginSettings(…))`
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/setup/SetupRunner.kt:59–75` — проходы шага, строка `[ok]`, если строк не было
  - `scripts/ARCHITECTURE.md:11,24` — строка `:adapters`, правило зависимостей
- Паттерны: факты + `decide…()` → `StepResult` (`GitignoreFacts.kt`); спека решения — `withGivens` таблицей (`GitignoreFactsSpec.kt`); сборщик на Jimfs (`FileFactsSpec.kt`); обработчик на Jimfs (`FileActionHandlerSpec.kt`).
- Зависимости: `org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0` — есть в кеше Gradle. Проверено `jshell` на этой версии: `prettyPrintIndent = "  "` даёт пустые `{}`/`[]` в одну строку, кириллицу без `\u`, `1.0` и `null` как есть; ошибка разбора — `JsonDecodingException` (`SerializationException`) с текстом из двух строк `Unexpected JSON token at offset N: … at path: $` / `JSON input: …`.

## Структура файлов
Отвечает за подключение библиотеки:
- Изменить: `gradle/libs.versions.toml` — версия и библиотека `kotlinx-serialization-json`
- Изменить: `scripts/adapters/build.gradle.kts:9` — `implementation(libs.kotlinx.serialization.json)`
- Изменить: `scripts/ARCHITECTURE.md:11,24` — библиотека в строке `:adapters` и в правиле

Отвечает за файл `.claude/settings.json`:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFile.kt` — чтение в `JsonObject`, запись с отступом 2, форма ключей стандарта, эталон маркетплейса; вход: `read(): JsonObject`, `write(settings: JsonObject)`, `getObject(parent: JsonObject, key: String): JsonObject`, `getAllow(settings: JsonObject): JsonArray`, `setValue(settings, parentKey, key, value): JsonObject`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFileSpec.kt`, `PluginSettingsFileSpecData.kt` — чтение, сбои, запись, форма

Отвечает за действия подключения:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt:54` — `AddMarketplace`, `ReplaceMarketplace(was)`, `EnablePlugin`, `AddAllow(rule)`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt`, `FileActionSpecData.kt` — строки и `isDestructive` новых действий
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt:25` — 4 ветки «перечитал → дописал → записал»; вход: конструктор `+ settingsFile: PluginSettingsFile`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt`, `FileActionHandlerSpecData.kt` — 4 действия на Jimfs

Отвечает за решение подключения:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PluginState.kt` — состояние плагина в `enabledPlugins`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MarketplaceState.kt` — состояние маркетплейса стандарта
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettingsFacts.kt` — факты и `decidePluginSettings(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/PluginSettingsFactsSpec.kt`, `PluginSettingsFactsSpecData.kt` — таблица решений

Отвечает за сбор фактов подключения:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/SettingsFactSource.kt` — порт `getPluginSettings(): PluginSettingsFacts`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:11` — `+ SettingsFactSource`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt` — сборщик: `settings.json` и манифест
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/SettingsFactsSpec.kt`, `SettingsFactsSpecData.kt` — сборщик на Jimfs
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt:11` — `SettingsFactSource by settings`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование `getPluginSettings`

Отвечает за шаг в рабочем графе и уборку старого:
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:58–98` — `createPluginSettingsEntry()` на месте `Legacy(PluginSettings(…))`, без `sessionPlugin`, `pluginRoot`, `directory`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettings.kt`, `JsonParser.kt`, `JsonValue.kt`, `StandardRepository.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/PluginSettingsSpec.kt`, `PluginSettingsSpecData.kt`, `JsonSpec.kt`, `JsonSpecData.kt`, `StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt:7` — комментарий без `PluginSettingsSpec`
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — строки удалённых файлов

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — несколько действий в области `FileAction` (решение 1 журнала), факты — состояния (решение 2 журнала), признак стандарта — сборщик читает манифест (решение 4 журнала), формат — kotlinx с отступом 2 (решение 3 журнала).
- Решения:
  - Файл `settings.json` — класс `PluginSettingsFile` в новом пакете `task.settings`: им пользуются и сборщик (`task.fact`), и обработчик (`task.action`); ключи стандарта и эталон маркетплейса — его публичные константы (KT-CLASS-2).
  - Сборщик — отдельный класс `SettingsFacts` за новым портом `SettingsFactSource`, а не метод `FileFactSource`/`FileFacts` (изменено при плане, груминг: `FileFactSource.getPluginSettings()`): в `FileFacts` уже 10 функций у порога `TooManyFunctions` (`FileFacts.kt:54`), а `FactSource.kt` требует новой области свой порт.
  - `MarketplaceState` и `PluginState` — свои файлы, не в `PluginSettingsFacts.kt` (изменено при плане, груминг: один файл): одна декларация на файл (KT-NAME-3).
  - Строки `[ok]` по пунктам заменяет одна `[ok] подключение` — так печатают все шаги ядра (`SetupRunner.kt:71`); решение пользователя при плане (изменено при плане, груминг: «строки как сейчас»).
  - `was` чужого маркетплейса — `JsonElement.toString()` kotlinx, компактный JSON одной строкой (`{"source":{"source":"directory",…}}`), а не прежнее `{ "source": { … } }`.
  - Текст сверки чужого маркетплейса — тот же, что «ждёт подтверждения»: `… отличается: <was> — заменит на github Nakulov/engineering-standards`; у действия одна строка `describe()` на оба статуса.
  - Строки `.claude/settings.json` и имени плагина — приватные константы в `FileAction.kt` и `PluginSettingsFacts.kt` ядра и публичные в `PluginSettingsFile` адаптеров; по образцу `.gitignore` (`GitignoreFacts.kt:6`, `FileFacts.kt:24`).
  - Манифест разбирается в `SettingsFacts` обычным `Json` со своим `try/catch` — дублирование 4 строк вместо общего разборщика (решение пользователя при плане).
  - Обработчик на каждое действие перечитывает файл: чтение одно — в `PluginSettingsFile.read()`, файл, ставший битым между проходами, даёт тот же сбой.
- Как вписывается в систему: шаг — `SetupEntry.Core` на 4-м месте списка `SetupModule`, порядок шагов прежний; исполнитель — `SetupRunner` по `statusOf`: `ReplaceMarketplace` без `--confirm` ждёт подтверждения, остальные действия выполняются.
- Обратная совместимость: не нужна — внутренний код `task`; формат файла проекта прежний (отступ 2, перевод строки), меняется только текст `was` и строки `[ok]`.
- Запасной: из груминга нет; переход на одно действие `UpdatePluginSettings` — если `SetupRunner` не сходится за 3 прохода на 4 действиях (не ожидается: каждое действие убирает свой пункт из фактов).
- Отклонено:
  - одно действие `UpdatePluginSettings` — чужой маркетплейс без `--confirm` блокирует разрешения, склеенная строка отчёта (груминг);
  - поля фактов с `null` — невозможные сочетания (груминг);
  - признак стандарта из `:app` квалификатором — провайдер ради одного значения (груминг);
  - kotlinx в `:core` — первая зависимость ядра (задача);
  - 4 пробела по умолчанию, свой писатель JSON (груминг);
  - плагин компилятора serialization — классов `@Serializable` нет (план);
  - общий разборщик JSON для манифеста и `settings.json` — связка ради 4 строк (план).

## Технические детали
- Структуры данных и изменения:
  - `PluginSettingsFacts(isStandardRepository: Boolean, marketplace: MarketplaceState, plugin: PluginState, allow: List<String>)`
  - `MarketplaceState`: `Missing`, `Standard`, `Other(was: String)`; `PluginState`: `MISSING`, `ENABLED`, `DISABLED_BY_PROJECT`
  - `FileAction.AddMarketplace`, `FileAction.ReplaceMarketplace(was)` (`isDestructive = true`), `FileAction.EnablePlugin`, `FileAction.AddAllow(rule)`
- Параметры и форматы: запись — `Json { prettyPrint = true; prettyPrintIndent = "  " }` + `"\n"`; эталон маркетплейса — `{"source": {"source": "github", "repo": "Nakulov/engineering-standards"}}`; разрешения стандарта — `Bash(task:*)`, `Edit(/plans/journal/**)`.
- Поток обработки: `SettingsFacts.getPluginSettings()` — `settings.json` (нет или пустой — `{}`) → состояния и строки `allow` (нестроковые пропускаются); `plugin.json` (`name == "engineering-standards"`) → `isStandardRepository` → `decidePluginSettings()` → действия: в репозитории стандарта — только `AddAllow` и `[заметка]`; `DISABLED_BY_PROJECT` — `[отклонение]` без действия → `FileActionHandler`: `read()` → `setValue(…)` (новый ключ — в конец объекта, существующий — на месте, недостающий объект создаётся в конце) → `write()`; следующий проход — действий нет.
- Сбои (`TaskError.Failure`, код 2): не JSON — `.claude/settings.json: не разбирается как JSON — поправьте вручную: <сообщение kotlinx>`; верх не объект — `… ожидается объект {…} на верхнем уровне`; `<ключ> — ожидается объект {…}`; `permissions.allow — ожидается массив […]`; битый манифест — `.claude-plugin/plugin.json: не разбирается как JSON — …`; `IOException` — `<путь>: не прочитан — проверьте права` / `<путь>: не записан — проверьте права на <папка>`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: settings.json читается и пишется через kotlinx
  - [x] Задача 1: Библиотека kotlinx в `:adapters`
  - [x] Задача 2: Файл `PluginSettingsFile`
  - [x] Приёмка
- PR 2: действия подключения выполняются
  - [x] Задача 3: Действия подключения и их выполнение
  - [x] Приёмка
- PR 3: решение подключения в ядре
  - [x] Задача 4: Факты и `decidePluginSettings`
  - [x] Приёмка
- PR 4: факты подключения собираются
  - [x] Задача 5: Сборщик `SettingsFacts`
  - [x] Задача 6: Порт `SettingsFactSource` в `FactSource`
  - [x] Приёмка
- PR 5: шаг подключения работает по схеме ядра
  - [x] Задача 7: Шаг в `SetupModule`
  - [x] Задача 8: Старый шаг и свой парсер удалены
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup` в трёх репозиториях — раздел «После завершения»

## PR 1: settings.json читается и пишется через kotlinx
**Объём:** `gradle/libs.versions.toml`, `scripts/adapters/build.gradle.kts`, `scripts/ARCHITECTURE.md` — библиотека; `PluginSettingsFile.kt` + спека + данные — файл настроек; ≈ 6 файлов

### Задача 1: Библиотека kotlinx в `:adapters`
- Изменить: `gradle/libs.versions.toml` — версия и библиотека
- Изменить: `scripts/adapters/build.gradle.kts:9` — зависимость
- Изменить: `scripts/ARCHITECTURE.md:11,24` — строка таблицы и правило

Тест: `FindArchitectureErrorsSpec` (`:repo-checks`) — сверка таблицы модулей со сборкой; своего кода нет.

- [x] 1. «Падающий тест»: тест уже есть — сначала только сборка. В `gradle/libs.versions.toml` в `[versions]` после `clikt = "5.2.1"`:
  ```toml
  kotlinx-serialization = "1.12.0"
  ```
  в `[libraries]` после строки `kotestkit = …`:
  ```toml
  kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "kotlinx-serialization" }
  ```
  в `scripts/adapters/build.gradle.kts` после `implementation(libs.jakarta.inject)`:
  ```kotlin
      implementation(libs.kotlinx.serialization.json)
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — падает: случай сверки репозитория называет `:adapters` и `libs.kotlinx.serialization.json` — зависимости нет в строке таблицы
- [x] 3. Минимальный код: `scripts/ARCHITECTURE.md`, строка 11 —
  ```markdown
  | `:adapters` | внешний мир: файлы, процессы, git, GitHub, доска, исполнитель, сбор фактов; тестовые реализации — в `testFixtures` | `:core` | `libs.jakarta.inject`, `libs.kotlinx.serialization.json` |
  ```
  строка 24 —
  ```markdown
  - `:adapters` зависит только от `:core`, `jakarta.inject` и `kotlinx.serialization.json`: JSON-файлы проекта
    разбираются деревом kotlinx, без своего парсера.
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*FindArchitectureErrorsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит «Библиотека kotlinx.serialization в :adapters»

### Задача 2: Файл `PluginSettingsFile`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFile.kt` — `settings.json` деревом kotlinx
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFileSpec.kt` — чтение, сбои, форма, запись
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/settings/PluginSettingsFileSpecData.kt` — тексты и деревья

- [x] 1. Падающий тест: `PluginSettingsFileSpecData.kt`
  ```kotlin
  package io.github.nakulov.standards.task.settings

  import com.google.common.jimfs.Configuration
  import com.google.common.jimfs.Jimfs
  import kotlinx.serialization.json.JsonArray
  import kotlinx.serialization.json.JsonObject
  import kotlinx.serialization.json.JsonPrimitive
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.writeText

  const val SETTINGS_ROOT = "/repo"
  const val SETTINGS_PATH = "/repo/.claude/settings.json"
  const val SETTINGS_FOLDER = "/repo/.claude"
  const val SETTINGS_MODEL = "model"
  const val SETTINGS_OPUS = "opus"
  const val SETTINGS_OTHER_PLUGIN = "other@market"
  const val SETTINGS_READ_RULE = "Read"
  const val SETTINGS_TASK_RULE = "Bash(task:*)"
  const val PROJECT_SETTINGS_TEXT = "{\"model\": \"opus\", \"enabledPlugins\": {\"other@market\": false}}"
  const val BLANK_SETTINGS_TEXT = " \n"
  const val BROKEN_SETTINGS_TEXT = "{\"model\": \"opus\", oops}"
  const val ARRAY_SETTINGS_TEXT = "[]\n"
  const val NOT_JSON_MESSAGE = ".claude/settings.json: не разбирается как JSON — поправьте вручную: Unexpected JSON " +
      "token at offset 18: Expected quotation mark '\"', but had 'o' instead at path: \$\nJSON input: " +
      "{\"model\": \"opus\", oops}"
  const val NOT_OBJECT_MESSAGE = ".claude/settings.json: ожидается объект {…} на верхнем уровне"
  const val UNREADABLE_SETTINGS_MESSAGE = "/repo/.claude/settings.json: не прочитан — проверьте права"
  const val PLUGINS_NOT_OBJECT_MESSAGE = ".claude/settings.json: enabledPlugins — ожидается объект {…}"
  const val ALLOW_NOT_ARRAY_MESSAGE = ".claude/settings.json: permissions.allow — ожидается массив […]"
  const val UNWRITABLE_SETTINGS_MESSAGE = "/repo/.claude/settings.json: не записан — проверьте права на /repo/.claude"
  const val WRITTEN_SETTINGS_TEXT = "{\n  \"model\": \"опус\",\n  \"hooks\": {},\n  \"permissions\": {\n" +
      "    \"allow\": [\n      \"Bash(task:*)\"\n    ],\n    \"deny\": []\n  }\n}\n"

  fun makeSettingsFileSystem(): FileSystem {
      return Jimfs.newFileSystem(Configuration.unix())
  }

  // Файл с текстом и папками над ним — состояние диска до чтения.
  fun makeSettingsFile(
      fileSystem: FileSystem,
      path: String,
      text: String,
  ): Path {
      val file = fileSystem.getPath(path)
      file.parent
          .createDirectories()
      file.writeText(text)
      return file
  }

  // Папка на месте файла: Jimfs не проверяет права, чтение и запись падают на папке.
  fun makeSettingsFolder(fileSystem: FileSystem, path: String): Path {
      return fileSystem.getPath(path)
          .createDirectories()
  }

  fun makeEmptySettings(): JsonObject {
      return JsonObject(content = emptyMap())
  }

  fun makeProjectSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
              "enabledPlugins" to makeOtherPlugins(),
          ),
      )
  }

  fun makeOtherPlugins(): JsonObject {
      return JsonObject(content = mapOf(SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = false)))
  }

  fun makeAllowSettings(): JsonObject {
      return JsonObject(
          content = mapOf("permissions" to JsonObject(content = mapOf("allow" to makeReadAllow()))),
      )
  }

  fun makeReadAllow(): JsonArray {
      return JsonArray(content = listOf(JsonPrimitive(value = SETTINGS_READ_RULE)))
  }

  fun makeEmptyAllow(): JsonArray {
      return JsonArray(content = emptyList())
  }

  fun makeBrokenPluginsSettings(): JsonObject {
      return JsonObject(content = mapOf("enabledPlugins" to JsonPrimitive(value = true)))
  }

  fun makeBrokenAllowSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              "permissions" to JsonObject(content = mapOf("allow" to JsonPrimitive(value = SETTINGS_READ_RULE))),
          ),
      )
  }

  fun makeTaskAllow(): JsonArray {
      return JsonArray(content = listOf(JsonPrimitive(value = SETTINGS_TASK_RULE)))
  }

  fun makeWrittenSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              SETTINGS_MODEL to JsonPrimitive(value = "опус"),
              "hooks" to makeEmptySettings(),
              "permissions" to JsonObject(content = mapOf("allow" to makeTaskAllow(), "deny" to makeEmptyAllow())),
          ),
      )
  }

  fun makePluginAddedSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
              "enabledPlugins" to JsonObject(
                  content = mapOf(
                      SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = false),
                      "engineering-standards@engineering-standards" to JsonPrimitive(value = true),
                  ),
              ),
          ),
      )
  }

  fun makeOtherPluginEnabledSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
              "enabledPlugins" to JsonObject(content = mapOf(SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = true))),
          ),
      )
  }

  fun makePermissionsAddedSettings(): JsonObject {
      return JsonObject(
          content = mapOf(
              SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
              "enabledPlugins" to makeOtherPlugins(),
              "permissions" to JsonObject(content = mapOf("allow" to makeTaskAllow())),
          ),
      )
  }
  ```
  `PluginSettingsFileSpec.kt`
  ```kotlin
  package io.github.nakulov.standards.task.settings

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.then
  import io.github.nakulov.kotestkit.`when`
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.kotest.matchers.shouldBe
  import io.mockk.every
  import io.mockk.mockk
  import kotlinx.serialization.json.JsonPrimitive
  import kotlin.io.path.readText

  class PluginSettingsFileSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeSettingsFileSystem()
      val repository = mockk<GitRepository> {
          every { root() } returns SETTINGS_ROOT
      }
      val settingsFile = PluginSettingsFile(repository, fileSystem)

      shouldReturnTest(expected = makeEmptySettings(), options = TestOptions(name = "файла нет — пустой объект")) {
          settingsFile.read()
      }

      given(name = "файл из пробелов") {
          makeSettingsFile(
              fileSystem,
              path = SETTINGS_PATH,
              text = BLANK_SETTINGS_TEXT,
          )
          shouldReturnTest(expected = makeEmptySettings()) {
              settingsFile.read()
          }
      }

      given(name = "настройки проекта") {
          makeSettingsFile(
              fileSystem,
              path = SETTINGS_PATH,
              text = PROJECT_SETTINGS_TEXT,
          )
          shouldReturnTest(expected = makeProjectSettings()) {
              settingsFile.read()
          }
      }

      given(name = "не JSON") {
          makeSettingsFile(
              fileSystem,
              path = SETTINGS_PATH,
              text = BROKEN_SETTINGS_TEXT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_JSON_MESSAGE) {
              settingsFile.read()
          }
      }

      given(name = "на верхнем уровне массив") {
          makeSettingsFile(
              fileSystem,
              path = SETTINGS_PATH,
              text = ARRAY_SETTINGS_TEXT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_OBJECT_MESSAGE) {
              settingsFile.read()
          }
      }

      given(name = "на месте файла папка — не прочитать") {
          makeSettingsFolder(fileSystem, path = SETTINGS_PATH)
          shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_SETTINGS_MESSAGE) {
              settingsFile.read()
          }
      }

      withGivens(
          nameFn = { case -> "объект ${case.arg2} в ${case.arg1}" },
          case(arg1 = makeEmptySettings(), arg2 = "enabledPlugins", arg3 = makeEmptySettings()),
          case(arg1 = makeProjectSettings(), arg2 = "enabledPlugins", arg3 = makeOtherPlugins()),
      ) { settings, key, expected ->
          shouldReturnTest(expected) {
              settingsFile.getObject(settings, key)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = PLUGINS_NOT_OBJECT_MESSAGE) {
          settingsFile.getObject(makeBrokenPluginsSettings(), key = "enabledPlugins")
      }

      withGivens(
          nameFn = { case -> "permissions.allow в ${case.arg1}" },
          case(arg1 = makeProjectSettings(), arg2 = makeEmptyAllow()),
          case(arg1 = makeAllowSettings(), arg2 = makeReadAllow()),
      ) { settings, expected ->
          shouldReturnTest(expected) {
              settingsFile.getAllow(settings)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(message = ALLOW_NOT_ARRAY_MESSAGE) {
          settingsFile.getAllow(makeBrokenAllowSettings())
      }

      withGivens(
          nameFn = { case -> "${case.arg1}.${case.arg2}" },
          case(
              arg1 = "enabledPlugins",
              arg2 = "engineering-standards@engineering-standards",
              arg3 = JsonPrimitive(value = true),
              arg4 = makePluginAddedSettings(),
          ),
          case(
              arg1 = "enabledPlugins",
              arg2 = SETTINGS_OTHER_PLUGIN,
              arg3 = JsonPrimitive(value = true),
              arg4 = makeOtherPluginEnabledSettings(),
          ),
          case(
              arg1 = "permissions",
              arg2 = "allow",
              arg3 = makeTaskAllow(),
              arg4 = makePermissionsAddedSettings(),
          ),
      ) { parentKey, key, value, expected ->
          shouldReturnTest(expected) {
              settingsFile.setValue(
                  settings = makeProjectSettings(),
                  parentKey = parentKey,
                  key = key,
                  value = value,
              )
          }
      }

      given(name = "запись: папки .claude нет") {
          `when` {
              settingsFile.write(makeWrittenSettings())
              then {
                  fileSystem.getPath(SETTINGS_PATH).readText() shouldBe WRITTEN_SETTINGS_TEXT
              }
          }
      }

      given(name = ".claude — файл: настройки не записать") {
          makeSettingsFile(
              fileSystem,
              path = SETTINGS_FOLDER,
              text = BLANK_SETTINGS_TEXT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = UNWRITABLE_SETTINGS_MESSAGE) {
              settingsFile.write(makeWrittenSettings())
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*PluginSettingsFileSpec*'` — падает: `Unresolved reference: PluginSettingsFile`
- [x] 3. Минимальный код: `PluginSettingsFile.kt`
  ```kotlin
  package io.github.nakulov.standards.task.settings

  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import jakarta.inject.Inject
  import kotlinx.serialization.ExperimentalSerializationApi
  import kotlinx.serialization.SerializationException
  import kotlinx.serialization.json.Json
  import kotlinx.serialization.json.JsonArray
  import kotlinx.serialization.json.JsonElement
  import kotlinx.serialization.json.JsonObject
  import kotlinx.serialization.json.JsonPrimitive
  import java.io.IOException
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.notExists
  import kotlin.io.path.readText
  import kotlin.io.path.writeText

  private const val INDENT = "  "
  private const val NEW_LINE = "\n"
  private const val SOURCE = "source"
  private const val NOT_JSON = "не разбирается как JSON — поправьте вручную"
  private const val NOT_OBJECT = "ожидается объект {…}"
  private val EMPTY_OBJECT = JsonObject(content = emptyMap())
  private val EMPTY_ARRAY = JsonArray(content = emptyList())

  // prettyPrintIndent — экспериментальный API kotlinx; отступ 2 требуют .editorconfig и JSON-FMT-1, по умолчанию — 4.
  @OptIn(ExperimentalSerializationApi::class)
  private val SETTINGS_JSON = Json {
      prettyPrint = true
      prettyPrintIndent = INDENT
  }

  /**
   * `.claude/settings.json` проекта от корня репозитория папки `-C` — деревом kotlinx: чужие ключи и их порядок
   * сохраняются. Запись — с отступом 2 и переводом строки в конце (JSON-FMT-1). Нет файла или он пустой — пустой
   * объект: ключи стандарта дописываются. Не JSON, не та форма, сбой чтения или записи — [TaskError.Failure]: битый файл
   * не перезаписывается молча.
   */
  class PluginSettingsFile
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
  ) {

      companion object {

          const val PATH = ".claude/settings.json"
          const val MARKETPLACES = "extraKnownMarketplaces"
          const val MARKETPLACE_NAME = "engineering-standards"
          const val ENABLED_PLUGINS = "enabledPlugins"
          const val PLUGIN = "engineering-standards@engineering-standards"
          const val PERMISSIONS = "permissions"
          const val ALLOW = "allow"
          val STANDARD_MARKETPLACE = JsonObject(
              content = mapOf(
                  SOURCE to JsonObject(
                      content = mapOf(
                          SOURCE to JsonPrimitive(value = "github"),
                          "repo" to JsonPrimitive(value = "Nakulov/engineering-standards"),
                      ),
                  ),
              ),
          )
      }

      fun read(): JsonObject {
          val file = getFile()
          val text = if (file.notExists()) "" else readText(file)
          if (text.isBlank()) return EMPTY_OBJECT
          return parse(text) as? JsonObject ?: throw TaskError.Failure(message = "$PATH: $NOT_OBJECT на верхнем уровне")
      }

      fun write(settings: JsonObject) {
          val file = getFile()
          val text = SETTINGS_JSON.encodeToString(JsonElement.serializer(), settings) + NEW_LINE
          try {
              file.parent
                  .createDirectories()
              file.writeText(text)
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
          }
      }

      /** Объект под [key] в [parent]: ключа нет — пустой объект, не объект — сбой. */
      fun getObject(parent: JsonObject, key: String): JsonObject {
          val value = parent[key] ?: return EMPTY_OBJECT
          return value as? JsonObject ?: throw TaskError.Failure(message = "$PATH: $key — $NOT_OBJECT")
      }

      /** `permissions.allow`: нет — пустой массив, не массив — сбой. */
      fun getAllow(settings: JsonObject): JsonArray {
          val value = getObject(settings, PERMISSIONS)[ALLOW] ?: return EMPTY_ARRAY
          return value as? JsonArray
              ?: throw TaskError.Failure(message = "$PATH: $PERMISSIONS.$ALLOW — ожидается массив […]")
      }

      /**
       * [settings] с [value] под [key] в объекте [parentKey]: существующий ключ меняется на своём месте, новый — в конце
       * объекта; объекта нет — создаётся в конце [settings].
       */
      fun setValue(
          settings: JsonObject,
          parentKey: String,
          key: String,
          value: JsonElement,
      ): JsonObject {
          val parent = JsonObject(content = getObject(settings, parentKey) + (key to value))
          return JsonObject(content = settings + (parentKey to parent))
      }

      private fun getFile(): Path {
          return fileSystem.getPath(repository.root())
              .resolve(PATH)
      }

      // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
      private fun readText(file: Path): String {
          return try {
              file.readText()
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
          }
      }

      // Сообщение kotlinx — как есть: в нём смещение и путь до места ошибки.
      private fun parse(text: String): JsonElement {
          return try {
              SETTINGS_JSON.parseToJsonElement(text)
          } catch (error: SerializationException) {
              throw TaskError.Failure(message = "$PATH: $NOT_JSON: ${error.message}", cause = error)
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*PluginSettingsFileSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит «Файл настроек Claude через kotlinx» — тест и код вместе

### Приёмка
- [x] `settings.json` читается деревом и пишется с отступом 2, переводом строки, пустыми `{}`/`[]` в одну строку, кириллицей без `\u` — проверено спекой
- [x] Крайние случаи: нет файла, пробелы, не JSON, массив сверху, папка на месте файла, `.claude` — файл
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 2: действия подключения выполняются
**Объём:** `FileAction.kt` + спека + данные — действия; `FileActionHandler.kt` + спека + данные — их выполнение; ≈ 6 файлов

### Задача 3: Действия подключения и их выполнение
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/FileAction.kt` — 4 действия
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpec.kt` — строки и `isDestructive`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/FileActionSpecData.kt` — ожидаемые строки
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/FileActionHandler.kt` — конструктор `+ settingsFile`, 4 ветки
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpec.kt` — 4 случая на Jimfs
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/FileActionHandlerSpecData.kt` — тексты до и после

Одна задача, один коммит: новые действия `sealed`-интерфейса без веток `when` в `FileActionHandler` не собирают `:adapters`. Два цикла «тест → код» — действия (шаги 1–4), затем обработчик (шаги 5–8).

- [x] 1. Падающий тест: в конец `FileActionSpecData.kt`
  ```kotlin
  const val SETTINGS_WAS = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
  const val SETTINGS_RULE = "Bash(task:*)"
  const val ADD_MARKETPLACE_DESCRIPTION = ".claude/settings.json: нет маркетплейса engineering-standards"
  const val ADD_MARKETPLACE_REPORT = ".claude/settings.json: маркетплейс engineering-standards добавлен — " +
      "закоммитьте через задачу"
  const val REPLACE_MARKETPLACE_DESCRIPTION = ".claude/settings.json: источник маркетплейса engineering-standards " +
      "отличается: {\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}} — заменит на github " +
      "Nakulov/engineering-standards"
  const val REPLACE_MARKETPLACE_REPORT = ".claude/settings.json: источник маркетплейса engineering-standards заменён, " +
      "было: {\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}} — закоммитьте через задачу"
  const val ENABLE_PLUGIN_DESCRIPTION = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
      "не включён"
  const val ENABLE_PLUGIN_REPORT = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
      "включён — закоммитьте через задачу"
  const val ADD_ALLOW_DESCRIPTION = ".claude/settings.json: нет разрешения Bash(task:*)"
  const val ADD_ALLOW_REPORT = ".claude/settings.json: разрешение Bash(task:*) добавлено — закоммитьте через задачу"

  fun makeDirectoryMarketplaceReplace(): FileAction.ReplaceMarketplace {
      return FileAction.ReplaceMarketplace(was = SETTINGS_WAS)
  }

  fun makeTaskAllow(): FileAction.AddAllow {
      return FileAction.AddAllow(rule = SETTINGS_RULE)
  }
  ```
  в конец тела `FileActionSpec` (перед `})`):
  ```kotlin
      withGivens(
          nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
          case(arg1 = FileAction.AddMarketplace, arg2 = ADD_MARKETPLACE_DESCRIPTION),
          case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = REPLACE_MARKETPLACE_DESCRIPTION),
          case(arg1 = FileAction.EnablePlugin, arg2 = ENABLE_PLUGIN_DESCRIPTION),
          case(arg1 = makeTaskAllow(), arg2 = ADD_ALLOW_DESCRIPTION),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.describe()
          }
      }

      withGivens(
          nameFn = { case -> "строка после выполнения: ${case.arg1}" },
          case(arg1 = FileAction.AddMarketplace, arg2 = ADD_MARKETPLACE_REPORT),
          case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = REPLACE_MARKETPLACE_REPORT),
          case(arg1 = FileAction.EnablePlugin, arg2 = ENABLE_PLUGIN_REPORT),
          case(arg1 = makeTaskAllow(), arg2 = ADD_ALLOW_REPORT),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.report()
          }
      }

      withGivens(
          nameFn = { case -> "удаляющее: ${case.arg1}" },
          case(arg1 = FileAction.AddMarketplace, arg2 = false),
          case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = true),
          case(arg1 = FileAction.EnablePlugin, arg2 = false),
          case(arg1 = makeTaskAllow(), arg2 = false),
      ) { action, expected ->
          shouldReturnTest(expected) {
              action.isDestructive
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — падает: `Unresolved reference: AddMarketplace`
- [x] 3. Минимальный код: `FileAction.kt` целиком
  ```kotlin
  package io.github.nakulov.standards.action

  private const val WRITTEN = "записан, закоммитьте через задачу"
  private const val NO_LINK = "ссылки нет — поставлю ссылку"
  private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
  private const val LINKED = "ссылка поставлена"
  private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
  private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"
  private const val SETTINGS = ".claude/settings.json"
  private const val MARKETPLACE = "engineering-standards"
  private const val PLUGIN = "engineering-standards@engineering-standards"
  private const val REPOSITORY = "Nakulov/engineering-standards"
  private const val COMMIT = "закоммитьте через задачу"

  /**
   * Действия области файлов: файл проекта, подключение плагина в `.claude/settings.json` и ссылка на машине. Выполняет
   * `FileActionHandler` в `:adapters`.
   */
  sealed interface FileAction : Action {

      /**
       * Записать [content] в [path] от корня репозитория. [state] — что с файлом сейчас («нет», «отличается от
       * стандарта»): его знает решение шага, действие только вставляет в строку.
       */
      data class WriteFile(
          val path: String,
          val content: String,
          val state: String,
          override val isDestructive: Boolean = false,
      ) : FileAction {

          override fun describe(): String {
              return "$path: $state"
          }

          override fun report(): String {
              return "$path: $state — $WRITTEN"
          }
      }

      /**
       * Поставить символьную ссылку [link] на [target] — абсолютные пути; [isReplacingWrapper] — на месте ссылки обёртка
       * прошлой версии, она заменяется.
       */
      data class LinkFile(
          val link: String,
          val target: String,
          val isReplacingWrapper: Boolean,
          override val isDestructive: Boolean = false,
      ) : FileAction {

          override fun describe(): String {
              val state = if (isReplacingWrapper) OLD_WRAPPER else NO_LINK
              return "$link: $state"
          }

          override fun report(): String {
              val done = if (isReplacingWrapper) WRAPPER_REPLACED else LINKED
              return "$link: $done — $MACHINE_RECORD"
          }
      }

      /** Добавить маркетплейс стандарта в `extraKnownMarketplaces` — ключа нет. */
      data object AddMarketplace : FileAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "$SETTINGS: нет маркетплейса $MARKETPLACE"
          }

          override fun report(): String {
              return "$SETTINGS: маркетплейс $MARKETPLACE добавлен — $COMMIT"
          }
      }

      /** Заменить чужой источник маркетплейса стандарта; [was] — прежний источник одной строкой. Удаляющее. */
      data class ReplaceMarketplace(
          val was: String,
          override val isDestructive: Boolean = true,
      ) : FileAction {

          override fun describe(): String {
              return "$SETTINGS: источник маркетплейса $MARKETPLACE отличается: $was — заменит на github $REPOSITORY"
          }

          override fun report(): String {
              return "$SETTINGS: источник маркетплейса $MARKETPLACE заменён, было: $was — $COMMIT"
          }
      }

      /** Включить плагин стандарта в `enabledPlugins` — ключа нет или значение не `true`/`false`. */
      data object EnablePlugin : FileAction {

          override val isDestructive: Boolean = false

          override fun describe(): String {
              return "$SETTINGS: плагин $PLUGIN не включён"
          }

          override fun report(): String {
              return "$SETTINGS: плагин $PLUGIN включён — $COMMIT"
          }
      }

      /** Дописать разрешение [rule] в конец `permissions.allow`. */
      data class AddAllow(
          val rule: String,
          override val isDestructive: Boolean = false,
      ) : FileAction {

          override fun describe(): String {
              return "$SETTINGS: нет разрешения $rule"
          }

          override fun report(): String {
              return "$SETTINGS: разрешение $rule добавлено — $COMMIT"
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*FileActionSpec*'` — зелёный
- [x] 5. Падающий тест обработчика: в конец `FileActionHandlerSpecData.kt` (импорт `io.github.nakulov.standards.action.FileAction` уже есть)
  ```kotlin
  const val HANDLER_SETTINGS_PATH = "/repo/.claude/settings.json"
  const val HANDLER_FOREIGN_SOURCE = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
  const val HANDLER_MARKETPLACE_TEXT = "{\n  \"extraKnownMarketplaces\": {\n    \"engineering-standards\": {\n" +
      "      \"source\": {\n        \"source\": \"github\",\n        \"repo\": \"Nakulov/engineering-standards\"\n" +
      "      }\n    }\n  }\n}\n"
  const val HANDLER_FOREIGN_TEXT = "{\"model\": \"opus\", \"extraKnownMarketplaces\": {\"engineering-standards\": " +
      "{\"source\": {\"source\": \"directory\", \"path\": \"/tmp/standards\"}}, \"other\": {}}, \"hooks\": {}}"
  const val HANDLER_REPLACED_TEXT = "{\n  \"model\": \"opus\",\n  \"extraKnownMarketplaces\": {\n" +
      "    \"engineering-standards\": {\n      \"source\": {\n        \"source\": \"github\",\n" +
      "        \"repo\": \"Nakulov/engineering-standards\"\n      }\n    },\n    \"other\": {}\n  },\n" +
      "  \"hooks\": {}\n}\n"
  const val HANDLER_PLUGINS_TEXT = "{\"enabledPlugins\": {\"other@market\": false}, \"model\": \"opus\"}"
  const val HANDLER_ENABLED_TEXT = "{\n  \"enabledPlugins\": {\n    \"other@market\": false,\n" +
      "    \"engineering-standards@engineering-standards\": true\n  },\n  \"model\": \"opus\"\n}\n"
  const val HANDLER_ALLOW_TEXT = "{\"permissions\": {\"allow\": [\"Read\"], \"deny\": []}, \"язык\": \"русский\"}"
  const val HANDLER_ALLOWED_TEXT = "{\n  \"permissions\": {\n    \"allow\": [\n      \"Read\",\n" +
      "      \"Bash(task:*)\"\n    ],\n    \"deny\": []\n  },\n  \"язык\": \"русский\"\n}\n"

  fun makeHandlerMarketplaceReplace(): FileAction.ReplaceMarketplace {
      return FileAction.ReplaceMarketplace(was = HANDLER_FOREIGN_SOURCE)
  }

  fun makeHandlerTaskAllow(): FileAction.AddAllow {
      return FileAction.AddAllow(rule = "Bash(task:*)")
  }
  ```
  в `FileActionHandlerSpec.kt` — импорты `io.github.nakulov.standards.action.FileAction`, `io.github.nakulov.standards.task.settings.PluginSettingsFile`; строку `val handler = FileActionHandler(repository, fileSystem)` заменить на
  ```kotlin
      val handler = FileActionHandler(
          repository,
          fileSystem,
          settingsFile = PluginSettingsFile(repository, fileSystem),
      )
  ```
  в конец тела спеки (перед `})`):
  ```kotlin
      given(name = "settings.json нет — маркетплейс") {
          `when` {
              handler.perform(FileAction.AddMarketplace)
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_MARKETPLACE_TEXT
              }
          }
      }

      given(name = "чужой источник маркетплейса, чужие ключи") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_SETTINGS_PATH,
              text = HANDLER_FOREIGN_TEXT,
          )
          `when` {
              handler.perform(makeHandlerMarketplaceReplace())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_REPLACED_TEXT
              }
          }
      }

      given(name = "в enabledPlugins чужой плагин") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_SETTINGS_PATH,
              text = HANDLER_PLUGINS_TEXT,
          )
          `when` {
              handler.perform(FileAction.EnablePlugin)
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_ENABLED_TEXT
              }
          }
      }

      given(name = "в allow чужое разрешение, кириллица в ключе") {
          makeHandlerFile(
              fileSystem,
              path = HANDLER_SETTINGS_PATH,
              text = HANDLER_ALLOW_TEXT,
          )
          `when` {
              handler.perform(makeHandlerTaskAllow())
              then {
                  makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_ALLOWED_TEXT
              }
          }
      }
  ```
- [x] 6. Запустить `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — падает: `'when' expression must be exhaustive` в `FileActionHandler.kt` (и `No parameter with name 'settingsFile'` в спеке)
- [x] 7. Минимальный код: `FileActionHandler.kt` целиком
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.FileAction
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.settings.PluginSettingsFile
  import jakarta.inject.Inject
  import kotlinx.serialization.json.JsonArray
  import kotlinx.serialization.json.JsonElement
  import kotlinx.serialization.json.JsonPrimitive
  import java.io.IOException
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories
  import kotlin.io.path.createSymbolicLinkPointingTo
  import kotlin.io.path.deleteIfExists
  import kotlin.io.path.writeText

  /**
   * Выполнение действий области файлов: запись от корня репозитория папки `-C`, поле `.claude/settings.json` и ссылка на
   * машине. Сбой записи — [TaskError.Failure] (код 2): шаг останавливается, отката нет, повторный `setup` перечитывает
   * факты.
   */
  class FileActionHandler
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val settingsFile: PluginSettingsFile,
  ) {

      fun perform(action: FileAction) {
          when (action) {
              is FileAction.WriteFile -> writeFile(action)
              is FileAction.LinkFile -> linkFile(action)
              FileAction.AddMarketplace, is FileAction.ReplaceMarketplace -> setMarketplace()
              FileAction.EnablePlugin -> enablePlugin()
              is FileAction.AddAllow -> addAllow(action.rule)
          }
      }

      private fun writeFile(action: FileAction.WriteFile) {
          val file = fileSystem.getPath(repository.root())
              .resolve(action.path)
          try {
              file.parent
                  .createDirectories()
              file.writeText(action.content)
          } catch (error: IOException) {
              throw createFailure(file, error)
          }
      }

      // Ссылка заменяет то, что стоит на её месте: обёртку прошлой версии от чужой программы отличило решение.
      private fun linkFile(action: FileAction.LinkFile) {
          val link = fileSystem.getPath(action.link)
          try {
              link.parent
                  .createDirectories()
              link.deleteIfExists()
              link.createSymbolicLinkPointingTo(fileSystem.getPath(action.target))
          } catch (error: IOException) {
              throw createFailure(link, error)
          }
      }

      // Источник — целиком эталон: и новый маркетплейс, и замена чужого.
      private fun setMarketplace() {
          setSettingsValue(
              parentKey = PluginSettingsFile.MARKETPLACES,
              key = PluginSettingsFile.MARKETPLACE_NAME,
              value = PluginSettingsFile.STANDARD_MARKETPLACE,
          )
      }

      private fun enablePlugin() {
          setSettingsValue(
              parentKey = PluginSettingsFile.ENABLED_PLUGINS,
              key = PluginSettingsFile.PLUGIN,
              value = JsonPrimitive(value = true),
          )
      }

      // Правило — в конец allow: правила проекта остаются на своих местах.
      private fun addAllow(rule: String) {
          val allow = settingsFile.getAllow(settingsFile.read())
          setSettingsValue(
              parentKey = PluginSettingsFile.PERMISSIONS,
              key = PluginSettingsFile.ALLOW,
              value = JsonArray(content = allow + JsonPrimitive(value = rule)),
          )
      }

      // Файл перечитывается на каждое действие: предыдущее действие прохода уже записало своё поле.
      private fun setSettingsValue(
          parentKey: String,
          key: String,
          value: JsonElement,
      ) {
          val settings = settingsFile.setValue(
              settings = settingsFile.read(),
              parentKey = parentKey,
              key = key,
              value = value,
          )
          settingsFile.write(settings)
      }

      // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
      private fun createFailure(file: Path, error: IOException): TaskError.Failure {
          return TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
      }
  }
  ```
- [x] 8. Запустить `./gradlew :adapters:test --tests '*FileActionHandlerSpec*'` — зелёный
- [x] 9. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (Dagger собирает `FileActionHandler` с новым `PluginSettingsFile` по `@Inject`)
- [x] 10. Коммит «Действия подключения плагина и их выполнение» — тесты и код вместе

### Приёмка
- [x] Действия подключения выполняются: чужие ключи и порядок сохраняются, новый ключ — в конце, недостающие объекты создаются — спекой обработчика
- [x] Крайние случаи: файла нет, чужой источник, чужой плагин, чужие разрешения, кириллица
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 3: решение подключения в ядре
**Объём:** `PluginState.kt`, `MarketplaceState.kt`, `PluginSettingsFacts.kt` + спека + данные — факты и решение; ≈ 5 файлов

### Задача 4: Факты и `decidePluginSettings`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PluginState.kt` — состояние плагина
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MarketplaceState.kt` — состояние маркетплейса
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettingsFacts.kt` — факты и решение
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/PluginSettingsFactsSpec.kt` — таблица решений
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/PluginSettingsFactsSpecData.kt` — факты и результаты

- [x] 1. Падающий тест: `PluginSettingsFactsSpecData.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  const val PLUGIN_AREA = "подключение"
  const val PLUGIN_TASK_RULE = "Bash(task:*)"
  const val PLUGIN_JOURNAL_RULE = "Edit(/plans/journal/**)"
  const val PLUGIN_FOREIGN_SOURCE = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
  const val PLUGIN_STANDARD_NOTE = ".claude/settings.json: репозиторий стандарта — маркетплейс и enabledPlugins " +
      "не пишутся: подключение через claude --plugin-dir ."
  const val PLUGIN_DISABLED_DEVIATION = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
      "выключен проектом (false) — стандарт не переписывает решение проекта"

  fun makeConnectedPluginFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Standard,
          plugin = PluginState.ENABLED,
          allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
      )
  }

  fun makeEmptyPluginFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = emptyList(),
      )
  }

  fun makeForeignMarketplaceFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Other(was = PLUGIN_FOREIGN_SOURCE),
          plugin = PluginState.ENABLED,
          allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
      )
  }

  fun makeDisabledPluginFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Standard,
          plugin = PluginState.DISABLED_BY_PROJECT,
          allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
      )
  }

  fun makeTaskRuleOnlyFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Standard,
          plugin = PluginState.ENABLED,
          allow = listOf("Read", PLUGIN_TASK_RULE),
      )
  }

  fun makeBareStandardRepositoryFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = true,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = emptyList(),
      )
  }

  fun makeAllowedStandardRepositoryFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = true,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
      )
  }

  fun makeConnectedPluginResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = emptyList(),
          messages = emptyList(),
      )
  }

  fun makeEmptySettingsResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = listOf(
              FileAction.AddMarketplace,
              FileAction.EnablePlugin,
              FileAction.AddAllow(rule = PLUGIN_TASK_RULE),
              FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE),
          ),
          messages = emptyList(),
      )
  }

  fun makeForeignMarketplaceResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = listOf(FileAction.ReplaceMarketplace(was = PLUGIN_FOREIGN_SOURCE)),
          messages = emptyList(),
      )
  }

  fun makeDisabledPluginResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = PLUGIN_DISABLED_DEVIATION)),
      )
  }

  fun makeJournalRuleResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = listOf(FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE)),
          messages = emptyList(),
      )
  }

  fun makeBareStandardRepositoryResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = listOf(
              FileAction.AddAllow(rule = PLUGIN_TASK_RULE),
              FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE),
          ),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = PLUGIN_STANDARD_NOTE)),
      )
  }

  fun makeAllowedStandardRepositoryResult(): StepResult {
      return StepResult(
          area = PLUGIN_AREA,
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = PLUGIN_STANDARD_NOTE)),
      )
  }
  ```
  `PluginSettingsFactsSpec.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class PluginSettingsFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "подключение: ${case.arg1}" },
          case(arg1 = "всё по стандарту", arg2 = makeConnectedPluginFacts(), arg3 = makeConnectedPluginResult()),
          case(arg1 = "пустые настройки", arg2 = makeEmptyPluginFacts(), arg3 = makeEmptySettingsResult()),
          case(
              arg1 = "чужой источник маркетплейса",
              arg2 = makeForeignMarketplaceFacts(),
              arg3 = makeForeignMarketplaceResult(),
          ),
          case(arg1 = "плагин выключен проектом", arg2 = makeDisabledPluginFacts(), arg3 = makeDisabledPluginResult()),
          case(arg1 = "нет одного разрешения", arg2 = makeTaskRuleOnlyFacts(), arg3 = makeJournalRuleResult()),
          case(
              arg1 = "репозиторий стандарта без разрешений",
              arg2 = makeBareStandardRepositoryFacts(),
              arg3 = makeBareStandardRepositoryResult(),
          ),
          case(
              arg1 = "репозиторий стандарта с разрешениями",
              arg2 = makeAllowedStandardRepositoryFacts(),
              arg3 = makeAllowedStandardRepositoryResult(),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decidePluginSettings()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*PluginSettingsFactsSpec*'` — падает: `Unresolved reference: PluginSettingsFacts`
- [x] 3. Минимальный код: `PluginState.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  /**
   * Плагин стандарта в `enabledPlugins`: [MISSING] — ключа нет или значение не `true`/`false`, [ENABLED] — `true`,
   * [DISABLED_BY_PROJECT] — `false`: решение проекта, стандарт его не переписывает.
   */
  enum class PluginState {
      MISSING,
      ENABLED,
      DISABLED_BY_PROJECT,
  }
  ```
  `MarketplaceState.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  /** Маркетплейс стандарта в `extraKnownMarketplaces`: ключа нет, источник стандарта или чужой. */
  sealed interface MarketplaceState {

      data object Missing : MarketplaceState

      data object Standard : MarketplaceState

      /** Чужой источник; [was] — он же одной строкой для отчёта. */
      data class Other(
          val was: String,
      ) : MarketplaceState
  }
  ```
  `PluginSettingsFacts.kt`
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.FileAction

  private const val AREA = "подключение"
  private const val SETTINGS = ".claude/settings.json"
  private const val PLUGIN = "engineering-standards@engineering-standards"
  private const val STANDARD_REPOSITORY = "$SETTINGS: репозиторий стандарта — маркетплейс и enabledPlugins не " +
      "пишутся: подключение через claude --plugin-dir ."
  private const val DISABLED = "$SETTINGS: плагин $PLUGIN выключен проектом (false) — стандарт не переписывает " +
      "решение проекта"

  // Журналы и сообщение коммита — без запроса доступа.
  private val RULES = listOf("Bash(task:*)", "Edit(/plans/journal/**)")

  /**
   * Факты подключения плагина в `.claude/settings.json`: [isStandardRepository] — репозиторий самого стандарта,
   * [allow] — строки `permissions.allow` проекта.
   */
  data class PluginSettingsFacts(
      val isStandardRepository: Boolean,
      val marketplace: MarketplaceState,
      val plugin: PluginState,
      val allow: List<String>,
  )

  /**
   * Подключение плагина: стандарт владеет маркетплейсом, `enabledPlugins` и своими разрешениями; недостающее
   * дописывается, чужое не трогается. Чужой источник маркетплейса — удаляющее действие (`--confirm`); плагин выключен
   * проектом — отклонение без действия. В репозитории стандарта плагин подключается `--plugin-dir` — только разрешения
   * и заметка.
   */
  fun PluginSettingsFacts.decidePluginSettings(): StepResult {
      val allowActions = RULES.filter { rule -> rule !in allow }
          .map { rule -> FileAction.AddAllow(rule = rule) }
      if (isStandardRepository) {
          return StepResult(
              area = AREA,
              actions = allowActions,
              messages = listOf(StepMessage(kind = MessageKind.NOTE, text = STANDARD_REPOSITORY)),
          )
      }
      val messages = if (plugin == PluginState.DISABLED_BY_PROJECT) {
          listOf(StepMessage(kind = MessageKind.DEVIATION, text = DISABLED))
      } else {
          emptyList()
      }
      return StepResult(
          area = AREA,
          actions = listOfNotNull(findMarketplaceAction(), findPluginAction()) + allowActions,
          messages = messages,
      )
  }

  private fun PluginSettingsFacts.findMarketplaceAction(): FileAction? {
      return when (marketplace) {
          MarketplaceState.Missing -> FileAction.AddMarketplace
          MarketplaceState.Standard -> null
          is MarketplaceState.Other -> FileAction.ReplaceMarketplace(was = marketplace.was)
      }
  }

  private fun PluginSettingsFacts.findPluginAction(): FileAction? {
      return when (plugin) {
          PluginState.MISSING -> FileAction.EnablePlugin
          PluginState.ENABLED, PluginState.DISABLED_BY_PROJECT -> null
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*PluginSettingsFactsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (порог покрытия `:core` 100)
- [x] 6. Коммит «Решение подключения плагина в ядре» — тест и код вместе

### Приёмка
- [x] Решение даёт действия и строки по таблице груминга: стандарт — только разрешения и `[заметка]`, `false` проекта — `[отклонение]` без действия, чужой источник — `ReplaceMarketplace`
- [x] Крайние случаи: пустые настройки, одно разрешение из двух, репозиторий стандарта с разрешениями и без
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 4: факты подключения собираются
**Объём:** `SettingsFactSource.kt`, `FactSource.kt` — порт; `SettingsFacts.kt` + спека + данные — сборщик; `AdapterFactSource.kt` + спека — делегирование; ≈ 7 файлов

### Задача 5: Сборщик `SettingsFacts`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt` — факты из `settings.json` и манифеста
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/SettingsFactsSpec.kt` — сборщик на Jimfs
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/SettingsFactsSpecData.kt` — тексты и факты

- [x] 1. Падающий тест: `SettingsFactsSpecData.kt` (`ROOT = "/repo"` — `GitFactsSpecData.kt:7`, `makeFactsFile` — `FileFactsSpecData.kt`, тот же пакет)
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.setup.MarketplaceState
  import io.github.nakulov.standards.setup.PluginSettingsFacts
  import io.github.nakulov.standards.setup.PluginState
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.createDirectories

  const val SETTINGS_FACTS_PATH = "/repo/.claude/settings.json"
  const val MANIFEST_FACTS_PATH = "/repo/.claude-plugin/plugin.json"
  const val SETTINGS_FACTS_TASK_RULE = "Bash(task:*)"
  const val SETTINGS_FACTS_JOURNAL_RULE = "Edit(/plans/journal/**)"
  const val CONNECTED_SETTINGS_TEXT = "{\"extraKnownMarketplaces\": {\"engineering-standards\": {\"source\": " +
      "{\"repo\": \"Nakulov/engineering-standards\", \"source\": \"github\"}}}, \"enabledPlugins\": " +
      "{\"engineering-standards@engineering-standards\": true}, \"permissions\": {\"allow\": [\"Bash(task:*)\", " +
      "\"Edit(/plans/journal/**)\"]}}"
  const val FOREIGN_SETTINGS_TEXT = "{\"extraKnownMarketplaces\": {\"engineering-standards\": {\"source\": " +
      "{\"source\": \"directory\", \"path\": \"/tmp/standards\"}}}}"
  const val FOREIGN_SETTINGS_WAS = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
  const val DISABLED_SETTINGS_TEXT = "{\"enabledPlugins\": {\"engineering-standards@engineering-standards\": false}}"
  const val STRING_PLUGIN_SETTINGS_TEXT = "{\"enabledPlugins\": {\"engineering-standards@engineering-standards\": " +
      "\"true\"}}"
  const val MIXED_ALLOW_SETTINGS_TEXT = "{\"permissions\": {\"allow\": [\"Read\", 1, {\"x\": true}, " +
      "\"Bash(task:*)\"]}}"
  const val STANDARD_MANIFEST_TEXT = "{\"name\": \"engineering-standards\", \"version\": \"1.0.0\"}"
  const val OTHER_MANIFEST_TEXT = "{\"name\": \"other-plugin\"}"
  const val BROKEN_MANIFEST_TEXT = "{\"a\""
  const val BROKEN_MANIFEST_MESSAGE = ".claude-plugin/plugin.json: не разбирается как JSON — поправьте вручную: " +
      "Unexpected JSON token at offset 3: Expected colon ':', but had 'EOF' instead at path: \$\nJSON input: {\"a\""
  const val UNREADABLE_MANIFEST_MESSAGE = "/repo/.claude-plugin/plugin.json: не прочитан — проверьте права"

  // Папка на месте манифеста: Jimfs не проверяет права, чтение падает на папке.
  fun makeManifestFolder(fileSystem: FileSystem): Path {
      return fileSystem.getPath(MANIFEST_FACTS_PATH)
          .createDirectories()
  }

  fun makeEmptyPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = emptyList(),
      )
  }

  fun makeConnectedPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Standard,
          plugin = PluginState.ENABLED,
          allow = listOf(SETTINGS_FACTS_TASK_RULE, SETTINGS_FACTS_JOURNAL_RULE),
      )
  }

  fun makeForeignPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Other(was = FOREIGN_SETTINGS_WAS),
          plugin = PluginState.MISSING,
          allow = emptyList(),
      )
  }

  fun makeDisabledPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.DISABLED_BY_PROJECT,
          allow = emptyList(),
      )
  }

  fun makeMixedAllowPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = false,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = listOf("Read", SETTINGS_FACTS_TASK_RULE),
      )
  }

  fun makeStandardRepositoryPluginSettingsFacts(): PluginSettingsFacts {
      return PluginSettingsFacts(
          isStandardRepository = true,
          marketplace = MarketplaceState.Missing,
          plugin = PluginState.MISSING,
          allow = emptyList(),
      )
  }
  ```
  `SettingsFactsSpec.kt`
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
  import io.github.nakulov.kotestkit.withGivens
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.settings.PluginSettingsFile
  import io.kotest.core.spec.IsolationMode
  import io.kotest.core.spec.style.BehaviorSpec
  import io.mockk.every
  import io.mockk.mockk

  class SettingsFactsSpec : BehaviorSpec({
      isolationMode = IsolationMode.InstancePerRoot

      val fileSystem = makeFactsFileSystem()
      val repository = mockk<GitRepository> {
          every { root() } returns ROOT
      }
      val facts = SettingsFacts(
          repository,
          fileSystem,
          settingsFile = PluginSettingsFile(repository, fileSystem),
      )

      shouldReturnTest(expected = makeEmptyPluginSettingsFacts(), options = TestOptions(name = "файлов нет")) {
          facts.getPluginSettings()
      }

      withGivens(
          nameFn = { case -> "settings.json: ${case.arg1}" },
          case(arg1 = "по стандарту", arg2 = CONNECTED_SETTINGS_TEXT, arg3 = makeConnectedPluginSettingsFacts()),
          case(arg1 = "чужой маркетплейс", arg2 = FOREIGN_SETTINGS_TEXT, arg3 = makeForeignPluginSettingsFacts()),
          case(arg1 = "плагин false", arg2 = DISABLED_SETTINGS_TEXT, arg3 = makeDisabledPluginSettingsFacts()),
          case(arg1 = "плагин строкой", arg2 = STRING_PLUGIN_SETTINGS_TEXT, arg3 = makeEmptyPluginSettingsFacts()),
          case(
            arg1 = "нестроковые в allow",
            arg2 = MIXED_ALLOW_SETTINGS_TEXT,
            arg3 = makeMixedAllowPluginSettingsFacts(),
        ),
      ) { name, text, expected ->
          makeFactsFile(
              fileSystem,
              path = SETTINGS_FACTS_PATH,
              text = text,
          )
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.getPluginSettings()
          }
      }

      withGivens(
          nameFn = { case -> "манифест: ${case.arg1}" },
          case(arg1 = "стандарт", arg2 = STANDARD_MANIFEST_TEXT, arg3 = makeStandardRepositoryPluginSettingsFacts()),
          case(arg1 = "другой плагин", arg2 = OTHER_MANIFEST_TEXT, arg3 = makeEmptyPluginSettingsFacts()),
      ) { name, text, expected ->
          makeFactsFile(
              fileSystem,
              path = MANIFEST_FACTS_PATH,
              text = text,
          )
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.getPluginSettings()
          }
      }

      given(name = "манифест не JSON") {
          makeFactsFile(
              fileSystem,
              path = MANIFEST_FACTS_PATH,
              text = BROKEN_MANIFEST_TEXT,
          )
          shouldThrowWithMessageTest<TaskError.Failure>(message = BROKEN_MANIFEST_MESSAGE) {
              facts.getPluginSettings()
          }
      }

      given(name = "на месте манифеста папка") {
          makeManifestFolder(fileSystem)
          shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_MANIFEST_MESSAGE) {
              facts.getPluginSettings()
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*SettingsFactsSpec*'` — падает: `Unresolved reference: SettingsFacts`
- [x] 3. Минимальный код: `SettingsFacts.kt`
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.setup.MarketplaceState
  import io.github.nakulov.standards.setup.PluginSettingsFacts
  import io.github.nakulov.standards.setup.PluginState
  import io.github.nakulov.standards.task.cli.TaskError
  import io.github.nakulov.standards.task.git.GitRepository
  import io.github.nakulov.standards.task.settings.PluginSettingsFile
  import jakarta.inject.Inject
  import kotlinx.serialization.SerializationException
  import kotlinx.serialization.json.Json
  import kotlinx.serialization.json.JsonElement
  import kotlinx.serialization.json.JsonObject
  import kotlinx.serialization.json.JsonPrimitive
  import java.io.IOException
  import java.nio.file.FileSystem
  import java.nio.file.Path
  import kotlin.io.path.notExists
  import kotlin.io.path.readText

  private const val MANIFEST = ".claude-plugin/plugin.json"
  private const val NAME = "name"
  private const val STANDARD_NAME = "engineering-standards"

  /**
   * Факты подключения плагина: `.claude/settings.json` — через [PluginSettingsFile], признак репозитория самого
   * стандарта — `name` манифеста `.claude-plugin/plugin.json` от корня репозитория. Отдельно от [FileFacts]: там 10
   * функций — порог `TooManyFunctions`.
   */
  class SettingsFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val settingsFile: PluginSettingsFile,
  ) {

      // Нестроковые элементы allow в факты не попадают и в файле остаются: их не пишет стандарт.
      fun getPluginSettings(): PluginSettingsFacts {
          val settings = settingsFile.read()
          return PluginSettingsFacts(
              isStandardRepository = isStandardRepository(),
              marketplace = findMarketplaceState(settings),
              plugin = findPluginState(settings),
              allow = settingsFile.getAllow(settings)
                  .filterIsInstance<JsonPrimitive>()
                  .filter { item -> item.isString }
                  .map { item -> item.content },
          )
      }

      // Нет манифеста — не стандарт; битый — сбой: от признака зависит, пишется ли маркетплейс.
      private fun isStandardRepository(): Boolean {
          val manifest = fileSystem.getPath(repository.root())
              .resolve(MANIFEST)
          if (manifest.notExists()) return false
          val name = (parseManifest(manifest) as? JsonObject)?.get(NAME)
          return name == JsonPrimitive(value = STANDARD_NAME)
      }

      // Сообщение kotlinx — как есть, как в PluginSettingsFile: в нём смещение до места ошибки.
      private fun parseManifest(manifest: Path): JsonElement {
          return try {
              Json.parseToJsonElement(manifest.readText())
          } catch (error: SerializationException) {
              throw TaskError.Failure(
                  message = "$MANIFEST: не разбирается как JSON — поправьте вручную: ${error.message}",
                  cause = error,
              )
          } catch (error: IOException) {
              throw TaskError.Failure(message = "$manifest: не прочитан — проверьте права", cause = error)
          }
      }

      private fun findMarketplaceState(settings: JsonObject): MarketplaceState {
          val marketplaces = settingsFile.getObject(settings, PluginSettingsFile.MARKETPLACES)
          val current = marketplaces[PluginSettingsFile.MARKETPLACE_NAME]
          return when (current) {
              null -> MarketplaceState.Missing
              PluginSettingsFile.STANDARD_MARKETPLACE -> MarketplaceState.Standard
              else -> MarketplaceState.Other(was = current.toString())
          }
      }

      // Значение не true/false — как нет ключа: стандарт перезапишет его на true.
      private fun findPluginState(settings: JsonObject): PluginState {
          val plugins = settingsFile.getObject(settings, PluginSettingsFile.ENABLED_PLUGINS)
          return when (plugins[PluginSettingsFile.PLUGIN]) {
              JsonPrimitive(value = true) -> PluginState.ENABLED
              JsonPrimitive(value = false) -> PluginState.DISABLED_BY_PROJECT
              else -> PluginState.MISSING
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*SettingsFactsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит «Сборщик фактов подключения плагина» — тест и код вместе

### Задача 6: Порт `SettingsFactSource` в `FactSource`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/SettingsFactSource.kt` — порт
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/FactSource.kt:11` — `+ SettingsFactSource`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSource.kt` — `SettingsFactSource by settings`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/SettingsFacts.kt` — реализует порт
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование

- [x] 1. Падающий тест: в `AdapterFactSourceSpec.kt` после мока `file`
  ```kotlin
      val settings = mockk<SettingsFacts> {
          every { getPluginSettings() } returns makeConnectedPluginSettingsFacts()
      }
  ```
  создание источника — 4 аргумента, все с именами (KT-FUN-5):
  ```kotlin
      val source = AdapterFactSource(
          git = git,
          gitHub = gitHub,
          file = file,
          settings = settings,
      )
  ```
  в конец тела спеки:
  ```kotlin
      shouldReturnTest(expected = makeConnectedPluginSettingsFacts()) {
          source.getPluginSettings()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — падает: `No parameter with name 'settings'` / `Unresolved reference: getPluginSettings`
- [x] 3. Минимальный код: `SettingsFactSource.kt`
  ```kotlin
  package io.github.nakulov.standards.fact

  import io.github.nakulov.standards.setup.PluginSettingsFacts

  /** Факты подключения плагина для шага `setup` — только чтение; реализация — `:adapters`. */
  interface SettingsFactSource {

      /** `.claude/settings.json` проекта и признак репозитория самого стандарта. */
      fun getPluginSettings(): PluginSettingsFacts
  }
  ```
  `FactSource.kt` — список портов:
  ```kotlin
  interface FactSource :
      GitFactSource,
      GitHubFactSource,
      FileFactSource,
      SettingsFactSource
  ```
  `AdapterFactSource.kt` целиком:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.fact.FileFactSource
  import io.github.nakulov.standards.fact.GitFactSource
  import io.github.nakulov.standards.fact.GitHubFactSource
  import io.github.nakulov.standards.fact.SettingsFactSource
  import jakarta.inject.Inject

  /** Сбор фактов для решений команд: каждая область — своим адаптером, здесь только делегирование. */
  class AdapterFactSource
  @Inject constructor(
      git: GitFacts,
      gitHub: GitHubFacts,
      file: FileFacts,
      settings: SettingsFacts,
  ) : FactSource,
      GitFactSource by git,
      GitHubFactSource by gitHub,
      FileFactSource by file,
      SettingsFactSource by settings
  ```
  `SettingsFacts.kt` — импорт `io.github.nakulov.standards.fact.SettingsFactSource`; объявление и функция:
  ```kotlin
  class SettingsFacts
  @Inject constructor(
      private val repository: GitRepository,
      private val fileSystem: FileSystem,
      private val settingsFile: PluginSettingsFile,
  ) : SettingsFactSource {

      // Нестроковые элементы allow в факты не попадают и в файле остаются: их не пишет стандарт.
      override fun getPluginSettings(): PluginSettingsFacts {
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*' --tests '*SettingsFactsSpec*'` — зелёный
- [x] 5. Запустить `./gradlew :core:check :adapters:check :app:check` — `BUILD SUCCESSFUL` (Dagger собирает `AdapterFactSource` с `SettingsFacts` по `@Inject`; моки `FactSource` в спеках `:app` — `mockk`, новый метод их не ломает)
- [x] 6. Коммит «Порт фактов подключения плагина» — тест и код вместе

### Приёмка
- [x] Факты подключения собираются из `settings.json` и манифеста — спекой сборщика
- [x] Крайние случаи: файлов нет, ключи эталона в другом порядке, плагин `false`/строкой, нестроковые `allow`, манифест другой/битый/папка
- [x] Полный набор тестов зелёный: `./gradlew build`

## PR 5: шаг подключения работает по схеме ядра
**Объём:** `SetupModule.kt` — шаг; `SetupSpecData.kt`, `detekt-baseline-main.xml`, `detekt-baseline-test.xml` — уборка; удаляются 4 файла кода и 6 спек; ≈ 4 файла + удалённые

### Задача 7: Шаг в `SetupModule`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `createPluginSettingsEntry()` вместо `Legacy(PluginSettings(…))`

Тест: не применим — сборка списка шагов графа Dagger без логики, своей спеки у `SetupModule` нет (как у шагов `createGitignoreEntry` и др.); решение проверено `PluginSettingsFactsSpec`, проводка — `./gradlew :app:check` и ручной `task setup`.

- [x] 1. Тест: не применим — см. выше
- [x] 2. —
- [x] 3. Код: в `SetupModule.kt`
  - импорты: убрать `io.github.nakulov.standards.setup.PluginSettings`, `io.github.nakulov.standards.setup.findStandardRepository`, `io.github.nakulov.standards.task.shell.TaskDirectory`; добавить `io.github.nakulov.standards.setup.decidePluginSettings`;
  - `provideEntries` — без параметра `directory`, без `val pluginRoot` и `val sessionPlugin` с комментарием над ним:
  ```kotlin
      @Provides
      fun provideEntries(
          gitHub: GitHub,
          git: Git,
          launch: Launch,
      ): List<@JvmSuppressWildcards SetupEntry> {
          val scratch = launch.getScratchDirectory()
              .toFile()
          val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
          val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
          return listOf(
              createStandardFilesEntry(),
              createPythonConfigEntry(),
              createGitignoreEntry(),
              createPluginSettingsEntry(),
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
              createTaskLinkEntry(),
          )
      }
  ```
  - после `createGitignoreEntry()`:
  ```kotlin
      private fun createPluginSettingsEntry(): SetupEntry {
          return SetupEntry.Core(
              step = SetupStep { facts ->
                  facts.getPluginSettings()
                      .decidePluginSettings()
              },
          )
      }
  ```
- [x] 4. —
- [x] 5. Запустить `./gradlew :app:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит «Шаг подключения плагина по схеме ядра»

### Задача 8: Старый шаг и свой парсер удалены
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/PluginSettings.kt`, `JsonParser.kt`, `JsonValue.kt`, `StandardRepository.kt`
- Удалить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/PluginSettingsSpec.kt`, `PluginSettingsSpecData.kt`, `JsonSpec.kt`, `JsonSpecData.kt`, `StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/setup/SetupSpecData.kt:7` — комментарий
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — строки удалённых файлов

Тест: не применим — удаление кода без пользователей после задачи 7; проверка — сборка и `grep`.

- [x] 1. Тест: не применим — см. выше
- [x] 2. —
- [x] 3. Код:
  - удалить 10 файлов выше: `git rm <путь>` по одному файлу за вызов;
  - `SetupSpecData.kt:7` — `// (LabelsSpec, FindRuffOutput и другие); своей спеки у Setup больше нет.`;
  - в обоих бейзлайнах удалить (Edit) строки `<ID>…</ID>`, где после правила стоит имя удалённого файла: `JsonParser.kt`, `JsonValue.kt`, `PluginSettings.kt`, `PluginSettingsSpec.kt`, `PluginSettingsSpecData.kt`, `JsonSpec.kt`, `JsonSpecData.kt`, `StandardRepository.kt`, `StandardRepositorySpec.kt`, `StandardRepositorySpecData.kt`.
- [x] 4. Запустить `grep -c -e JsonParser -e JsonValue -e PluginSettings -e JsonSpec -e StandardRepository scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — `0` у обоих; `grep -rln -e findStandardRepository -e JsonParser -e 'setup\.PluginSettings\b' scripts --include='*.kt'` — пусто (`\b` отсекает `PluginSettingsFacts`)
- [x] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL`
- [x] 6. Коммит «Удалены старый шаг подключения и свой JSON-парсер»

### Приёмка
- [x] `task setup` подключает плагин по схеме ядра; `JsonParser.kt` и `JsonValue.kt` удалены
- [x] Крайние случаи: репозиторий стандарта — по манифесту, а не по корню плагина
- [x] Полный набор тестов зелёный: `./gradlew build`
- [x] Последний блок: критерии цели из «Обзора» — по пунктам (ручные — «После завершения») — ✋ вручную: запуск `task setup` в трёх репозиториях проверяет человек

## Открыто
- Нет

## После завершения
- Ручная проверка:
  - настроенный репозиторий: `task setup --check` → строка `[ok] подключение`, код 0;
  - проект без `Edit(/plans/journal/**)` в `allow`: `task setup` → `[исправлено] подключение: .claude/settings.json: разрешение Edit(/plans/journal/**) добавлено — закоммитьте через задачу`; `git diff .claude/settings.json` — только добавленные строки;
  - репозиторий стандарта: `task setup --check` → `[заметка] подключение: .claude/settings.json: репозиторий стандарта — …`.

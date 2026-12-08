# Проверка check в CI

**Цель:** у PR в `dev` и `long/**` есть проверка `check`, которая запускает все тесты и проверки репозитория одной командой `./gradlew check`.
**Архитектура:** корневой `check` через плагин `base` зависит от `check` модулей сборки `gradle-plugin/`; workflow `.github/workflows/check.yml` с заданием `check` вызывает `./gradlew check`. Попутно область шага `.gitignore` в `task setup` получает своё имя — строка `[ok] файлы` перестаёт повторяться.
**Стек:** Gradle (Kotlin DSL, composite build), GitHub Actions, Kotlin, Kotest + KotestKit.

---

## Ограничения
- Не трогать: `.github/workflows/publish-task.yml`, `.github/workflows/publish-gradle-plugin.yml` — решение груминга 4/5: строгая обязательная проверка (`RulesetFacts.kt:39`, `isStrict = true`) уже гарантирует, что публикуется проверенное дерево.
- Не трогать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt` и эталоны ruleset'ов — включение проверки делает существующий `task setup`; его расхождения с эталоном на этом репозитории — находка для отдельной задачи (решение груминга 2/5).
- Проверка ссылок в документах — не здесь, #395 (решение груминга 3/5).
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: workflow `check.yml` с заданием `check`; корневой `./gradlew check` охватывает и `gradle-plugin/`; область `.gitignore` в выводе `task setup`.
- Какую проблему решает, что даёт: у `dev` нет обязательной проверки, а `publish-*.yml` публикуют на каждое слияние без тестов; тесты `gradle-plugin` (`detekt-rules`, `conventions`) сейчас не запускает ничто. После слияния `task setup` включает `check` в `standards/dev` и `standards/long`.
- Как встраивается: `task setup` добавляет правило `required_status_checks` с `check` только после прогона `check` на `dev` (`RulesetFacts.kt:188`, `createStandardRulesets(hasCheckRun)`); триггер `push` в `dev` даёт этот прогон, триггер PR в `long/**` — то, что ждёт `standards/long`.
- Требования задачи #10 → чем закрыты (все — существующими спеками `:repo-checks`, которые `check` запускает на каждом PR):
  - корректность шаблонов и спека шаблонов из #35 → `TemplatesSpec`, `FindConcreteContent` (даты и `#N` вне комментариев в `templates/`) — задачи 1, 3;
  - сверка слов-команд памятки со скиллами → `FindWorkflowErrorsSpec` — задачи 1, 3;
  - все тесты `scripts/` на каждом PR в `dev` (комментарий из #145) → `./gradlew check` в `check.yml` — задачи 1, 3;
  - ссылки в документах → не здесь, #395 (решение груминга 3/5).
- Критерии цели:
  - `./gradlew check --dry-run` показывает `:gradle-plugin:detekt-rules:test` и `:gradle-plugin:conventions:test`;
  - `./gradlew check` локально — `BUILD SUCCESSFUL`;
  - `check` зелёный на PR задачи #10;
  - `GitignoreFactsSpec` проходит с областью `.gitignore`;
  - после слияния: `check` зелёный на `dev`; повторный `task setup` добавляет `check` в `standards/dev` и `standards/long`; `task setup --check` — `[ok] защита`, `.gitignore` и `файлы` отдельными строками.

## Контекст
- Задействованные файлы:
  - `build.gradle.kts` — только `plugins { … apply false }`, своей задачи `check` у корня нет;
  - `settings.gradle.kts:4` — `includeBuild("gradle-plugin")` внутри `pluginManagement`; учётные данные KotestKit — `gpr.user`, `gpr.key`;
  - `gradle-plugin/settings.gradle.kts:35` — модули `detekt-rules`, `conventions`; у корня сборки `check` нет;
  - `.github/workflows/publish-task.yml` — образец шагов: `actions/checkout@v4`, `actions/setup-java@v4` (corretto 21), `gradle/actions/setup-gradle@v4`, `-Pgpr.user`/`-Pgpr.key` из `github.actor` и `GITHUB_TOKEN`;
  - `scripts/repo-checks/.../FindRuffOutput.kt`, `FindPytestFailure.kt:34` — тесты вызывают `uv tool run`: на раннере нужен `uv`;
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt:5` — `AREA = "файлы"`, как у `StandardFilesFacts.kt:3`;
  - `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreFactsSpecData.kt:5` — `GITIGNORE_AREA = "файлы"`.
- Паттерны: шаги workflow — как в `publish-task.yml`; имена параметров у литералов Java-методов в `*.kts` — `/* имя = */` (KT-FUN-4, как в `settings.gradle.kts`).
- Зависимости: `astral-sh/setup-uv` — у проекта нет плавающего мажорного тега (`gh api repos/astral-sh/setup-uv/git/ref/tags/v10` — 404), последний выпуск `v10.4.2` (`gh api repos/astral-sh/setup-uv/releases/latest`).
- Проба (этап 1, копия репозитория во временной папке): без `base` — «Task with name 'check' not found in root project»; `task(":check")` у `gradle-plugin` — «Task with name 'check' not found in project ':gradle-plugin'»; с `base` и `dependsOn` на `:detekt-rules:check`, `:conventions:check` граф `check` содержит тесты `gradle-plugin` и тесты `:core`, `:adapters`, `:app`, `:repo-checks`.

## Структура файлов
Отвечает за состав `./gradlew check`:
- Изменить: `build.gradle.kts` — плагин `base` и зависимость корневого `check` от `check` модулей `gradle-plugin/`.

Отвечает за запуск `check` на GitHub:
- Создать: `.github/workflows/check.yml` — задание `check` для PR в `dev`, `long/**` и push в `dev`.

Отвечает за имя области шага `.gitignore` в `task setup`:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt:5` — область `.gitignore` вместо `файлы`.
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreFactsSpecData.kt:5` — ожидаемая область `.gitignore`.

≈ 4 файла → один PR.

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — один `./gradlew check` локально и в CI; состав проверок — в одном месте, в сборке.
- Решения:
  - плагин `base` у корня — без него задачи `check` у корневого проекта нет и `dependsOn` не к чему привязать (проба);
  - зависимость от `:detekt-rules:check` и `:conventions:check`, а не от `:check` сборки `gradle-plugin` — у её корня `check` нет (проба; уточнение формулировки груминга 1/4, решение то же);
  - триггеры `pull_request` в `dev` и `long/**`, `push` в `dev` — решение груминга 2/5;
  - `astral-sh/setup-uv@v10.4.2` — точный выпуск: мажорного тега нет;
  - `permissions: contents: read, packages: read` — чтение репозитория и KotestKit из GitHub Packages, ничего не пишет;
  - область `.gitignore` — константой `AREA = GITIGNORE`: имя области — имя файла, одно значение не дублируется (KT-CLASS-3).
- Как вписывается в систему: `task setup` видит прогон `check` на `dev` и сам добавляет обязательную проверку в эталоны — код `task` для этого не меняется.
- Обратная совместимость: не нужна — вывод `task setup --check` читает человек; спек на строку `[ok] файлы` от `.gitignore` вне `GitignoreFactsSpecData.kt` нет (`grep -rn '"файлы"' scripts` — только `GitignoreFacts.kt`, `StandardFilesFacts.kt` и их данные).
- Запасной: две команды в workflow (`./gradlew check` и `./gradlew -p gradle-plugin check`) — переходим, если `./gradlew check` с зависимостью на included build не выполняется по-настоящему (проба была `--dry-run`).
- Отклонено:
  - две команды в workflow основным вариантом — локальный `./gradlew check` продолжал бы пропускать `gradle-plugin`, состав проверок в двух местах;
  - публикация по `workflow_run` после `check` — повторный полный прогон уже проверенного дерева, у `workflow_run` нет фильтра `paths`;
  - расширить `FindBankIndexErrors` на все `.md` в #10 — первый прогон найдёт битые ссылки, #10 разрастётся их правкой (→ #395).

## Технические детали
- Структуры данных и изменения: `StepResult.area` шага `.gitignore` — `".gitignore"`.
- Параметры и форматы: учётные данные GPR — `-Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"` из `github.actor` и `secrets.GITHUB_TOKEN`, как в `publish-task.yml`; свойства командной строки видны и сборке `gradle-plugin` (её `settings.gradle.kts` читает те же `gpr.user`/`gpr.key`).
- Поток обработки: PR → `check.yml` → `./gradlew check` → корневой `check` (base) + `check` всех модулей `scripts/` по имени задачи + `:detekt-rules:check`, `:conventions:check` сборки `gradle-plugin`.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: обязательная проверка `check` в CI репозитория
  - [x] Задача 1: `./gradlew check` проверяет и `gradle-plugin`
  - [x] Задача 2: область `.gitignore` в выводе `task setup`
  - [x] Задача 3: workflow `check.yml`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- `check` зелёный на `dev` после слияния.
- Повторный `task setup` на этом репозитории добавляет `check` в `standards/dev` и `standards/long`; `task setup --check` — `[ok] защита`, `.gitignore` и `файлы` отдельными строками.

## PR 1: обязательная проверка `check` в CI репозитория
**Объём:** `build.gradle.kts` — состав `check`; `.github/workflows/check.yml` — запуск на GitHub; `GitignoreFacts.kt`, `GitignoreFactsSpecData.kt` — область `.gitignore`; ≈ 4 файла

### Задача 1: `./gradlew check` проверяет и `gradle-plugin`
- Изменить: `build.gradle.kts` — плагин `base`, зависимость `check` от `check` модулей `gradle-plugin/`

Тест: юнит-теста у сборочного скрипта нет — проверка формата и есть тест: граф задач `./gradlew check --dry-run`.

- [x] 1. Падающий тест: граф `check` должен содержать тесты модулей `gradle-plugin`
- [x] 2. Запустить `./gradlew check --dry-run -q` — в выводе нет строк `:gradle-plugin:detekt-rules:test` и `:gradle-plugin:conventions:test` (сейчас `gradle-plugin` в `check` не входит)
- [x] 3. Минимальный код: `build.gradle.kts` целиком
  ```kotlin
  // Плагины модулей — один раз на сборку: без apply false каждый модуль грузит Kotlin Gradle Plugin своим загрузчиком
  // классов, и модули видят разные копии плагина.
  plugins {
      // Задача check у корня: к ней привязаны проверки сборки gradle-plugin ниже.
      base
      alias(libs.plugins.kotlin.jvm) apply false
      alias(libs.plugins.ksp) apply false
  }

  // Сборка gradle-plugin/ подключена через pluginManagement, и её модули в check по имени задачи не попадают: один
  // ./gradlew check — локально и в CI — проверяет и их.
  val pluginBuild = gradle.includedBuild(/* name = */ "gradle-plugin")
  tasks.named(/* name = */ "check") {
      dependsOn(pluginBuild.task(/* path = */ ":detekt-rules:check"))
      dependsOn(pluginBuild.task(/* path = */ ":conventions:check"))
  }
  ```
- [x] 4. Запустить `./gradlew check --dry-run -q` — в выводе есть `:gradle-plugin:detekt-rules:test SKIPPED`, `:gradle-plugin:conventions:test SKIPPED`, `:core:test SKIPPED`, `:repo-checks:test SKIPPED`
- [x] 5. Запустить `./gradlew check` — `BUILD SUCCESSFUL` (это и проверки языка: тесты, detekt, порог покрытия всех модулей). Упало в модулях `gradle-plugin`, которые раньше никто не запускал, — ⚠️, остановись и сообщи: правка их кода вне объёма
- [x] 6. Коммит — `task commit --message-file <файл>`: «Корневой check проверяет и модули gradle-plugin»

### Задача 2: область `.gitignore` в выводе `task setup`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/GitignoreFacts.kt:5` — `AREA = GITIGNORE`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/GitignoreFactsSpecData.kt:5` — `GITIGNORE_AREA = ".gitignore"`

- [x] 1. Падающий тест: в `GitignoreFactsSpecData.kt` строка 5
  было:
  ```kotlin
  const val GITIGNORE_AREA = "файлы"
  ```
  стало:
  ```kotlin
  const val GITIGNORE_AREA = ".gitignore"
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitignoreFactsSpec*'` — падает: все 6 случаев, `StepResult(area=.gitignore, …)` ожидалось, а было `StepResult(area=файлы, …)`
- [x] 3. Минимальный код: в `GitignoreFacts.kt` строки 5–6
  было:
  ```kotlin
  private const val AREA = "файлы"
  private const val GITIGNORE = ".gitignore"
  ```
  стало:
  ```kotlin
  private const val GITIGNORE = ".gitignore"

  // Своя область, а не «файлы» шага копий стандарта: иначе вывод task setup --check повторяет строку [ok] файлы.
  private const val AREA = GITIGNORE
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitignoreFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе: «Область .gitignore в выводе task setup отдельно от файлов»

### Задача 3: workflow `check.yml`
- Создать: `.github/workflows/check.yml` — задание `check`

Тест: не применим — у workflow нет логики для юнит-теста; проверка — прогон `check` на PR задачи (приёмка). Проверки языка — не применимы.

- [x] 1. Создать `.github/workflows/check.yml`
  ```yaml
  # Обязательная проверка: ruleset'ы standards/dev и standards/long ждут задание check. Прогон на push в dev —
  # признак, по которому task setup включает проверку в эталоны; PR в long/** — блоки long-веток.
  name: Проверка

  on:
    pull_request:
      branches: [dev, "long/**"]
    push:
      branches: [dev]

  permissions:
    contents: read
    packages: read

  jobs:
    check:
      runs-on: ubuntu-latest
      steps:
        - uses: actions/checkout@v4
        - uses: actions/setup-java@v4
          with:
            distribution: corretto
            java-version: "21"
        # Тесты repo-checks запускают ruff и pytest через uv tool run. Мажорного тега у setup-uv нет — точный выпуск.
        - uses: astral-sh/setup-uv@v10.4.2
        - uses: gradle/actions/setup-gradle@v4
        - name: Проверка
          env:
            GPR_USER: ${{ github.actor }}
            GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
          run: ./gradlew check -Pgpr.user="$GPR_USER" -Pgpr.key="$GPR_KEY"
  ```
- [x] 2. Коммит: «Workflow check: обязательная проверка для PR в dev и long-ветки»

### Приёмка
- [ ] Что даёт этот PR — проверено: `check` запустился на PR задачи #10 и зелёный (`gh pr checks <номер PR>` — строка `check` со статусом `pass`)
- [ ] Крайние случаи обработаны: `check` упал на загрузке KotestKit (401/403 от `maven.pkg.github.com`) — ⚠️, остановись: доступ пакета решает пользователь (см. «Открыто»)
- [ ] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам, кроме ручных после слияния

## Открыто
- Чтение KotestKit из GitHub Packages токеном `GITHUB_TOKEN` этого репозитория — предполагаю, что работает (пакет одного владельца); проверить `gh api` не удалось — у токена `gh` нет `read:packages`. Не сработает — пользователь даёт репозиторию доступ в настройках пакета KotestKit («Manage Actions access») — до приёмки PR 1.

## После завершения
- Ручная проверка: слить PR → на вкладке Actions `check` зелёный для push в `dev` → `task setup` на этом репозитории → `task setup --check`: `[ok] защита`, отдельные строки `.gitignore` и `файлы`; `gh api repos/Nakulov/engineering-standards/rules/branches/dev` содержит `required_status_checks` с `check`.

# KotestKit работает по стандарту

**Цель:** проверить на KotestKit, что существующий проект получает всё сделанное в стандарте и работает по нему: `task setup`, плагин Claude Code, `task`, `standards.kotlin`, полный цикл задачи.
**Архитектура:** исследование-пилот. Проверки 1–6 груминга идут по порядку; изменения в KotestKit — четырьмя PR через его собственные задачи (`task new` → `task start` → `task pr` → `task done`); каждая находка — комментарий в #377 с исходом. В engineering-standards файлы не меняются.
**Стек:** `task` (setup, new, groomed, start, commit, pr, done), плагин Claude Code из маркетплейса `engineering-standards`, Gradle-плагин `standards.kotlin` из GitHub Packages (detekt, ktlint, Kover), GitHub Actions KotestKit.

---

## Ограничения
- Не трогать: файлы engineering-standards — по ходу пилота стандарт не правится; нужна правка — `task new` в engineering-standards и «→ #N» в комментарии находки (груминг, «находки пилота»).
- KotestKit публичный: в находках, задачах и PR — без продуктовых имён и макетов, примеры абстрактные.
- Коммиты, задачи и PR в KotestKit — на русском: язык приходит с плагином (`rules/language.md:1`, груминг 2/4).
- Команды — из папки engineering-standards с `-C`/`-p`: `task -C /Users/nakulov/projects/KotestKit …`, `git -C /Users/nakulov/projects/KotestKit …`, `/Users/nakulov/projects/KotestKit/gradlew -p /Users/nakulov/projects/KotestKit …`. Сессия Claude в папке KotestKit (проверки 2, 4, 5) — запускает пользователь.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: подключение KotestKit к стандарту и полный цикл одной его задачи — как опыт.
- Какую проблему решает, что даёт: стандарт ни разу не подключался к существующему проекту; находки на маленьком проекте исправляются до второго пилота ui-design-system (#24).
- Как встраивается: #24 blocked by #377; находки о выпуске — вход для #38, о смене стандарта посреди задачи — для #23.
- Срок: до слияния KotestKit #50; проверки 5–6 наблюдаются, пока пилот идёт, и закрытие не держат.
- Критерии цели (груминг 4/4):
  - проверка 1: `task setup --check` / `task setup` на существующем репозитории (доска 9, свои шаблоны, `.claude/settings.json`) — выполнена, вывод в находке;
  - проверка 2: плагин ставится из маркетплейса после слияния PR с `settings.json`; `task` ставится и обновляется по README «Подключение» с нуля;
  - проверка 3: `standards.kotlin` подключён, `./gradlew check` гоняет detekt и Kover, решение по существующим нарушениям принято;
  - проверка 4: `/groom` → `/decompose` → `/execute` → `task done` на KotestKit #50, #50 слита по стандарту;
  - у каждой находки в #377 есть исход: исправлена / задача «→ #N» / отклонена с причиной;
  - проверки 5 (хук `SessionStart` после сжатия) и 6 (стандарт сменился посреди задачи) — наблюдения записаны, если случились.

## Контекст
- Задействованные файлы:
  - `docs/commands/setup.md` — `task setup`, `--confirm`, `--check`, коды выхода;
  - `README.md:39` — «Подключение»: `.claude/settings.json`, установка `task`, плагин `standards.kotlin`;
  - `gradle-plugin/conventions/src/main/kotlin/io/github/nakulov/standards/gradle/StandardsKotlinPlugin.kt` — сам ставит detekt и Kover, бейзлайн `detekt-baseline.xml` (detekt берёт `-main`/`-test`), порог `standards { coverageMinBound }` обязателен (`:35`);
  - `.github/workflows/publish-gradle-plugin.yml` — версия `1.0.<номер запуска>`, сборка на JDK 21;
  - KotestKit: `settings.gradle.kts` (без репозитория стандарта), `build.gradle.kts` и `serialization/build.gradle.kts` (свой `kover { … minBound(100) }`), `gradle/libs.versions.toml`, `.github/workflows/{build,release}.yml` (JDK 17, без учётных данных GitHub Packages), `.claude/skills/{groom,take}/SKILL.md`, `tools/board.sh`, `WORKFLOW.md`, `TESTING.md`, `README.md:86` (ссылка на `TESTING.md`).
- Паттерны: подключение репозитория GitHub Packages с `gpr.user`/`gpr.key` — `settings.gradle.kts:19` этого репозитория; передача токена в CI — `publish-gradle-plugin.yml:28`.
- Зависимости: #378 сделан (PR #382); последняя версия плагина на 2026-12-08 — `1.0.1` (`gh run list --workflow publish-gradle-plugin.yml` → запуск 1, success).

## Структура файлов
Все пути — в KotestKit (`/Users/nakulov/projects/KotestKit`); в engineering-standards файлов нет.
- PR 1 — что выдал `task setup`:
  - Создать: `.claude/settings.json` — маркетплейс, плагин, разрешения;
  - Создать: `.github/ISSUE_TEMPLATE/{bug,epic,research}.md`, `.github/ISSUE_TEMPLATE/config.yml` — шаблоны стандарта;
  - Изменить: `.github/ISSUE_TEMPLATE/task.md`, `.github/pull_request_template.md` — заменяются шаблонами стандарта;
  - Создать: `.editorconfig` — отступы и длина строки для ktlint;
  - Изменить: `.gitignore` — общий блок стандарта;
  - Изменить: `.github/workflows/build.yml` — задание `build` → `check`: ruleset стандарта требует проверку `check` (вывод `--check`, «прогона check на dev нет»); ➕ изменено при выполнении, согласовано 2026-12-08.
- PR 2 — чистка того, о чём setup не знает:
  - Удалить: `.claude/skills/groom/SKILL.md`, `.claude/skills/take/SKILL.md` — старые копии скиллов, их заменяет плагин;
  - Удалить: `tools/board.sh` — доску ведёт `task`;
  - Удалить: `WORKFLOW.md` — процесс описан стандартом;
  - Удалить: `TESTING.md` — правила тестов в банке; удаляется после сверки (Задача 4);
  - Изменить: `README.md:86` — ссылка на `TESTING.md` → на банк.
- PR 3 — `standards.kotlin`:
  - Изменить: `settings.gradle.kts:1` — репозиторий GitHub Packages стандарта в `pluginManagement`;
  - Изменить: `gradle/libs.versions.toml` — версия и плагин `standards-kotlin`, без `kover`;
  - Изменить: `build.gradle.kts` — `standards.kotlin` вместо `kover`, порог через `standards { }`;
  - Изменить: `serialization/build.gradle.kts` — то же для модуля;
  - Изменить: `.github/workflows/build.yml`, `.github/workflows/release.yml` — учётные данные GitHub Packages;
  - Создать (если бейзлайн): `detekt-baseline-main.xml`, `detekt-baseline-test.xml`, `serialization/detekt-baseline-main.xml`, `serialization/detekt-baseline-test.xml` — нарушения на момент подключения.
- PR 4 — KotestKit #50 своим циклом: файлы определит план #50 (по задаче: `JsonTestScope.kt`, `JsonTest.kt`, тесты, README).

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — сначала `task setup --check` на неочищенном репозитории (вывод — первая находка), затем `task setup`, ручная чистка отдельным PR, затем `standards.kotlin`, затем полный цикл на #50.
- Решения:
  - каждое изменение KotestKit — своя задача KotestKit через `task new` с телом из этого плана и `task groomed` без отдельного `/groom`: решения уже приняты на груминге #377 — повторный груминг ничего не решает; полный цикл со скиллами проверяется на #50;
  - находка — комментарий в #377 «Что случилось / Где / Чем помешало / Исход» (груминг, «находки пилота»);
  - `TESTING.md` удаляется только после сверки с банком: правило, которого нет в банке, — находка и задача в engineering-standards до удаления (груминг, раскладка (2));
  - порог покрытия KotestKit остаётся `100` — переносится в `standards { coverageMinBound = 100 }` (KT-TEST-7: порог не снижается);
  - Kover ставит `standards.kotlin` (`StandardsKotlinPlugin.kt:93`) — свой `alias(libs.plugins.kover)` убирается, чтобы на classpath не было двух объявлений плагина;
  - версия `standards.kotlin` — в каталоге `libs.versions.toml`, как остальные плагины KotestKit;
  - учётные данные GitHub Packages в CI — строками в `~/.gradle/gradle.properties` раннера (папка создаётся `mkdir -p`): их видят все вызовы Gradle задания (сборка, `:properties`, публикация), без `-P` в каждой команде.
- Как вписывается в систему: KotestKit переходит на доску, шаблоны и процесс стандарта; выпуск (#52 и следующие) идёт по-старому, находки о нём — вход для #38.
- Обратная совместимость: не нужна — внутренний процесс KotestKit, API библиотеки не меняется.
- Запасной: токен CI — PAT `read:packages` в секрете KotestKit `GPR_KEY` — переходим, если `GITHUB_TOKEN` не читает пакет engineering-standards (401/403 при разрешении `standards.kotlin` в CI).
- Отклонено:
  - переписать #24 под KotestKit — ссылки на ui-design-system в истории, пункт про метку эпика всё равно выносить;
  - закрыть #24 — проектная специфика большого проекта остаётся не проверенной;
  - сначала вычистить KotestKit вручную — прячет главный вопрос пилота и делает руками работу setup;
  - локальный журнал `plans/journal/pilot-kotestkit.md` — вне git, сессия из KotestKit в него не пишет.

## Технические детали
- Находка — комментарий в #377, файл во временной папке сессии, публикация `gh issue comment 377 --body-file <файл>`:
  ```markdown
  **Находка пилота: <коротко>**
  - Что случилось: …
  - Где: проверка <K>, `<команда или файл>`
  - Чем помешало: …
  - Исход: исправлена (<как>) / → #N / отклонена — <причина>
  ```
  Исход неизвестен сразу — «Исход: открыт»; когда станет известен — новый комментарий «Исход находки <ссылка на комментарий>: …».
- Задача KotestKit для PR 1–3 — тело по шаблону `task` из `.github/ISSUE_TEMPLATE/task.md`, который положил setup; файл тела — во временной папке сессии.
- Учётные данные локально: `gpr.user`/`gpr.key` в `~/.gradle/gradle.properties` (README «Подключение»).
- Поток: проверка 1 → PR 1 → проверка 2 → PR 2 → PR 3 (проверка 3) → PR 4 (проверка 4) → итог; проверки 5–6 — по ходу.

## Состав работ
**Шаги реализации** (в KotestKit; находки — в #377):
- PR 1: KotestKit настроен `task setup`
  - [x] Задача 1: `task setup --check` на неочищенном KotestKit
  - [x] Задача 2: `task setup` и PR с его файлами
  - [x] Задача 3: плагин из маркетплейса и `task` с нуля
  - [x] Приёмка
- PR 2: в KotestKit нет старых копий процесса
  - [x] Задача 4: сверка `TESTING.md` с банком
  - [x] Задача 5: удаление старых файлов процесса
  - [x] Задача 6: задача KotestKit на чистку README
  - [x] Приёмка
- PR 3: `./gradlew check` KotestKit проверяет правила банка
  - [x] Задача 7: подключение `standards.kotlin` локально
  - [x] Задача 8: существующие нарушения
  - [x] Задача 9: учётные данные GitHub Packages в CI
  - [x] Приёмка
- PR 4: KotestKit #50 слита по стандарту
  - [x] Задача 10: полный цикл на KotestKit #50 — ⚠️ пройден на #61 вместо #50
  - [x] Задача 11: итог пилота
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Закрыть #377 (completed) и перевести в Done на доске — пользователь; #24 разблокируется.
- Комментарий в #24: пилот KotestKit пройден, ссылка на итог #377.

## PR 1: KotestKit настроен `task setup`
**Объём:** `.claude/settings.json`, шаблоны `.github`, `.editorconfig`, `.gitignore` — что выдал setup; `.github/workflows/build.yml` — имя проверки `check`; 10 файлов

### Задача 1: `task setup --check` на неочищенном KotestKit
Тест: не применим — опыт без кода; проверка — код выхода и вывод команды.

- [x] 1. Сверка: `task -C /Users/nakulov/projects/KotestKit setup --check` — ожидается код `1` (отклонения есть); строки по шагам: доска, шаблоны `.github`, `.claude/settings.json`. Код `2` — сбой: повторить с `TASK_DEBUG=1`, стектрейс — в находку.
- [x] 2. Разбор вывода: для каждого шага — что setup собирается сделать с доской «KotestKit» (project 9), `.github/ISSUE_TEMPLATE/task.md`, `.github/pull_request_template.md`; удаляющие шаги — отдельно (они ждут `--confirm`). Отдельно:
  - `.editorconfig` — ставит ли его setup: в KotestKit его нет, а ktlint берёт из него отступы и длину строки (`docs/code-style/kotlin/README.md:18`); не ставит — находка, и в сводке Задачи 8 нарушения отступа и длины строки помечаются как следствие;
  - `.github/workflows/*` — проверка, что setup их не трогает (`docs/commands/setup.md` и README «Подключение» о них не пишут); тронул — находка.
- [x] 3. Список файлов PR 1 — из вывода; вписать в «Структуру файлов» вместо «точный список — из вывода».
- [x] 4. Находка в #377: вывод `--check` целиком в блоке кода и оценка — что setup понял о существующем репозитории верно, что нет.

### Задача 2: `task setup` и PR с его файлами
Тест: не применим — настройка; проверка — повторный `task setup --check` с кодом `0`.

- [x] 1. Применить: `task -C /Users/nakulov/projects/KotestKit setup` — ожидается применение недостающего; удаляющие шаги печатаются, код `1`.
- [x] 2. Удаляющие шаги — показать пользователю списком и спросить: применять `--confirm` целиком или нет. Да — `task -C /Users/nakulov/projects/KotestKit setup --confirm`; нет — находка «удаляющий шаг X не применён — почему».
  ➕ Решение пользователя 2026-12-08: сначала перенести типы — `bug` → `type:bug` (2 задачи), `enhancement`, `documentation`, `build`, `process` → `type:task` (26 задач), затем `--confirm`; старые `build`, `process`, `epic` удалены `gh label delete`.
- [x] 3. Сверка: `task -C /Users/nakulov/projects/KotestKit setup --check` — код `0`. Иначе — находка: какое отклонение осталось после `setup`.
  ⚠️ Код `0` — только после слияния PR 1, прогона `check` на `dev` и второго `task setup` (ruleset `required_status_checks`); находка в #377.
- [x] 4. Задача KotestKit (#54): тело во временной папке сессии по `.github/ISSUE_TEMPLATE/task.md`, который положил setup; «Проблема»: KotestKit не подключён к стандарту; «Решение»: файлы `task setup` — по выводу Задачи 1; затем `task -C /Users/nakulov/projects/KotestKit new task --title «Стандарт подключён к KotestKit» --body-file <файл>` — ожидается «#<K1> создана → Backlog»; `task -C /Users/nakulov/projects/KotestKit groomed <K1>` — «#<K1> → Groomed». `task new` отказал (нет метки в шаблоне, нет доски) — находка.
- [x] 5. Ветка: файлы setup лежат в `dev` незакоммиченными, `task start` требует чистой папки. `git -C /Users/nakulov/projects/KotestKit stash push --include-untracked` → `task -C /Users/nakulov/projects/KotestKit start <K1> standard-setup` — «ветка task/<K1>-standard-setup от origin/dev», «#<K1> → In progress» → `git -C /Users/nakulov/projects/KotestKit stash pop`. Находка: setup на существующем репозитории оставляет файлы в `dev` до появления задачи.
- [x] ➕ 5a. Имя проверки: в `/Users/nakulov/projects/KotestKit/.github/workflows/build.yml` Edit — было `jobs:` / `  build:`, стало `jobs:` / `  check:`; CI PR 1 показывает проверку `check`.
- [x] 6. Коммит: сообщение во временной папке сессии — первая строка «Стандарт подключён к KotestKit», «Файлы:» — по одной строке на файл setup и `.github/workflows/build.yml`; `task -C /Users/nakulov/projects/KotestKit commit --message-file <файл>` — «коммит: Стандарт подключён к KotestKit».
- [x] 7. PR (KotestKit #55): тело по `.github/pull_request_template.md` (со строкой «**Автоматически:**», проверка — `./gradlew build`); `task -C /Users/nakulov/projects/KotestKit pr --title «Стандарт подключён к KotestKit» --body-file <файл> --check './gradlew build'` — ссылка на PR. Ссылку — пользователю полностью; `task -C /Users/nakulov/projects/KotestKit pr --ready` после его просмотра.
- [x] 8. После слияния (сливает пользователь): `task -C /Users/nakulov/projects/KotestKit done` — «#<K1> → Done».

### Задача 3: плагин из маркетплейса и `task` с нуля
Тест: не применим — установка; проверка — плагин в списке `/plugin`, `task --version` после установки.

- [x] 1. Плагин (пользователь): `claude` в `/Users/nakulov/projects/KotestKit` на свежем `dev` — ожидается предложение установить плагин `engineering-standards` из маркетплейса; после установки `/plugin` показывает его включённым, `/groom` есть в списке скиллов, в начале сессии — строка хука «Корень плагина: …».
  ⚠️ Предложения не было: маркетплейс добавлен молча, плагин — вручную `/plugin install …` в области project; строка хука — в контексте, не на экране; находка в #377.
- [x] 2. Старые скиллы KotestKit: в сессии из шага 1 — есть ли два `/groom` (проектный `.claude/skills/groom` и плагина) и какой вызывается. Результат — в находку: он подтверждает или отменяет нужду в PR 2.
- [x] 3. `task` с нуля (с согласия пользователя: убирает установку на машине): `mv ~/.local/share/engineering-standards/task <временная папка сессии>/task-backup` и `mv ~/.local/bin/task <временная папка сессии>/task-link-backup`; затем по README «Подключение» строка в строку: `./gradlew :app:installDist` в клоне engineering-standards — `BUILD SUCCESSFUL`; `~/.local/share/engineering-standards/task/bin/task setup` из папки KotestKit — ссылка `~/.local/bin/task` создана, `--check` — код `0`.
- [x] 4. Обновление: новая сессия `claude` в KotestKit — хук вызывает `task update`; ожидается установка последней версии из GitHub Packages (строка `task update` в выводе хука). Не сработало — находка; резервная копия из шага 3 — вернуть.
- [x] 5. Находка в #377 по проверке 2: что прошло по README, где README расходится с фактом.

### Приёмка
- [x] KotestKit настроен `task setup` — `task -C /Users/nakulov/projects/KotestKit setup --check` код `0`
- [x] Крайние случаи: доска 9, свои шаблоны, удаляющие шаги — у каждого есть строка в находке
- [x] Полный набор тестов KotestKit зелёный — `./gradlew build` в CI PR 1

## PR 2: в KotestKit нет старых копий процесса
**Объём:** `.claude/skills/{groom,take}/SKILL.md`, `tools/board.sh`, `WORKFLOW.md`, `TESTING.md`, `README.md:86`; ≈ 6 файлов

### Задача 4: сверка `TESTING.md` с банком
Тест: не применим — сверка текстов.

- [x] 1. Прочитать `/Users/nakulov/projects/KotestKit/TESTING.md` целиком и банк по строке BANK-2: `docs/testing/kotlin/README.md` и файлы его таблицы.
- [x] 2. Таблица «правило `TESTING.md` → ID банка или „нет в банке“» — пользователю.
- [x] 3. Есть «нет в банке»: правило, нужное всем проектам, — `task new task` в engineering-standards (с согласия пользователя), находка «→ #N»; нужное только KotestKit — находка и решение пользователя, где оно живёт (вход для #49). `TESTING.md` не удаляется, пока у каждой строки «нет в банке» нет исхода.
  Решение пользователя 2026-12-08: KotestKit подчиняется банку, отступления — по согласованию; «нет в банке» — отклонено, в банк не переносится; `TESTING.md` удаляется целиком. Спеки на `StringSpec` (против KT-KIT-1) — в бейзлайн (Задача 8), отступление — отдельной задачей по согласованию. Находка в #377.

### Задача 5: удаление старых файлов процесса
Тест: не применим — удаление файлов; проверка — `./gradlew build` (README читает `ReadmeSyncSpec`) и отсутствие ссылок.

- [x] 1. Задача KotestKit (#56): `task -C /Users/nakulov/projects/KotestKit new task --title «В KotestKit нет старых копий процесса» --body-file <файл>` — «Проблема»: старые скиллы, `tools/board.sh`, `WORKFLOW.md`, `TESTING.md` дублируют стандарт; «Решение»: удалить, ссылку README — на банк; затем `task -C /Users/nakulov/projects/KotestKit groomed <K2>` и `task -C /Users/nakulov/projects/KotestKit start <K2> remove-old-process`.
- [x] 2. Удалить: `git -C /Users/nakulov/projects/KotestKit rm -r .claude/skills tools/board.sh WORKFLOW.md TESTING.md` — `rm '.claude/skills/groom/SKILL.md'` … пять строк.
- [x] 3. `README.md:86` — Edit:
  было:
  ```markdown
  для проектов-потребителей. Собственные спеки библиотеки живут по [`TESTING.md`](TESTING.md).
  ```
  стало:
  ```markdown
  для проектов-потребителей. Собственные спеки библиотеки пишутся по [банку знаний стандарта](https://github.com/Nakulov/engineering-standards/blob/dev/docs/testing/kotlin/README.md).
  ```
- [x] 4. Ссылок не осталось: `grep -rn 'WORKFLOW.md\|TESTING.md\|board.sh\|skills/groom\|skills/take' /Users/nakulov/projects/KotestKit --include=*.md --include=*.kts --include=*.yml --include=*.kt` — пусто.
- [x] 5. `/Users/nakulov/projects/KotestKit/gradlew -p /Users/nakulov/projects/KotestKit build` — `BUILD SUCCESSFUL`; упал `ReadmeSyncSpec` — разобрать, что он сверяет в строке 86, до правки.
- [x] 6. Коммит `task -C /Users/nakulov/projects/KotestKit commit --message-file <файл>` («В KotestKit нет старых копий процесса», шесть строк «Файлы:»), PR `task -C … pr --title «В KotestKit нет старых копий процесса» --body-file <файл> --check './gradlew build'`, ссылка — пользователю; после слияния `task -C … done`.

### Задача 6: задача KotestKit на чистку README
Тест: не применим — заведение задачи.

- [x] 1. Тело во временной папке: «Проблема»: README KotestKit содержит правила тестов, которые живут в банке стандарта (KT-KIT); «Решение»: README — только описание и примеры API, правила — ссылкой на банк (груминг #377, раскладка (3)).
- [x] 2. `task -C /Users/nakulov/projects/KotestKit new task --title «README KotestKit — описание и примеры API» --body-file <файл>` — «#<K3> создана → Backlog» (KotestKit #58). Не условие закрытия пилота.

### Приёмка
- [x] В KotestKit нет старых копий процесса — `grep` из Задачи 5 пуст; после слияния `/groom` в KotestKit один — скилл плагина
- [x] Крайние случаи: правила `TESTING.md` без аналога в банке — у каждого исход
- [x] Полный набор тестов зелёный — `./gradlew build`

## PR 3: `./gradlew check` KotestKit проверяет правила банка
**Объём:** `settings.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts`, `serialization/build.gradle.kts`, `.github/workflows/{build,release}.yml`, бейзлайны detekt (0–4); ≈ 6–10 файлов

### Задача 7: подключение `standards.kotlin` локально
Тест: не применим — сборочный скрипт; проверка — `./gradlew check` гоняет `detektMain`, `detektTest`, `koverVerify`.

- [x] 1. Задача KotestKit (#59): `task -C /Users/nakulov/projects/KotestKit new task --title «Сборка KotestKit проверяет правила стандарта» --body-file <файл>` («Проблема»: detekt и правила банка не проверяются сборкой; «Решение»: плагин `standards.kotlin`, порог покрытия 100 сохраняется), `groomed <K4>`, `start <K4> standards-kotlin`.
- [x] 2. Версия плагина: `gh run list --workflow publish-gradle-plugin.yml --limit 1 --json number,conclusion` — версия `1.0.<number>` последнего успешного запуска (на 2026-12-08 — `1.0.1`; при выполнении — `1.0.2`).
- [x] 3. `settings.gradle.kts` — блок `pluginManagement` целиком (отступ 2 — как в файле):
  ```kotlin
  pluginManagement {
    repositories {
      gradlePluginPortal()
      mavenCentral()
      // Плагин соглашений standards.kotlin публикуется только в GitHub Packages стандарта: без gpr.user/gpr.key не скачать.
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
  ```
- [x] 4. `gradle/libs.versions.toml`: в `[versions]` строку `kover = "0.9.11"` заменить на `standards = "1.0.<number>"`; в `[plugins]` строку `kover = { id = "org.jetbrains.kotlinx.kover", version.ref = "kover" }` заменить на `standards-kotlin = { id = "standards.kotlin", version.ref = "standards" }`.
- [x] 5. `build.gradle.kts`: в `plugins` строку `alias(libs.plugins.kover)` заменить на `alias(libs.plugins.standards.kotlin)`; блок `kover { … }` заменить на:
  ```kotlin
  standards {
      coverageMinBound = 100
  }

  kover {
      currentProject {
          sources {
              excludedSourceSets.add("testFixtures")
          }
      }
  }
  ```
- [x] 6. `serialization/build.gradle.kts`: в `plugins` строку `id("org.jetbrains.kotlinx.kover")` заменить на `id("standards.kotlin")`; блок `kover { reports { verify { rule { minBound(100) } } } }` заменить на:
  ```kotlin
  standards {
      coverageMinBound = 100
  }
  ```
- [x] 7. `/Users/nakulov/projects/KotestKit/gradlew -p /Users/nakulov/projects/KotestKit check` — ожидается, что задачи `detektMain`, `detektTest`, `koverVerify` запускаются в обоих модулях; падение по правилам detekt — ожидаемо, идёт в Задачу 8. Другие падения — находка до продолжения:
  - `Could not resolve … standards.kotlin` / 401 — учётные данные `~/.gradle/gradle.properties`;
  - `UnsupportedClassVersionError` — плагин собран JDK 21 (`publish-gradle-plugin.yml:23`), Gradle KotestKit на JDK 17: находка и решение пользователя — JDK 21 для Gradle в KotestKit (toolchain 17 остаётся) или задача в стандарт на байткод 17;
  - конфликт версий Kotlin/Kover/detekt на classpath — находка с текстом ошибки.

### Задача 8: существующие нарушения
Тест: не применим — решение по нарушениям; проверка — `./gradlew check` зелёный.

- [x] 1. Сводка нарушений из Задачи 7 по правилам: `правило — число — модуль` — пользователю; нет `.editorconfig` (Задача 1, шаг 2) — нарушения отступа и длины строки помечены «из-за отсутствия `.editorconfig`».
- [x] 2. Решение пользователя (открыто, до этого шага): бейзлайн — шаг 3; исправить — отдельная задача KotestKit через `task new`, PR 3 ждёт её слияния; не сходится — находка. Решено 2026-12-08: всё (3485) — в бейзлайн.
- [x] 3. Бейзлайн: `/Users/nakulov/projects/KotestKit/gradlew -p /Users/nakulov/projects/KotestKit detektBaselineMain detektBaselineTest` — созданы `detekt-baseline-main.xml`, `detekt-baseline-test.xml` в корне и в `serialization/`; бейзлайн только уменьшается (`docs/code-style/kotlin/README.md:48`).
- [x] 4. `/Users/nakulov/projects/KotestKit/gradlew -p /Users/nakulov/projects/KotestKit check` — `BUILD SUCCESSFUL`.
- [x] 5. Коммит `task -C /Users/nakulov/projects/KotestKit commit --message-file <файл>`: «Сборка KotestKit проверяет правила стандарта», «Файлы:» — `settings.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts`, `serialization/build.gradle.kts`, бейзлайны.
- [x] 6. Находка в #377 по проверке 3: число нарушений, решение, что мешало подключению.

### Задача 9: учётные данные GitHub Packages в CI
Тест: не применим — workflow; проверка — зелёный CI PR 3.

- [x] 1. `.github/workflows/build.yml`: после `on:` — блок прав; перед `- run: ./gradlew build` — шаг учётных данных:
  ```yaml
  permissions:
    contents: read
    packages: read
  ```
  ```yaml
      - name: GitHub Packages credentials
        # На чистом раннере ~/.gradle ещё нет: Gradle до этого шага не запускался.
        run: |
          mkdir -p ~/.gradle
          printf 'gpr.user=%s\ngpr.key=%s\n' "$GPR_USER" "$GPR_KEY" >> ~/.gradle/gradle.properties
        env:
          GPR_USER: ${{ github.actor }}
          GPR_KEY: ${{ secrets.GITHUB_TOKEN }}
  ```
- [x] 2. `.github/workflows/release.yml`: тот же шаг учётных данных — перед шагом «Tag matches the build version» (первый вызов Gradle); права `packages: write` уже включают чтение.
- [x] 3. Коммит `task -C … commit` («CI KotestKit читает плагин стандарта», файлы — два workflow), PR `task -C /Users/nakulov/projects/KotestKit pr --title «Сборка KotestKit проверяет правила стандарта» --body-file <файл> --check './gradlew check'`, ссылка — пользователю.
- [x] 4. CI PR 3 (KotestKit #60): `gh pr checks <PR> --repo Nakulov/KotestKit --watch` — `check pass` (задание переименовано в PR 1). 401/403 при разрешении `standards.kotlin` — запасной вариант: пользователь создаёт PAT `read:packages` и секрет `GPR_KEY` в KotestKit; в обоих workflow `secrets.GITHUB_TOKEN` → `secrets.GPR_KEY`, новый коммит, CI снова. Находка в #377 — какой токен понадобился.
  ⚠️ Первый прогон упал: плагин требует JVM 21 для Gradle, CI шёл на 17. ➕ Решение пользователя 2026-12-08: `setup-java` ставит 17 и 21, Gradle на 21, `jvmToolchain(17)` без изменений (коммит «CI KotestKit запускает Gradle на JDK 21»). `GITHUB_TOKEN` пакет прочитал — PAT не нужен. Второй прогон — `check pass`.
- [x] 5. После слияния: `task -C /Users/nakulov/projects/KotestKit done`.

### Приёмка
- [x] `./gradlew check` KotestKit проверяет правила банка — в выводе `detektMain`, `detektTest`, `koverVerify`, `BUILD SUCCESSFUL`
- [x] Крайние случаи: `release.yml` получает учётные данные до первого вызова Gradle
- [x] Полный набор тестов зелёный — CI PR 3 и CI на `dev` после слияния
⚠️ PR 3 — 12 файлов при лимите 10: 4 бейзлайна и 2 workflow не делятся без красной сборки; сообщено пользователю.

## PR 4: KotestKit #50 слита по стандарту
**Объём:** файлы — по плану KotestKit #50; в этом плане не перечисляются

### Задача 10: полный цикл на KotestKit #50
Тест: не применим здесь — тесты #50 пишет её план.

⚠️ По решению пользователя полный цикл засчитан на KotestKit #61 «Код KotestKit без бейзлайна detekt» вместо #50: тот же цикл, шире по проверке (`--long`, 7 блоков, правки по ревью). #50 остаётся обычной задачей KotestKit и пилот не держит.

- [x] 1. Пользователь в сессии `claude` в `/Users/nakulov/projects/KotestKit`: `/groom 61` → `task groomed 61` → `/decompose 61` → `/execute 61 no-detekt-baseline` (PR #62–#68 в `long/61-no-detekt-baseline`, итоговый PR #69 в `dev`) → `task done`.
- [x] 2. По ходу — каждая заминка процесса — находка в #377: `task plan --long` отклонён ruleset'ом (→ #387); отступления агентов — подтверждение известных проблем `execute`.
- [x] 3. Проверка 5: сжатие контекста — не случилось (по словам пользователя).
- [x] 4. Проверка 6: стандарт сменился посреди #61 — работа стояла до исправления #387 (PR #388, новая версия `task`), затем `task setup` и `task plan --long`; находка «для #23».
- [x] 5. #61 закрыта PR #69, слитым в `dev` KotestKit: `CLOSED`, `COMPLETED`.

### Задача 11: итог пилота
Тест: не применим — сводка.

- [x] 1. `gh issue view 377 --json comments --jq '.comments[].body'` — у каждой находки есть исход (исправлена / → #N / отклонена с причиной); «Исход: открыт» — решить с пользователем. Решено с пользователем: README → #391, `task setup` → #392, агенты `execute` → #393; ошибки компилятора `serialization:detektTest` — исправлены (`detektTest --rerun-tasks` без ошибок); отступления библиотеки — решены в KotestKit #61; ➕ находка про триггер `check` для `long/**` → #389.
- [x] 2. Итоговый комментарий в #377: проверки 1–6 — пройдена / наблюдение; список находок со ссылками и исходами; что переходит в #24 и #23.

### Приёмка
- [x] KotestKit #50 слита по стандарту — ⚠️ вместо #50 — #61, PR #69 слит в `dev`
- [x] Крайние случаи: проверки 5–6 — записано «случилось» или «не случилось»
- [x] Полный набор тестов KotestKit зелёный — CI PR #69: слит в `dev`, где `check` обязателен (ruleset `standards/dev`)
- [x] Последний блок: критерии цели из «Обзора» — по пунктам: проверки 1–4 пройдены (4 — на #61), у каждой находки есть исход, проверки 5–6 записаны; находок о выпуске (#38) нет

## Открыто
- Существующие нарушения detekt: бейзлайн или исправление — пользователь — Задача 8, шаг 2.
- Токен CI: `GITHUB_TOKEN` или PAT `read:packages` — пользователь — Задача 9, шаг 4 (по результату CI).
- Удаляющие шаги `task setup` — применять ли `--confirm` — пользователь — Задача 2, шаг 2.
<!-- Дошёл до этого места — остановись и спроси. -->

## После завершения
- Ручная проверка: новая сессия `claude` в KotestKit на свежем `dev` — плагин включён, `task setup --check` код `0`, `./gradlew check` зелёный.
- Закрыть #377 и перевести в Done — пользователь; комментарий в #24 со ссылкой на итог.

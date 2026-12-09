# Агенты execute соблюдают правила процесса

**Цель:** нарушения правил процесса агентами `execute` останавливаются механикой или исчезают из правил: запись файлов через Bash, приёмка без запуска, формальный шаг «падает», банк не целиком.
**Архитектура:** хук `PreToolUse` на Bash отклоняет запись файлов; журнал пишет `execute` из ответа агента; команды приёмки идут в `task pr --check` из строк «Запустить»; шаг «падает» — только у изменения поведения; ревьюер стандартов читает строку банка целиком.
**Стек:** bash 3.2 (хук), Kotlin + Kotest + KotestKit (спека в `:repo-checks`), Markdown (скиллы и агенты плагина).

---

## Ограничения
- Не трогать: `rules/` — общие правила не сужаем и не меняем (груминг, дизайн 1/5).
- Не трогать: `scripts/core`, `scripts/adapters`, `scripts/app` — `task` не меняется (груминг, дизайн 1/5).
- Хук — bash 3.2, как `hooks/session-start`: без `jq`, `python3`, JVM; сбой хука — код 0.
- Маркерные блоки — меняются только `plan:granularity` и `plan:no-stubs`: источник `skills/decompose/SKILL.md` и копия `agents/plan-reviewer.md` одним коммитом (изменено при резюме плана: груминг считал, что блоки не меняются).
- Правило `Edit` не расширяем до `engineering-standards/**`: агенты смогут править свои `settings*.json`.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: хук `hooks/bash-guard` и его подключение; запись журнала основной сессией `execute`; `--check` из приёмки плана; два вида задач в шаблоне плана; чтение банка ревьюером стандартов целиком.
- Какую проблему решает, что даёт: отметки в плане и журнале снова значат «сделано и проверено» — ревьюеру не нужно перепроверять каждую.
- Как встраивается: хук действует во всех сессиях с плагином (агенты, основная сессия, другие проекты); остальное — тексты скиллов и агентов плагина.
- Критерии цели:
  - `hooks/bash-guard` отклоняет `sed -i`, `perl -pi`, heredoc, `>`/`>>` в файл, `tee` (код 2) и пропускает чтение, `2>&1`, `> /dev/null`, `<<<` (код 0) — спека `BashGuardHookSpec`.
  - Хук подключён в `hooks/hooks.json` к Bash — спека `BashGuardHookSpec`.
  - Правка в `hooks/` перезапускает спеки `:repo-checks`, а не даёт `UP-TO-DATE`.
  - `plan-executor` не пишет журнал: его записи — ответ, в журнал их дописывает `execute`; отказ Edit/Write — шаг `- [ ]`, не обход через Bash; «routine re-check» — один повтор.
  - `execute` передаёт в `task pr --check` команды строк «Запустить» из `### Приёмка` текущего блока; без таких строк — останавливается.
  - Шаблон плана различает новый код (без «падает») и изменение поведения («падает» на проверке).
  - Ревьюер стандартов читает свою строку банка целиком.

## Контекст
- Задействованные файлы:
  - `hooks/hooks.json` — только `SessionStart`.
  - `hooks/session-start` — образец хука: bash 3.2, `set -u`, код 0 при сбое.
  - `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/SessionStartHookSpec.kt`, `SessionStartHookSpecData.kt`, `HookRun.kt` — образец спеки хука процессом; `HookRun(code, out, err)` переиспользуется.
  - `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ReadStageTemplate.kt` — образец чтения файла репозитория через `RepoRoot.path`.
  - `scripts/repo-checks/build.gradle.kts:31-38` — входы теста; `hooks/session-start` — только один файл.
  - `agents/plan-executor.md:16`, `:47`, `:65`, `:102-115` — принцип «Журнал — всегда», вход «Журнал», запись «Приёмки», раздел «Журнал».
  - `skills/execute/SKILL.md:68-71` (шаг 4.5), `:98` (`--check` из «Валидации» журнала).
  - `skills/decompose/SKILL.md:118-131` (`plan:granularity`), `:135-142` (`plan:no-stubs`), `:305-320` (шаблон задачи и приёмки).
  - `agents/plan-reviewer.md:90-114` — копии блоков; `:118` — правило «Два запуска».
  - `agents/standards-reviewer.md:54` — «Прочитай банк знаний — не весь».
  - `.claude/settings.json` — `Edit(/plans/journal/**)`: по документации Claude Code (permissions, «How path patterns match») `/path` в проектных настройках — от основной папки сессии; правило верное, журнал после этой задачи пишет только основная сессия `execute` — файл не меняется, проверка — в «После завершения».
- Паттерны:
  - Спека хука — «вне стандарта» (KT-TEST-6: процесс и запись stdin в данных спеки), как `SessionStartHookSpec`: проверяется bash-скрипт, а не код Kotlin; решено грумингом (дизайн 5/5).
  - Чтение файла репозитория — функцией `read…()` в своём файле с комментарием «Вне стандарта», как `ReadStageTemplate.kt`.
  - Маркерные блоки — источник и копия совпадают 1 в 1, сверяет `MarkersSpec`.
- Зависимости: KotestKit (`withGivens`, `case`, `shouldReturnTest`, `TestOptions`) — уже в `:repo-checks`.

## Структура файлов
Отвечает за запрет записи через Bash (PR 1):
- Создать: `hooks/bash-guard` — решает, пишет ли команда Bash в файл; вход: JSON `PreToolUse` на stdin, выход — код 0 или 2 с причиной в stderr
- Изменить: `hooks/hooks.json` — подключает `bash-guard` к `PreToolUse` с `matcher: "Bash"`
- Изменить: `scripts/repo-checks/build.gradle.kts:34` — вход теста `hooks/session-start` → папка `hooks`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/BashGuardHookSpec.kt` — случаи отказа и пропуска, подключение в `hooks.json`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/BashGuardHookSpecData.kt` — входы JSON, ожидаемые запуски, запуск хука
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ReadHooksJson.kt` — читает `hooks/hooks.json`; вход: `readHooksJson(): String`
- Изменить: `scripts/ARCHITECTURE.md:13` — строка `:repo-checks`: «хук сессии» → «хуки плагина»

Отвечает за правила агентов и скиллов (PR 2):
- Изменить: `agents/standards-reviewer.md:54` — строка банка целиком
- Изменить: `agents/plan-executor.md:16`, `:25`, `:47`, `:65`, `:102-104` — ответ вместо журнала, отказ Edit/Write, повтор «routine re-check»
- Изменить: `skills/execute/SKILL.md:68`, `:98` — журнал из ответа агента, `--check` из приёмки
- Изменить: `skills/decompose/SKILL.md:118-142`, `:305-320` — два вида задач, пример причины падения, метка «Запустить» в приёмке
- Изменить: `agents/plan-reviewer.md:90-118` — копии блоков и правило запусков

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга (журнал `plans/journal/groom-393.md`, дизайн 1/5–5/5) — 1/4 банк целиком; 2/4 А + В (хук + журнал пишет `execute`); 3/4 А (`--check` из приёмки); 4/4 А (красный прогон только где доказывает).
- Подходы: из груминга — для каждого из четырёх пунктов вариант А (для 2/4 — А + В).
- Решения:
  - Хук разбирает только значение `"command"` из JSON — `description` и пути сессии (`cwd`, `transcript_path`) не дают ложных срабатываний.
  - `>` внутри кавычек (`grep 'a > b'`) и `sed -i` в строке поиска (`grep "sed -i"`) — допустимое ложное срабатывание: модель переписывает команду (`grep 'a[>]b'` или Grep) — изменено грумингом, дизайн 1/5.
  - Агент не ответил — `execute` пишет в журнал `### <задача> — попытка <N>: агент не ответил`.
  - `.claude/settings.json` не меняется — правило уже верное (изменено при плане: груминг предполагал правку после проверки).
  - `--check` для `task final` (`skills/execute/SKILL.md:118`, шаг 7) и в `skills/execute/fixes.md:30` не меняются — вне решений груминга (замечание ревью плана М3).
  - Строка «Запустить» — команда с кодом ≠ 0 при невыполненном ожидании: `task pr --check` смотрит только код выхода (`docs/commands/pr.md:12`).
- Как вписывается в систему: хук — второй в `hooks/hooks.json` рядом с `SessionStart`; спека — рядом со `SessionStartHookSpec`.
- Обратная совместимость: не нужна для хука (новое поведение); для планов в работе в других проектах без строк «Запустить» — `execute` останавливается с подсказкой, план чинится одной правкой (записано в #377).
- Запасной: нет — подходы решены грумингом.
- Отклонено:
  - Б для 2/4 (только текст в промпте) — правило уже есть в `plan-executor.md:22` и регулярно нарушается.
  - Б для 3/4 (строка вывода в записи агента) — агент может написать её без запуска; сверка — диагностика в основной сессии, `SKILL.md:14` её запрещает.
  - Б для 4/4 (шаг везде плюс строка падения) — формальный шаг остаётся формальным.
  - Расширить правило `Edit` до `**/plans/journal/**` — не нужно: журнал пишет только основная сессия.

## Технические детали
- Вход хука — одна строка JSON от Claude Code: `{"tool_name":"Bash","tool_input":{"command":"…","description":"…"},…}`; в значении `command` кавычки экранированы `\"`, переводы строки — `\n`.
- Отказ — код 2 и причина в stderr (её видит модель); пропуск — код 0 без вывода.
- Формы записи: `sed … -<флаги>i` и `--in-place`, `perl -<флаги из l n p a w 0>i`, `<<` (кроме `<<<`), `>` или `>>` после удаления `N>&M`, `>&M`, `N> /dev/null`, `tee` как команда.
- Причина отказа: «Файлы — только Edit и Write: в Bash файлы не пишутся. Edit или Write отказаны — шаг остаётся `- [ ]`, причина в ответ, не обходи через Bash. Ответ «Edit did not run yet… routine re-check» — не отказ: повтори тот же вызов один раз.»
- Приёмка → PR: `grep -nE '^(## |### )|Запустить `' <план>` → строки «Запустить» между `### Приёмка` текущего блока и следующим `## ` → команда в обратных кавычках → `task pr --check "<команда>"` на каждую.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: Запись файлов через Bash останавливается хуком
  - [x] Задача 1: Хук `bash-guard` отклоняет запись файлов
  - [x] Задача 2: Хук подключён к Bash
  - [x] Приёмка
- PR 2: Агенты и скиллы работают по уточнённым правилам
  - [x] Задача 3: Ревьюер стандартов читает строку банка целиком
  - [x] Задача 4: Исполнитель отвечает записью, а не пишет журнал
  - [ ] Задача 5: `execute` ведёт журнал и берёт `--check` из приёмки
  - [ ] Задача 6: Шаблон плана различает новый код и изменение поведения
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- Первый `execute` после слияния — ручная проверка критериев (раздел «После завершения»).
- Права журнала — ручная проверка без локального правила (раздел «После завершения»).

## PR 1: Запись файлов через Bash останавливается хуком
**Объём:** `hooks/bash-guard`, `hooks/hooks.json`, `scripts/repo-checks/build.gradle.kts`, `BashGuardHookSpec.kt`, `BashGuardHookSpecData.kt`, `ReadHooksJson.kt`, `scripts/ARCHITECTURE.md` — хук, его подключение, спека и описание модуля; ≈ 7 файлов

### Задача 1: Хук `bash-guard` отклоняет запись файлов
- Создать: `hooks/bash-guard` — решает, пишет ли команда Bash в файл
- Изменить: `scripts/repo-checks/build.gradle.kts:34` — вход `hooks/session-start` → `hooks`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/BashGuardHookSpec.kt` — отказ и пропуск по входу
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/BashGuardHookSpecData.kt` — входы, ожидаемые запуски, запуск хука

- [x] 1. Падающий тест: формы записи (`sed -i`, `-Ei`, `-ni`, `--in-place`, `perl -pi`, `>>`, heredoc, `tee`, `tee -a`) — код 2 с причиной; чтение (`sed -n`, `perl -M…`), `2>&1`, `2>/dev/null`, `> /dev/null`, `<<<`, `>` в описании, пустой вход, не JSON — код 0.
  `BashGuardHookSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  const val GUARD_REASON = "Файлы — только Edit и Write: в Bash файлы не пишутся. " +
      "Edit или Write отказаны — шаг остаётся `- [ ]`, причина в ответ, не обходи через Bash. " +
      "Ответ «Edit did not run yet… routine re-check» — не отказ: повтори тот же вызов один раз.\n"

  const val SED_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -i 's/a/b/' f"}}"""
  const val SED_EXTENDED_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -Ei 's/a/b/' f"}}"""
  const val SED_QUIET_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -ni 'p' f"}}"""
  const val SED_LONG_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed --in-place 's/a/b/' f"}}"""
  const val PERL_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"perl -pi -e 's/a/b/' f"}}"""
  const val APPEND_INPUT = """{"tool_name":"Bash","tool_input":{"command":"printf x >> f"}}"""
  const val HEREDOC_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cat > f <<'EOF'\nx\nEOF"}}"""
  const val TEE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x | tee f"}}"""
  const val TEE_APPEND_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x | tee -a f"}}"""
  const val SED_PRINT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -n '1,5p' f"}}"""
  const val SED_QUIET_PRINT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -n 'p' f"}}"""
  const val PERL_MODULE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"perl -MList::Util -e 'print 1'"}}"""
  const val STDERR_INPUT = """{"tool_name":"Bash","tool_input":{"command":"grep -n x f 2>&1"}}"""
  const val STDERR_DEV_NULL_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd 2>/dev/null"}}"""
  const val DEV_NULL_INPUT = """{"tool_name":"Bash","tool_input":{"command":"./gradlew check > /dev/null"}}"""
  const val HERE_STRING_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd <<< \"x\""}}"""
  const val GIT_LOG_INPUT = """{"tool_name":"Bash","tool_input":{"command":"git log --oneline"}}"""
  const val DESCRIPTION_INPUT =
      """{"tool_name":"Bash","tool_input":{"command":"git log --oneline","description":"a > b"}}"""
  const val NOT_JSON_INPUT = "not json"

  fun makeBlockedRun(): HookRun {
      return HookRun(
          code = 2,
          out = "",
          err = GUARD_REASON,
      )
  }

  fun makeAllowedRun(): HookRun {
      return HookRun(
          code = 0,
          out = "",
          err = "",
      )
  }

  // Запуск hooks/bash-guard репозитория с [input] на stdin — так хук получает вызов Bash от Claude Code.
  fun makeGuardRun(input: String): HookRun {
      val hook = RepoRoot.path
          .resolve(/* other = */ "hooks/bash-guard")
          .toString()
      val process = ProcessBuilder(hook)
          .start()
      process.outputStream
          .bufferedWriter()
          .use { writer -> writer.write(input) }
      val out = process.inputStream
          .bufferedReader()
          .readText()
      val err = process.errorStream
          .bufferedReader()
          .readText()
      return HookRun(
          code = process.waitFor(),
          out = out,
          err = err,
      )
  }
  ```
  `BashGuardHookSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  // Вне стандарта: спека проверяет не класс, а bash-хук `hooks/bash-guard` — запускает его процессом с JSON вызова
  // Bash на stdin. Запуск — в BashGuardHookSpecData.
  class BashGuardHookSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "вход: ${case.arg1}" },
          case(arg1 = SED_INPLACE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = SED_EXTENDED_INPLACE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = SED_QUIET_INPLACE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = SED_LONG_INPLACE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = PERL_INPLACE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = APPEND_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = HEREDOC_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = TEE_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = TEE_APPEND_INPUT, arg2 = makeBlockedRun()),
          case(arg1 = SED_PRINT_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = SED_QUIET_PRINT_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = PERL_MODULE_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = STDERR_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = STDERR_DEV_NULL_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = DEV_NULL_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = HERE_STRING_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = GIT_LOG_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = DESCRIPTION_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = NOT_JSON_INPUT, arg2 = makeAllowedRun()),
          case(arg1 = "", arg2 = makeAllowedRun()),
      ) { input, expected ->
          shouldReturnTest(expected) {
              makeGuardRun(input)
          }
      }
  })
  ```
  `scripts/repo-checks/build.gradle.kts:34` — было → стало:
  ```kotlin
              "hooks/session-start", "modules.settings.gradle.kts",
  ```
  ```kotlin
              "hooks", "modules.settings.gradle.kts",
  ```
  И комментарий `:30` остаётся как есть: «Спеки читают эти файлы через RepoRoot: без входов правка только в них оставляет тест UP-TO-DATE.»
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*BashGuardHookSpec*'` — падает: `java.io.IOException: Cannot run program ".../hooks/bash-guard"` (файла хука нет).
- [x] 3. Минимальный код: хук `hooks/bash-guard` (через Write), затем `chmod +x hooks/bash-guard` — git хранит бит запуска.
  ```bash
  #!/bin/bash
  # Хук PreToolUse плагина engineering-standards: Bash не пишет файлы — запись только через Edit и Write.
  # Отказ — код 2 и причина в stderr: её видит модель. Иначе, и при любом сбое хука, — код 0: хук не блокирует команду.
  # Ловит формы записи из журналов исполнителей: sed -i, perl -i, heredoc, > и >> в файл, tee; python -c, cp — нет.
  # Совместим с bash 3.2 (macOS), без jq.
  set -u

  input=$(tr '\n' ' ')
  # Только значение "command": описание и пути сессии из JSON не дают ложных отказов. \" внутри — часть команды.
  command=$(printf '%s' "$input" | sed -nE 's/.*"command"[[:space:]]*:[[:space:]]*"(([^"\\]|\\.)*)".*/\1/p')
  # Перенаправления, которые не пишут в файл: в другой поток и в /dev/null.
  redirects=$(printf '%s' "$command" | sed -E 's/[0-9]*>&[0-9]//g; s/[0-9]*>[[:space:]]*\/dev\/null//g')

  writes_file() {
    # -i — отдельно или в связке флагов (-Ei, -ni), и длинная форма --in-place.
    if printf '%s' "$command" | grep -Eq '(^|[^[:alnum:]_.-])sed[[:space:]]([^|;&]*[[:space:]])?(-[[:alpha:]]*i|--in-place)'; then
      return 0
    fi
    # Только флаги, которые склеивают с -i (-pi, -ni, -lpi): -MList::Util — загрузка модуля, не запись.
    if printf '%s' "$command" | grep -Eq '(^|[^[:alnum:]_.-])perl[[:space:]]([^|;&]*[[:space:]])?-[lnpaw0]*i'; then
      return 0
    fi
    # <<< — строка на stdin, не heredoc.
    if printf '%s' "$command" | sed 's/<<<//g' | grep -q '<<'; then
      return 0
    fi
    if printf '%s' "$redirects" | grep -q '>'; then
      return 0
    fi
    if printf '%s' "$command" | grep -Eq '(^|[|[:space:]])tee([[:space:]]|$)'; then
      return 0
    fi
    return 1
  }

  if writes_file; then
    printf '%s\n' 'Файлы — только Edit и Write: в Bash файлы не пишутся. Edit или Write отказаны — шаг остаётся `- [ ]`, причина в ответ, не обходи через Bash. Ответ «Edit did not run yet… routine re-check» — не отказ: повтори тот же вызов один раз.' >&2
    exit 2
  fi
  exit 0
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*BashGuardHookSpec*'` — зелёный: `BUILD SUCCESSFUL`.
- [x] 5. Запустить проверки языка: `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`.
- [x] 6. Коммит — хук, спека, данные и `build.gradle.kts` вместе.

### Задача 2: Хук подключён к Bash
- Изменить: `hooks/hooks.json` — `PreToolUse` с `matcher: "Bash"`
- Создать: `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/ReadHooksJson.kt` — чтение `hooks/hooks.json`
- Изменить: `BashGuardHookSpec.kt`, `BashGuardHookSpecData.kt` — случай «хук подключён»
- Изменить: `scripts/ARCHITECTURE.md:13` — строка `:repo-checks` называет хуки плагина

- [x] 1. Падающий тест: `hooks/hooks.json` целиком — с `PreToolUse` для Bash.
  `ReadHooksJson.kt`:
  ```kotlin
  package io.github.nakulov.standards.repochecks

  import kotlin.io.path.readText

  private const val HOOKS = "hooks/hooks.json"

  // Вне стандарта: функция читает настройки хуков плагина прямо в тесте, без интерфейса — проверяется файл, а не код.
  fun readHooksJson(): String {
      return RepoRoot.path
          .resolve(HOOKS)
          .readText()
  }
  ```
  `BashGuardHookSpecData.kt` — дописать в конец констант (`\$` — знак доллара, не шаблон Kotlin):
  ```kotlin
  const val HOOKS_JSON = "{\n" +
      "  \"hooks\": {\n" +
      "    \"SessionStart\": [\n" +
      "      {\n" +
      "        \"matcher\": \"startup|resume|clear|compact\",\n" +
      "        \"hooks\": [\n" +
      "          {\n" +
      "            \"type\": \"command\",\n" +
      "            \"command\": \"\\\"\${CLAUDE_PLUGIN_ROOT}/hooks/session-start\\\"\"\n" +
      "          }\n" +
      "        ]\n" +
      "      }\n" +
      "    ],\n" +
      "    \"PreToolUse\": [\n" +
      "      {\n" +
      "        \"matcher\": \"Bash\",\n" +
      "        \"hooks\": [\n" +
      "          {\n" +
      "            \"type\": \"command\",\n" +
      "            \"command\": \"\\\"\${CLAUDE_PLUGIN_ROOT}/hooks/bash-guard\\\"\"\n" +
      "          }\n" +
      "        ]\n" +
      "      }\n" +
      "    ]\n" +
      "  }\n" +
      "}\n"
  ```
  `BashGuardHookSpec.kt` — импорт `io.github.nakulov.kotestkit.TestOptions` и после `withGivens(…) { … }`:
  ```kotlin
      shouldReturnTest(HOOKS_JSON, options = TestOptions(name = "хук подключён к Bash в hooks/hooks.json")) {
          readHooksJson()
      }
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test --tests '*BashGuardHookSpec*'` — падает: случай «хук подключён к Bash в hooks/hooks.json» — `expected:<…"PreToolUse"…> but was:<…>` (в файле только `SessionStart`).
- [x] 3. Минимальный код: `hooks/hooks.json` целиком:
  ```json
  {
    "hooks": {
      "SessionStart": [
        {
          "matcher": "startup|resume|clear|compact",
          "hooks": [
            {
              "type": "command",
              "command": "\"${CLAUDE_PLUGIN_ROOT}/hooks/session-start\""
            }
          ]
        }
      ],
      "PreToolUse": [
        {
          "matcher": "Bash",
          "hooks": [
            {
              "type": "command",
              "command": "\"${CLAUDE_PLUGIN_ROOT}/hooks/bash-guard\""
            }
          ]
        }
      ]
    }
  }
  ```
  `scripts/ARCHITECTURE.md:13` — было:
  ```
  | `:repo-checks` | спеки содержимого репозитория: банк, скиллы, шаблоны, хук сессии, шаблоны Python, доска, эта таблица | — | — |
  ```
  стало:
  ```
  | `:repo-checks` | спеки содержимого репозитория: банк, скиллы, шаблоны, хуки плагина, шаблоны Python, доска, эта таблица | — | — |
  ```
- [x] 4. Запустить `./gradlew :repo-checks:test --tests '*BashGuardHookSpec*'` — зелёный: `BUILD SUCCESSFUL`.
- [x] 5. Запустить проверки языка: `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL` (в том числе `FindArchitectureErrorsSpec` по таблице модулей).
- [x] 6. Коммит — `hooks.json`, `ReadHooksJson.kt`, спека, данные и `ARCHITECTURE.md` вместе.

### Приёмка
- [x] Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [x] Запустить `git ls-files -s hooks/bash-guard | grep -q '^100755'` — код 0 (бит запуска в git)
- [x] Что даёт этот PR — проверено: формы записи отклоняются, чтение и потоки проходят (случаи спеки)
- [x] Крайние случаи обработаны: пустой вход, не JSON, `>` в описании, `perl -M…` — код 0
- [x] Документация: `scripts/ARCHITECTURE.md` — строка `:repo-checks` называет хуки, а не только хук сессии

## PR 2: Агенты и скиллы работают по уточнённым правилам
**Объём:** `agents/standards-reviewer.md`, `agents/plan-executor.md`, `skills/execute/SKILL.md`, `skills/decompose/SKILL.md`, `agents/plan-reviewer.md` — тексты правил; ≈ 5 файлов

### Задача 3: Ревьюер стандартов читает строку банка целиком
- Изменить: `agents/standards-reviewer.md:54` — формулировка чтения банка

Тест: не применим — текст агента без логики; проверка формата — `:repo-checks:test` (маркерные блоки, ссылки).

- [x] 1. Правка `agents/standards-reviewer.md:54` — было:
  ```
  1. Прочитай банк знаний — не весь: по оглавлению банка (правило «Банк знаний» выше) — разделы по видам изменённых файлов.
  ```
  стало:
  ```
  1. Прочитай свою строку банка целиком (правило «Банк знаний» выше) — разделы по видам изменённых файлов.
  ```
- [x] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`.
- [x] 3. Коммит.

### Задача 4: Исполнитель отвечает записью, а не пишет журнал
- Изменить: `agents/plan-executor.md:16` — принцип 5
- Изменить: `agents/plan-executor.md:25` — после блока `rules:bash-commands`, вне маркеров: отказ Edit/Write и «routine re-check»
- Изменить: `agents/plan-executor.md:47` — вход «Журнал»
- Изменить: `agents/plan-executor.md:65` — запись «Приёмки» в ответе
- Изменить: `agents/plan-executor.md:102-104` — раздел «Журнал» → «Ответ», шаблон записи тот же

Тест: не применим — текст агента без логики; проверка формата — `:repo-checks:test` (блоки `rules:bash-commands`, `rules:bank`, `agents:working-folder`, `execute:unit` не тронуты).

- [x] 1. Правки `agents/plan-executor.md`:
  - `:16` было:
    ```
    5. **Журнал — всегда** — и при успехе, и при провале.
    ```
    стало:
    ```
    5. **Ответ — всегда** — и при успехе, и при провале: записи по шаблону «Ответа»; в журнал их дописывает `execute`.
    ```
  - после `:25` (`<!-- <<< rules:bash-commands -->`) — пустая строка и абзац:
    ```
    Edit или Write отказаны — шаг остаётся `- [ ]`, причина — в ответ; Bash для записи не используй: хук плагина его остановит. Ответ «Edit did not run yet… routine re-check» — не отказ, а повторная проверка: повтори тот же вызов один раз как есть; отказ — только если отклонён и повтор.
    ```
  - `:47` было:
    ```
    - **Журнал** — путь к `plans/journal/<slug>.md`.
    ```
    стало:
    ```
    - **Журнал** — путь к `plans/journal/<slug>.md`: из него — `<slug>` для файла сообщения коммита (см. «Завершение»); сам журнал не правишь — его ведёт `execute`.
    ```
  - `:65` было: `в журнал — отдельной записью `### Приёмка — попытка <N>: …``; стало: `в ответе — отдельной записью `### Приёмка — попытка <N>: …``.
  - `:102-104` было:
    ```
    ## Журнал

    После завершения — запись в журнал, всегда: и при успехе, и при провале. Дописывай в конец файла — в последний раздел `## Запуск`; чужие записи не трогай. Выполнил и «Приёмку» (см. «Последняя задача блока») — у неё своя запись. Ответ агента — все твои записи этого запуска. Остановись после последней.
    ```
    стало:
    ```
    ## Ответ

    После завершения — ответ, всегда: и при успехе, и при провале. Ответ — все твои записи этого запуска по шаблону ниже; в журнал их дописывает `execute`, журнал не правь. Выполнил и «Приёмку» (см. «Последняя задача блока») — у неё своя запись. Остановись после последней.
    ```
    Шаблон записи `:105-115` — без изменений.
- [x] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`.
- [x] 3. Коммит.

### Задача 5: `execute` ведёт журнал и берёт `--check` из приёмки
- Изменить: `skills/execute/SKILL.md:68` — шаг 4.5: первым пунктом — запись ответа агента в журнал
- Изменить: `skills/execute/SKILL.md:98` — `--check` из строк «Запустить» приёмки

Тест: не применим — текст скилла без логики; проверка формата — `:repo-checks:test`.

- [ ] 1. Правки `skills/execute/SKILL.md`:
  - после `:68` (`   5. Сначала ответ агента, потом план:`) — первым пунктом:
    ```
          - Ответ агента — его записи: допиши их в раздел запуска журнала через Edit как есть, без правок. Агент не ответил — запись `### <задача> — попытка <N>: агент не ответил`. Эта запись — «итог прошлой попытки» для повтора.
    ```
  - `:98` было:
    ```
       - `--check` — команды из «Валидации» записей журнала;
    ```
    стало:
    ```
       - `--check` — команды строк «Запустить `<команда>` — <ожидание>» из `### Приёмка` текущего блока: `grep -nE '^(## |### )|Запустить `' <план>`, строки между `### Приёмка` блока и следующим `## `, команда — в обратных кавычках после «Запустить»; `task pr --check` смотрит только код выхода — команда сама возвращает код ≠ 0, когда ожидание не выполнено. Таких строк нет — PR не открывай: сообщи «в приёмке блока нет команд „Запустить `<команда>`“ — допиши метку в план» и остановись. `task pr` отказал на `--check` — PR не открыт: сообщи ответ `task` и остановись, блок не закрыт; дальше решает пользователь (`--fixes` или правка плана);
    ```
- [ ] 2. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`.
- [ ] 3. Коммит.

### Задача 6: Шаблон плана различает новый код и изменение поведения
- Изменить: `skills/decompose/SKILL.md:118-131` — блок `plan:granularity`
- Изменить: `skills/decompose/SKILL.md:141` — блок `plan:no-stubs`, пример причины падения
- Изменить: `skills/decompose/SKILL.md:305-320` — шаблон шагов задачи и приёмки
- Изменить: `agents/plan-reviewer.md:90-114` — копии блоков 1 в 1
- Изменить: `agents/plan-reviewer.md:118` — правило запусков

- [ ] 1. Тест — `MarkersSpec` сверяет источник и копию; правим сначала источник `skills/decompose/SKILL.md`.
  Блок `plan:granularity` — содержимое между маркерами `:119-130` стало:
  ```
  Шаги задачи — по её виду:
  - **Новый код** — тест без кода не компилируется: красный прогон ничего не доказывает.
    1. Напиши тест.
    2. Реализуй минимальный код, чтобы тест прошёл.
    3. Запусти тесты — убедись, что проходят.
    4. Запусти проверки языка — команды раздела «Проверка» в README кодстайла языка (`docs/code-style/<язык>/README.md` банка) — убедись, что проходят.
    5. Закоммить — тест и код в одном коммите.
  - **Изменение поведения** существующего кода — исправление или новое поведение: тест компилируется на старом коде.
    1. Напиши падающий тест.
    2. Запусти — убедись, что падает на проверке, а не на компиляции.
    3. Реализуй минимальный код, чтобы тест прошёл.
    4. Запусти тесты — убедись, что проходят.
    5. Запусти проверки языка — команды раздела «Проверка» в README кодстайла языка — убедись, что проходят.
    6. Закоммить — тест и код в одном коммите.

  - Задача = одна логическая единица (функция, эндпоинт, компонент); ~6 чекбоксов, больше — если логически атомарно.
  - Тесты не откладываются в отдельную задачу.
  - Рефакторинг без изменения поведения — как новый код: тест под новую сигнатуру с прежними проверками → код → зелёный.
  - Без логики (текст скилла, шаблон, `labels.yml`) — «тест: не применим — <почему>», проверки языка — тоже не применимы; есть проверка формата — она и есть тест.
  ```
  Блок `plan:no-stubs`, `:141` было:
  ```
  Шаг 2 «запуск — падает» — с ожидаемой причиной: «падает: Unresolved reference `withoutComments`»; упал по другой причине — разобраться до кода.
  ```
  стало:
  ```
  Шаг «запуск — падает» — только у изменения поведения, с ожидаемой причиной-проверкой: «падает: expected:<"тело"> but was:<"<!-- подсказка -->тело">»; упал по другой причине, в том числе на компиляции, — разобраться до кода.
  ```
  Шаблон `:305-312` — шаги задачи стали (вместо `- [ ] 1. Падающий тест…` … `- [ ] 6. Коммит — тест и код вместе`):
  ```
  <!-- Новый код: -->
  - [ ] 1. Тест: [случай]
    [блок кода теста]
  - [ ] 2. Минимальный код: [что]
    [блок кода реализации]
  - [ ] 3. Запустить `[конкретный тест]` — зелёный
  - [ ] 4. Запустить проверки языка из «Проверки» README языка в банке — зелёный
  - [ ] 5. Коммит — тест и код вместе

  <!-- Изменение поведения: -->
  - [ ] 1. Падающий тест: [случай]
    [блок кода теста]
  - [ ] 2. Запустить `[конкретный тест]` — падает: [какая проверка не прошла]
  - [ ] 3. Минимальный код: [что]
    [блок кода реализации]
  - [ ] 4. Запустить `[конкретный тест]` — зелёный
  - [ ] 5. Запустить проверки языка из «Проверки» README языка в банке — зелёный
  - [ ] 6. Коммит — тест и код вместе
  ```
  Шаблон `### Приёмка` `:315-320` стало:
  ```
  ### Приёмка
  - [ ] Запустить `[команда полного набора тестов]` — [строка успеха]
  - [ ] Что даёт этот PR — проверено
  - [ ] Крайние случаи обработаны
  - [ ] Последний блок: критерии цели из «Обзора» — по пунктам
  - [ ] Документация: <что обновить — README, `docs/`> — пункт только если есть что обновлять
  <!-- Команда приёмки — только строкой «Запустить `<команда>` — <ожидание>»: её `execute` передаёт в `task pr --check`; приёмка без такой строки останавливает `execute`. `--check` смотрит только код выхода: команда возвращает код ≠ 0, когда ожидание не выполнено (`… | grep -q '<строка>'`). -->
  ```
- [ ] 2. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — падает: копии `plan:granularity` и `plan:no-stubs` в `agents/plan-reviewer.md` расходятся с источником.
- [ ] 3. Копии в `agents/plan-reviewer.md:91-102` и `:108-113` — содержимое блоков 1 в 1 как в источнике выше. `:118` было:
  ```
  - **Два запуска** — «падает: <ожидаемая причина>» и «зелёный», оба с точной командой и ожидаемым выводом; запуск без ожидаемой причины падения — замечание.
  ```
  стало:
  ```
  - **Запуски** — «зелёный» у каждой задачи с кодом; «падает: <ожидаемая причина>» — только у изменения поведения, причина — проверка, а не компиляция; оба с точной командой и ожидаемым выводом. Изменение поведения без «падает», «падает» у нового кода или с причиной-компиляцией — замечание. Приёмка без строки «Запустить `<команда>` — <ожидание>» — замечание.
  ```
- [ ] 4. Запустить `./gradlew :repo-checks:test --tests '*MarkersSpec*'` — зелёный: `BUILD SUCCESSFUL`.
- [ ] 5. Запустить `./gradlew :repo-checks:test` — `BUILD SUCCESSFUL`.
- [ ] 6. Коммит — источник и копия вместе.

### Приёмка
- [ ] Запустить `./gradlew :repo-checks:check` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: тексты задач 3–6 совпадают с «стало»
- [ ] Крайние случаи обработаны: агент не ответил, приёмка без «Запустить», `--check` упал — описаны в `execute`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
- нет

## После завершения
- Ручная проверка на первом `execute` после слияния (другой план):
  - в журнале нет записей агента об обходе через Bash; записи задач дописаны `execute` как есть;
  - `task pr` получил `--check` из строк «Запустить» приёмки; приёмка без «Запустить» останавливает `execute` с подсказкой;
  - в новом плане задача на новый код — без шага «падает», на изменение поведения — с причиной-проверкой;
  - ревьюер стандартов не пишет «не читал» и «просмотрел по списку».
- Права журнала: убрать из `.claude/settings.local.json` правило `Edit(//Users/…/plans/journal/**)`, новая сессия из основной папки, `/execute` — запись в журнал проходит без запроса по правилу `Edit(/plans/journal/**)` из `.claude/settings.json`. Не прошла — новая задача на правило.

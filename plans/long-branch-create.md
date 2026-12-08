# Long-ветка создаётся в проекте с обязательной проверкой

**Цель:** эталон `standards/long` разрешает создать ветку до прогона `check`, чтобы `task plan --long` пушил long-ветку с коммитом плана в проекте с CI.
**Архитектура:** в модель правила `required_status_checks` добавляется параметр GitHub `do_not_enforce_on_create`. Параметр идёт по пути `isStrict`: эталон → запрос и ответ → сравнение. У эталона `long` он `true`, у `dev` — явный `false`.
**Стек:** Kotlin, kotlinx.serialization, Kotest + KotestKit, модули `:core` и `:adapters` в `scripts/`.

---

## Ограничения
- Не трогать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetRequestSpec.kt` и `scripts/adapters/src/test/resources/dto/github/ruleset_request.json` — без них PR укладывается в лимит в 10 файлов. Запись поля в тело запроса проверяет `RepositorySetupActionHandlerSpec` по точной строке JSON.
- Ruleset'ы в проектах меняет только `task setup`: никаких ручных правок и обходов (решение груминга).
- `:core` — без библиотек (`scripts/ARCHITECTURE.md`); порог покрытия `:adapters` — 98, не снижается.
- Без `@Suppress`.

## Обзор
- Что реализуется: параметр `do_not_enforce_on_create` правила `required_status_checks` — в модели, эталонах, запросе и чтении ответа.
- Какую проблему решает: `git push` новой long-ветки отклоняется ruleset'ом `standards/long`, потому что проверка `check` действует и при создании ветки, а коммит плана её ещё не прошёл.
- Как встраивается: `task setup` видит отличие `long` от эталона (`false` ≠ `true`) и перезаписывает ruleset. `dev` с `false` совпадает с эталоном и не трогается. Проекты без прогона `check` не затронуты: у них нет правила `required_status_checks`.
- Критерии цели:
  - тест воспроизводит баг: эталон `long` с обязательной проверкой содержит `do_not_enforce_on_create: true` — существующий `long` с `false` перезаписывается, `dev` с `false` совпадает с эталоном;
  - поле читается из ответа GitHub и пишется в тело запроса;
  - `./gradlew :core:check` и `./gradlew :adapters:check` — `BUILD SUCCESSFUL`.

## Контекст
- Задействованные файлы:
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/RulesetRule.kt:51` — модель `RequiredChecks` (`isStrict`, `contexts`);
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt:24,138` — константа `REQUIRED_CHECKS` и `createStandardRulesets`: общая проверка для `dev` и `long`;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetParametersDto.kt:25` — DTO параметров;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:135` — модель → DTO запроса;
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:145` — DTO ответа → модель.
- Паттерны: новый параметр повторяет путь `isStrict`. Nullable-поле добавляется последним (KT-CLASS-7). Параметр, которого GitHub не прислал, — `null`, и правило с ним отличается от эталона (KDoc `RulesetRule.kt:3`).
- Зависимости: `GitHubJson.format` — `encodeDefaults` выключен, поэтому `null` в тело не пишется (KDoc `RulesetParametersDto.kt:6`). Образец ответа `scripts/adapters/src/test/resources/dto/github/ruleset.json:34` уже содержит `"do_not_enforce_on_create": false`.

## Структура файлов
Отвечает за правило `required_status_checks` и эталоны (`:core`):
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/RulesetRule.kt:51` — поле `isSkippedOnCreate: Boolean? = null`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt:24,138` — две константы проверки: `dev` — `false`, `long` — `true`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt:106` — случай-воспроизведение «long: проверка действует при создании ветки»
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpecData.kt:288,374` — проверки `dev` и `long` раздельно, правила `long` до исправления

Отвечает за обмен параметром с GitHub (`:adapters`):
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetParametersDto.kt:28` — поле `@SerialName("do_not_enforce_on_create")`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:136` — поле → запрос
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:146` — ответ → поле
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetResponseSpec.kt:35` — разбор поля из `ruleset.json`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpecData.kt:55,96` — поле в теле запроса
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpecData.kt:60,156` — поле в ответе и модели

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: исправить эталон `standards/long`, а не обходить ruleset в проекте (груминг #387).
- Решения:
  - `dev` — явный `false`, `long` — `true`: `dev` создаётся до появления `check`, обход при создании `dev` никому не нужен, а явный `false` совпадает с ответом GitHub и не перезаписывает `standards/dev` в проектах с CI;
  - имя поля — `isSkippedOnCreate`: смысл совпадает с параметром GitHub (`true` — проверка при создании не действует), без инверсии, с префиксом `is` (KT-NAME-7);
  - причина `true` у `long` — комментарием у приватной константы, а не KDoc: KDoc только у публичного (KT-DOC-2). Груминг говорил «KDoc» — изменено по банку.
- Как вписывается в систему: путь данных не меняется — чтение → сравнение `data class` → перезапись целиком.
- Обратная совместимость: не нужна. Ruleset'ы, где поля нет, читаются как `null` и при отличии перезаписываются эталоном, как любой другой параметр.
- Запасной: эталон `dev` — `null` вместо `false`. Переходим, если задача 1 покажет, что GitHub не присылает поле при `false`; это решение — к пользователю.
- Отклонено:
  - `true` в обоих эталонах — `task setup` перезаписал бы `standards/dev` в каждом проекте с CI;
  - обход для роли «администратор репозитория» в `standards/long` — отступление от стандарта в каждом проекте;
  - выключать ruleset на время `task plan` — ручной шаг на каждый long-план.

## Технические детали
- Структуры данных: `RulesetRule.RequiredChecks(isStrict, contexts, isSkippedOnCreate)`, все поля `Boolean?`/`List<String>?` с `= null`; `RulesetParametersDto.isSkippedOnCreate: Boolean? = null` ↔ JSON `do_not_enforce_on_create`.
- Параметры и форматы: в теле запроса поле идёт последним в `parameters` — по порядку объявления в DTO: `strict_required_status_checks_policy`, `required_status_checks`, `do_not_enforce_on_create`.
- Поток обработки на пилоте: `dev` — `false` = `false` → `[ok]`; `long` — `false` ≠ `true` → `UpdateRuleset` с `differing = [required_status_checks]` → `PUT` эталоном.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: `task plan --long` создаёт long-ветку в проекте с обязательной проверкой
  - [ ] Задача 1: GitHub присылает `do_not_enforce_on_create` при `false`
  - [ ] Задача 2: эталон `long` не применяет проверку при создании ветки
  - [ ] Задача 3: параметр читается из ответа GitHub и пишется в запрос
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- в проекте пилота `task setup` приводит `standards/long` к эталону, `task setup --check` выводит `[ok]`;
- в проекте пилота `task plan --long` создаёт ветку `long/<N>-<slug>` с планом.

## PR 1: `task plan --long` создаёт long-ветку в проекте с обязательной проверкой
**Объём:** 5 файлов кода (`RulesetRule`, `RulesetFacts`, `RulesetParametersDto`, `RepositorySetupActionHandler`, `RepositorySetupFacts`) и 5 файлов тестов (`RulesetFactsSpec`, `RulesetFactsSpecData`, `RulesetResponseSpec`, `RepositorySetupActionHandlerSpecData`, `RepositorySetupFactsSpecData`); ≈ 10 файлов

### Задача 1: GitHub присылает `do_not_enforce_on_create` при `false`
Проверка допущения груминга до кода; файлов не меняет. Тест: не применим — это опыт на живом репозитории, а не код.

- [ ] 1. Узнать репозиторий пилота: `git -C ../KotestKit remote get-url origin` — вывод вида `git@github.com:<владелец>/<репозиторий>.git`
- [ ] 2. Найти id ruleset'а `standards/dev`: `gh api repos/<владелец>/<репозиторий>/rulesets --jq '.[] | select(.name == "standards/dev") | .id'` — одно число
- [ ] 3. Прочитать параметры проверки: `gh api repos/<владелец>/<репозиторий>/rulesets/<id> --jq '.rules[] | select(.type == "required_status_checks") | .parameters'` — ожидается `"do_not_enforce_on_create":false`
- [ ] 4. Поле есть — задача 2. Поля нет — ⚠️, остановиться: эталон `dev` с `false` перезаписывал бы `standards/dev` в каждом проекте с CI; решение (запасной: `dev` — `null`) — за пользователем

### Задача 2: эталон `long` не применяет проверку при создании ветки
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/RulesetRule.kt:51` — поле `isSkippedOnCreate`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt:24,138` — константы `DEV_REQUIRED_CHECKS`, `LONG_REQUIRED_CHECKS`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt:106` — случай-воспроизведение
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpecData.kt` — данные проверок

- [ ] 1. Падающий тест: существующий `long` с проверкой при создании отличается от эталона; `dev` с `false` совпадает (случай «по стандарту, прогон check есть»).

  `RulesetFactsSpecData.kt`: заменить приватную функцию в конце файла (строки 374–376)
  ```kotlin
  private fun makeCheckRequiredChecks(): RulesetRule.RequiredChecks {
      return RulesetRule.RequiredChecks(isStrict = true, contexts = listOf(element = "check"))
  }
  ```
  на
  ```kotlin
  private fun makeDevRequiredChecks(): RulesetRule.RequiredChecks {
      return makeRequiredChecks(isSkippedOnCreate = false)
  }

  private fun makeLongRequiredChecks(): RulesetRule.RequiredChecks {
      return makeRequiredChecks(isSkippedOnCreate = true)
  }

  private fun makeRequiredChecks(isSkippedOnCreate: Boolean): RulesetRule.RequiredChecks {
      return RulesetRule.RequiredChecks(
          isStrict = true,
          contexts = listOf(element = "check"),
          isSkippedOnCreate = isSkippedOnCreate,
      )
  }
  ```
  Затем в правилах `long` — `makeNoNonFastForwardLongRules` (строка 290), `makeOneApprovalLongRules` (строка 297), `makeStandardLong` (строка 318) — заменить вызов `makeCheckRequiredChecks()` на `makeLongRequiredChecks()`. Остальные вызовы `makeCheckRequiredChecks()` — правила `dev` — заменить на `makeDevRequiredChecks()` (Edit с `replace_all`).

  После `makeNoChecksLongRules` (строка 302) добавить:
  ```kotlin
  // Эталон long до исправления: проверка действует и при создании ветки — task plan --long не пушит ветку.
  fun makeEnforcedOnCreateLongRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.NonFastForward,
          makeStandardPullRequest(),
          makeRequiredChecks(isSkippedOnCreate = false),
      )
  }
  ```

  `RulesetFactsSpec.kt`: после случая «long: нет required_status_checks при прогоне» (строка 106) добавить:
  ```kotlin
          case(
              arg1 = "long: проверка действует при создании ветки",
              arg2 = makeLongDiffersFacts(long = makeLongWithRules(rules = makeEnforcedOnCreateLongRules())),
              arg3 = makeLongUpdateResult(differing = listOf(element = "required_status_checks")),
          ),
  ```
- [ ] 2. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — падает: ошибка компиляции — у `RequiredChecks` нет параметра `isSkippedOnCreate` (`No parameter with name 'isSkippedOnCreate' found`)
- [ ] 3. Минимальный код.

  `RulesetRule.kt`: заменить KDoc и класс `RequiredChecks` (строки 51–58) на
  ```kotlin
      /**
       * Правило `required_status_checks`: [contexts] — имена обязательных проверок, [isStrict] — ветка PR свежая,
       * [isSkippedOnCreate] — проверка не действует при создании ветки.
       */
      data class RequiredChecks(
          val isStrict: Boolean? = null,
          val contexts: List<String>? = null,
          val isSkippedOnCreate: Boolean? = null,
      ) : RulesetRule {

          override val type: String = REQUIRED_STATUS_CHECKS
      }
  ```

  `RulesetFacts.kt`: заменить константу `REQUIRED_CHECKS` (строки 24–27) на
  ```kotlin
  // dev — явно false: так GitHub отдаёт ruleset'ы, созданные без параметра, и standards/dev проектов не перезаписывается.
  private val DEV_REQUIRED_CHECKS = RulesetRule.RequiredChecks(
      isStrict = true,
      contexts = listOf(RulesetFacts.REQUIRED_CHECK),
      isSkippedOnCreate = false,
  )

  // task plan --long пушит новую ветку сразу с коммитом плана, который check ещё не прогнал: проверка при создании
  // отклонила бы пуш. Слияние в long-ветку по-прежнему только через PR с check.
  private val LONG_REQUIRED_CHECKS = RulesetRule.RequiredChecks(
      isStrict = true,
      contexts = listOf(RulesetFacts.REQUIRED_CHECK),
      isSkippedOnCreate = true,
  )
  ```
  В `createStandardRulesets` заменить строку
  ```kotlin
      val checks = if (hasCheckRun) listOf(REQUIRED_CHECKS) else emptyList()
  ```
  на
  ```kotlin
      val devChecks = if (hasCheckRun) listOf(DEV_REQUIRED_CHECKS) else emptyList()
      val longChecks = if (hasCheckRun) listOf(LONG_REQUIRED_CHECKS) else emptyList()
  ```
  и в том же методе `rules = devRules + checks,` → `rules = devRules + devChecks,`; `rules = listOf(RulesetRule.NonFastForward, PULL_REQUEST) + checks,` → `rules = listOf(RulesetRule.NonFastForward, PULL_REQUEST) + longChecks,`.
- [ ] 4. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`; `./gradlew :adapters:check` — тоже `BUILD SUCCESSFUL`: модель с новым полем по умолчанию `null` не ломает данные адаптеров
- [ ] 6. Коммит — тест и код вместе

### Задача 3: параметр читается из ответа GitHub и пишется в запрос
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetParametersDto.kt:28` — поле DTO
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:136` — модель → DTO
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt:146` — DTO → модель
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetResponseSpec.kt:35` — разбор образца
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpecData.kt:55,96` — тело запроса
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpecData.kt:60,156` — ответ и модель

- [ ] 1. Падающие тесты.

  `RulesetResponseSpec.kt`: в `RulesetParametersDto` правила `required_status_checks` (строки 34–37) — образец `ruleset.json:34` уже содержит поле:
  ```kotlin
                  parameters = RulesetParametersDto(
                      isStrict = true,
                      statusChecks = listOf(StatusCheckDto(context = "check")),
                      isSkippedOnCreate = false,
                  ),
  ```

  `RepositorySetupActionHandlerSpecData.kt`: в `makeDevRulesetUpdate` (строки 96–99)
  ```kotlin
                  RulesetRule.RequiredChecks(
                      isStrict = true,
                      contexts = listOf(element = "check"),
                      isSkippedOnCreate = false,
                  ),
  ```
  и последняя строка `DEV_RULESET_BODY` (строка 56)
  ```kotlin
      "\"required_status_checks\":[{\"context\":\"check\"}],\"do_not_enforce_on_create\":false}}]}"
  ```

  `RepositorySetupFactsSpecData.kt`: в `SETUP_FACTS_DEV_RULESET` строку 60
  ```kotlin
      "\"strict_required_status_checks_policy\":true,\"required_status_checks\":[{\"context\":\"check\"}]}}," +
  ```
  заменить на
  ```kotlin
      "\"strict_required_status_checks_policy\":true,\"do_not_enforce_on_create\":false," +
      "\"required_status_checks\":[{\"context\":\"check\"}]}}," +
  ```
  и в `makeEvaluatedDevRuleset` (строки 156–159)
  ```kotlin
              RulesetRule.RequiredChecks(
                  isStrict = true,
                  contexts = listOf(element = "check"),
                  isSkippedOnCreate = false,
              ),
  ```
- [ ] 2. Запустить `./gradlew :adapters:test --tests '*RulesetResponseSpec*'` — падает: ошибка компиляции — у `RulesetParametersDto` нет параметра `isSkippedOnCreate` (`No parameter with name 'isSkippedOnCreate' found`)
- [ ] 3. Минимальный код.

  `RulesetParametersDto.kt`: после `statusChecks` (строка 28) добавить
  ```kotlin
      @SerialName("do_not_enforce_on_create")
      val isSkippedOnCreate: Boolean? = null,
  ```

  `RepositorySetupActionHandler.kt`: ветка `is RulesetRule.RequiredChecks` (строки 135–139)
  ```kotlin
              is RulesetRule.RequiredChecks -> RulesetParametersDto(
                  isStrict = rule.isStrict,
                  statusChecks = rule.contexts
                      ?.map { context -> StatusCheckDto(context = context) },
                  isSkippedOnCreate = rule.isSkippedOnCreate,
              )
  ```

  `RepositorySetupFacts.kt`: ветка `RulesetRule.REQUIRED_STATUS_CHECKS` (строки 145–149)
  ```kotlin
              RulesetRule.REQUIRED_STATUS_CHECKS -> RulesetRule.RequiredChecks(
                  isStrict = parameters?.isStrict,
                  contexts = parameters?.statusChecks
                      ?.map { check -> check.context },
                  isSkippedOnCreate = parameters?.isSkippedOnCreate,
              )
  ```
- [ ] 4. Запустить `./gradlew :adapters:test --tests '*RulesetResponseSpec*' --tests '*RepositorySetupActionHandlerSpec*' --tests '*RepositorySetupFactsSpec*'` — `BUILD SUCCESSFUL`
- [ ] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [ ] 6. Коммит — тест и код вместе

### Приёмка
- [ ] Что даёт этот PR — проверено: случай «long: проверка действует при создании ветки» зелёный, «по стандарту, прогон check есть» зелёный
- [ ] Крайние случаи обработаны: проекты без прогона `check` — случаи «ruleset'ов нет, CI нет» и «workflow без прогона» зелёные без изменений данных
- [ ] Полный набор тестов зелёный: `./gradlew check`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам

## Открыто
- Присылает ли GitHub `do_not_enforce_on_create` при `false` — закрывает задача 1; поля нет — решение о `dev` за пользователем — до задачи 2.

## После завершения
- Ручная проверка: в проекте пилота `task setup` → в выводе перезапись `standards/long` (`required_status_checks`), `standards/dev` не трогается; затем `task setup --check` → `[ok]`; затем `task plan <N> <slug> --long --issue-parts <файл>` → ветка `long/<N>-<slug>` с коммитом плана в `origin`.

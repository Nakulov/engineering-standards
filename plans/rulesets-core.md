# Rulesets по схеме ядра

**Цель:** шаг `setup` «защита» работает по схеме ядра «спросить → решить → выполнить»: факты ruleset'ов собирает адаптер, отличия от эталона решает чистая `decideRulesets()` в `:core`, изменения — действия `CreateRuleset`, `UpdateRuleset`, `DeleteBranchProtection`.
**Архитектура:** модель ruleset (`Ruleset`, sealed `RulesetRule`) — в `:core`, эталоны трёх ruleset'ов — там же; `decideRulesets` сравнивает правила по типу. Ответы `gh api` и тело запроса — DTO в `:adapters`, тело уходит в stdin `gh api --input -`. Старый шаг `Rulesets` (строки сверки `FLATTEN_JQ`, JSON строками) удаляется.
**Стек:** Kotlin, kotlinx.serialization (`GitHubJson.format`), Dagger 2 (`:app`), Kotest `BehaviorSpec` + KotestKit, mockk.

---

## Ограничения
- Не трогать: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Labels.kt`, `BoardSetup.kt` — остаются `Legacy`, их переводят другие подзадачи эпика #165.
- `:core` — без модулей и библиотек (`scripts/ARCHITECTURE.md:22`): модель ruleset без аннотаций сериализации, формат GitHub — только DTO `:adapters`.
- Без `@Suppress` (KT-DOC-7): нарушение detekt исправляется в коде или — вопрос пользователю.
- Блок PR — не больше 10 файлов, считая тесты, данные и ресурсы; удаления не считаются.
<!-- Упёрся в ограничение — остановись, новый круг обсуждения с пользователем. -->

## Обзор
- Что реализуется: шаг «защита» на схеме ядра — модель ruleset и эталоны в `:core`, `decideRulesets()`, три действия, обработчик, DTO ответов и тела, сборщик фактов `getRulesets()`, замена `Legacy(Rulesets…)` в `SetupModule`.
- Какую проблему решает, что даёт: шаг больше не вызывает `gh api` сам, не сверяет строками jq и не собирает JSON строками; решение проверяется чистой спекой без моков; эталон — одно представление (модель) вместо строк сверки и литералов JSON.
- Как встраивается: порт `RepositorySetupFactSource` (уже есть с `getRepositorySettings()`) получает `getRulesets()`; действия — в `GitHubAction.RepositorySetupAction`, выполняет `RepositorySetupActionHandler` (уже есть); шаг — `createRulesetsEntry()` на месте `Legacy(Rulesets…)`.
- Критерии цели:
  - спека `decideRulesets` зелёная, без моков (`RulesetFactsSpec`);
  - спеки обработчика действий, сборщика фактов и DTO зелёные;
  - старый шаг `Rulesets.kt` и его спеки удалены;
  - `task setup --check` в настроенном репозитории с прогоном `check` на `dev` — `[ok] защита`;
  - классическая защита `dev`: без `--confirm` — `[нужен --confirm]`, с `--confirm` — снята, ruleset действует.

## Контекст
- Задействованные файлы:
  - `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt` — старый шаг: тексты строк, эталоны, порядок запросов
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:82` — `RepositorySetupAction` с `UpdateRepositorySettings`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RepositorySettingsFacts.kt` — образец «факты + эталон + `decide…`»
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/MessageKind.kt` — `UNAVAILABLE`, `WAITING_CI`, `NOTE`, `DEVIATION`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/InitialBranchFacts.kt:26` — `InitialBranchFacts.DEV = "dev"`
  - `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — порт области
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — сборщик области
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt:19` — `when (action)` по sealed: новое действие без ветки не компилируется
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt` — `read`, `findOrNull` (404 → `null`), `readUnlessPlanLimited` (403 плана → `null`), `write(args, input)` (stdin), `readPages` (`--paginate --slurp`)
  - `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHubJson.kt` — `format = Json { ignoreUnknownKeys = true }`: `encodeDefaults` выключен — `null` с умолчанием `null` в тело не пишется
  - `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt:68` — `SetupEntry.Legacy(Rulesets(gitHub, scratch))`
- Паттерны: шаг ядра — `RepositorySettingsFacts` + `RepositorySetupFacts` + `RepositorySetupActionHandler` (#259); DTO — `RepositorySettingsResponse` + `RepositorySettingsResponseSpec` (`withJson(json = GitHubJson.format)`); 404 → `null` — `RepositoryBranchFacts`.
- Зависимости: detekt `TooManyFunctions` — `allowedFunctionsPerObject/Class/File: 11`, находка при `> 11` (байткод detekt 2.0.0-alpha.6, `if_icmple`): `GitHub` — 10 функций (+1 = 11, проходит), `SetupModule` — 11 (+1 = 12, падает → `create…Entry` выносятся из объекта, задача 9).
- Формат ответа `GET rulesets/{id}` снят с этого репозитория (`gh api repos/{owner}/{repo}/rulesets/<id>`, 2026-12-04): `conditions.ref_name.include`, `rules[].type`, `rules[].parameters`, `bypass_actors`, лишние ключи (`required_reviewers`, `require_extra_approval_for_unattributed_changes`). Параметры `required_status_checks` (`strict_required_status_checks_policy`, `required_status_checks: [{context, integration_id}]`) — предполагаю по документации GitHub: прогона `check` на `dev` здесь нет, живого образца тоже.

## Структура файлов

PR 1 — тело ruleset'а в формате GitHub:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetRequest.kt` — тело POST/PUT ruleset'а
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetConditionsDto.kt` — условия ruleset'а
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RefNameConditionDto.kt` — шаблоны ссылок
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetRuleDto.kt` — правило ruleset'а
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetParametersDto.kt` — параметры правил
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusCheckDto.kt` — обязательная проверка
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetRequestSpec.kt`, `scripts/adapters/src/test/resources/dto/github/ruleset_request.json` — тело ↔ образец

PR 2 — действия ruleset'ов выполняются:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/RulesetRule.kt` — правило ruleset'а; вход: `RulesetRule.type: String`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/RulesetRuleSpec.kt` — типы правил в API
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Ruleset.kt` — ruleset в терминах стандарта
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:106` — `CreateRuleset`, `UpdateRuleset`, `DeleteBranchProtection`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt` — строки и «удаляющее» новых действий
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt` — ветки трёх действий; вход: `perform(action: RepositorySetupAction)`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt`, `RepositorySetupActionHandlerSpecData.kt` — аргументы и тело по действиям

PR 3 — решение шага «защита»:
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/ExistingRuleset.kt` — ruleset репозитория с `id`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt` — факты, эталоны, `decideRulesets()`; вход: `RulesetFacts.decideRulesets(): StepResult`
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt`, `RulesetFactsSpecData.kt` — решение по случаям

PR 4 — слой `gh` читает ruleset'ы:
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/TotalCountResponse.kt` — число элементов списка
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/TotalCountResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/check_runs.json`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetResponse.kt` — ответ ruleset'а целиком
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetResponseSpec.kt`, `scripts/adapters/src/test/resources/dto/github/ruleset.json`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:95` — `readPagesUnlessPlanLimited(path): String?`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt` — случаи нового метода

PR 5 — шаг «защита» на схеме ядра:
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — `getRulesets(): RulesetFacts`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetSummaryDto.kt` — элемент списка ruleset'ов
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt` — `getRulesets()`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt` — случаи сборщика
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt` — делегирование `getRulesets()`
- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `createRulesetsEntry()`; `create…Entry` — функции файла
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — убрать строки `Rulesets`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/RulesetsSpec.kt`, `RulesetsSpecData.kt`

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга #225 (пункты 2–4, секции «Компоненты», «Поток данных», «Обработка ошибок», «Тестирование») — доменная модель ruleset в `:core`, `decide` сравнивает правила по типу.
- Решения:
  - модель — в пакете `action` (`Ruleset`, `RulesetRule`), как `SettingChange`: её несут действия, а `setup` уже зависит от `action` — без встречной зависимости пакетов;
  - отличие ruleset'а — поля (`target`, `include`, `enforcement`, `bypass_actors`) и типы правил, текст — «ruleset standards/dev отличается: enforcement, pull_request» — уточнено при плане: груминг называл только типы правил, а старый шаг сверял и поля;
  - `RulesetFacts.Available` получает `foreignNames` — уточнено при плане: подробности читаются только для эталонных имён, а `NOTE` про чужие нужны имена;
  - типы правил — константы `RulesetRule.DELETION…`: их читают и модель, и сборщик (`when (dto.type)`), одно значение в одном месте (KT-CLASS-3);
  - `REQUIRED_CHECK = "check"` и `STANDARD_NAMES` — публичные константы `RulesetFacts`: сборщик запрашивает прогоны `check` и подробности только эталонных имён;
  - сопоставление модели ↔ DTO — приватные функции обработчика (тело) и сборщика (ответ), как в `RepositorySetupFacts.getRepositorySettings()`: у DTO нет публичных вызовов, спека DTO — только образец;
  - список ruleset'ов — `GitHub.readPagesUnlessPlanLimited(path)`: все страницы, как у старого шага (`listRest`), и 403 плана → `null`; `readUnlessPlanLimited` остаётся (функций в `GitHub` — 11 при допустимых 11);
  - `create…Entry` в `SetupModule.kt` — функции файла, не объекта: в объекте 11 функций, двенадцатая роняет `TooManyFunctions`; решение пользователя (2026-12-04).
- Как вписывается в систему: шаг стоит на том же месте списка `SetupModule`; строки отчёта — общий формат `StepResult` (`[ok] защита`, `[отклонение] защита: …`, `[нужен --confirm] защита: …`).
- Обратная совместимость: не нужна — внутренний код программы `task`; меняется вывод: строки `[ok] защита: обязательная проверка check` и `[ok] защита: ruleset …` уходят в общее `[ok] защита` (решение 1 #165), отклонение ruleset'а — именами полей и типов правил вместо строк `тип.параметр=JSON`.
- Запасной: нет — подход единственный по решению груминга; уточнения формата — в «Решено в работе».
- Отклонено: строки сверки `FLATTEN_JQ` в фактах — два представления эталона (строки и структура для тела), литералы JSON в `:core`; три блока PR — блок «факты и подключение» ≈ 15 файлов; четыре блока — действия без ветки обработчика не компилируются, а действия + обработчик + DTO тела ≈ 14 файлов.

## Технические детали
- Структуры данных:
  - `Ruleset(name, target, include: List<String>, isActive, bypassCount, rules: List<RulesetRule>)`;
  - `RulesetRule`: `Deletion`, `NonFastForward`, `Update` (data object), `PullRequest(requiredApprovals?, shouldDismissStaleReviews?, isCodeOwnerReviewRequired?, isLastPushApprovalRequired?, isThreadResolutionRequired?, mergeMethods?)`, `RequiredChecks(isStrict?, contexts?)`, `Other(type)`;
  - `RulesetFacts`: `Unavailable` / `Available(rulesets: List<ExistingRuleset>, foreignNames, hasCheckRun, hasWorkflows, isDevProtected)`; `ExistingRuleset(id: Long, ruleset)`;
  - действия: `CreateRuleset(ruleset)`, `UpdateRuleset(id, ruleset, differing)`, `DeleteBranchProtection(branch)` — удаляющее.
- Параметры и форматы:
  - тело — `GitHubJson.format.encodeToString(RulesetRequest)`, `gh api --method POST|PUT <path> --input -`, тело в stdin; `null`-параметры не пишутся;
  - `enforcement`: `isActive` → `active`, иначе `disabled`; из ответа — `active` → `true`, любое другое (`evaluate`, `disabled`) → `false`;
  - параметра нет в ответе → `null` ≠ эталон → `UpdateRuleset` (решение 5 #260).
- Поток обработки (сборщик): 1) `readPagesUnlessPlanLimited(rulesets)` → `null` = `Unavailable`, стоп; 2) `rulesets/{id}` только для `STANDARD_NAMES`; 3) `findOrNull(branches/dev)` → есть → `commits/dev/check-runs?check_name=check`; 4) прогона нет → `actions/workflows`; 5) `findOrNull(branches/dev/protection)`.
- Решение: `Unavailable` → `UNAVAILABLE`, действий нет; эталоны `dev`, `long`, `tags` (`RequiredChecks` в `dev`/`long` только при прогоне) — нет → `CreateRuleset`, отличие → `UpdateRuleset`; `isDevProtected` → `DeleteBranchProtection("dev")` последним; сообщения: прогона нет — `WAITING_CI` (нет workflow) или `DEVIATION` (workflow есть), затем `NOTE` на каждое чужое имя.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: тело ruleset'а в формате GitHub
  - [x] Задача 1: DTO тела ruleset'а
  - [x] Приёмка
- PR 2: действия ruleset'ов выполняются
  - [x] Задача 2: правила ruleset'а с типами API
  - [x] Задача 3: ruleset, три действия и их выполнение
  - [x] Приёмка
- PR 3: решение шага «защита»
  - [x] Задача 4: факты ruleset'ов и `decideRulesets()`
  - [x] Приёмка
- PR 4: слой `gh` читает ruleset'ы
  - [x] Задача 5: DTO числа элементов
  - [x] Задача 6: DTO ruleset'а из ответа
  - [x] Задача 7: все страницы списка с 403 плана
  - [x] Приёмка
- PR 5: шаг «защита» на схеме ядра
  - [x] Задача 8: факты ruleset'ов из `gh api`
  - [ ] Задача 9: шаг ядра вместо старого `Rulesets`
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `task setup` в репозитории с классической защитой `dev` — раздел «После завершения»

## PR 1: тело ruleset'а в формате GitHub
**Объём:** шесть DTO в `scripts/adapters/…/task/github/`, спека и образец; ≈ 8 файлов

### Задача 1: DTO тела ruleset'а — тело запроса совпадает с форматом GitHub
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetRequest.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetConditionsDto.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RefNameConditionDto.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetRuleDto.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetParametersDto.kt`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/StatusCheckDto.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetRequestSpec.kt`
- Создать: `scripts/adapters/src/test/resources/dto/github/ruleset_request.json`

- [x] 1. Падающий тест: эталон `standards/dev` с обязательной проверкой ↔ образец

  `scripts/adapters/src/test/resources/dto/github/ruleset_request.json`:
  ```json
  {
    "name": "standards/dev",
    "target": "branch",
    "enforcement": "active",
    "bypass_actors": [],
    "conditions": {
      "ref_name": {
        "include": ["refs/heads/dev"],
        "exclude": []
      }
    },
    "rules": [
      {"type": "deletion"},
      {"type": "non_fast_forward"},
      {
        "type": "pull_request",
        "parameters": {
          "required_approving_review_count": 0,
          "dismiss_stale_reviews_on_push": false,
          "require_code_owner_review": false,
          "require_last_push_approval": false,
          "required_review_thread_resolution": true,
          "allowed_merge_methods": ["squash"]
        }
      },
      {
        "type": "required_status_checks",
        "parameters": {
          "strict_required_status_checks_policy": true,
          "required_status_checks": [{"context": "check"}]
        }
      }
    ]
  }
  ```

  `RulesetRequestSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class RulesetRequestSpec : BehaviorSpec({
      val request = RulesetRequest(
          name = "standards/dev",
          target = "branch",
          enforcement = "active",
          bypassActors = emptyList(),
          conditions = RulesetConditionsDto(
              refName = RefNameConditionDto(
                  include = listOf(element = "refs/heads/dev"),
                  exclude = emptyList(),
              ),
          ),
          rules = listOf(
              RulesetRuleDto(type = "deletion"),
              RulesetRuleDto(type = "non_fast_forward"),
              RulesetRuleDto(
                  type = "pull_request",
                  parameters = RulesetParametersDto(
                      requiredApprovals = 0,
                      shouldDismissStaleReviews = false,
                      isCodeOwnerReviewRequired = false,
                      isLastPushApprovalRequired = false,
                      isThreadResolutionRequired = true,
                      mergeMethods = listOf(element = "squash"),
                  ),
              ),
              RulesetRuleDto(
                  type = "required_status_checks",
                  parameters = RulesetParametersDto(
                      isStrict = true,
                      statusChecks = listOf(StatusCheckDto(context = "check")),
                  ),
              ),
          ),
      )

      withJson(json = GitHubJson.format) {
          shouldEncodeTest(value = request, resource = "dto/github/ruleset_request.json")
          shouldDecodeTest(resource = "dto/github/ruleset_request.json", expected = request)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RulesetRequestSpec*'` — падает: `Unresolved reference: RulesetRequest`
- [x] 3. Минимальный код: шесть DTO

  `RulesetRequest.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable
  import kotlinx.serialization.json.JsonObject

  /**
   * Тело `gh api --method POST|PUT …/rulesets`: ruleset стандарта. [bypassActors] стандарт не допускает — пустой список
   * снимает чужие обходы.
   */
  @Serializable
  data class RulesetRequest(
      val name: String,
      val target: String,
      val enforcement: String,
      @SerialName("bypass_actors")
      val bypassActors: List<JsonObject>,
      val conditions: RulesetConditionsDto,
      val rules: List<RulesetRuleDto>,
  )
  ```

  `RulesetConditionsDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Условия ruleset'а: к каким ссылкам он применяется. */
  @Serializable
  data class RulesetConditionsDto(
      @SerialName("ref_name")
      val refName: RefNameConditionDto,
  )
  ```

  `RefNameConditionDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Шаблоны ссылок ruleset'а: [include] — к каким применяется, [exclude] — какие исключены. */
  @Serializable
  data class RefNameConditionDto(
      val include: List<String>,
      val exclude: List<String>,
  )
  ```

  `RulesetRuleDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Правило ruleset'а: [type] — тип в API, [parameters] — только у правил с параметрами. */
  @Serializable
  data class RulesetRuleDto(
      val type: String,
      val parameters: RulesetParametersDto? = null,
  )
  ```

  `RulesetParametersDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /**
   * Параметры правил `pull_request` и `required_status_checks` одним DTO: у правила заполнены только свои, остальные —
   * `null` и в тело не пишутся (`encodeDefaults` у [GitHubJson.format] выключен). Параметр, которого GitHub не прислал,
   * — `null`: правило с ним отличается от эталона.
   */
  @Serializable
  data class RulesetParametersDto(
      @SerialName("required_approving_review_count")
      val requiredApprovals: Int? = null,
      @SerialName("dismiss_stale_reviews_on_push")
      val shouldDismissStaleReviews: Boolean? = null,
      @SerialName("require_code_owner_review")
      val isCodeOwnerReviewRequired: Boolean? = null,
      @SerialName("require_last_push_approval")
      val isLastPushApprovalRequired: Boolean? = null,
      @SerialName("required_review_thread_resolution")
      val isThreadResolutionRequired: Boolean? = null,
      @SerialName("allowed_merge_methods")
      val mergeMethods: List<String>? = null,
      @SerialName("strict_required_status_checks_policy")
      val isStrict: Boolean? = null,
      @SerialName("required_status_checks")
      val statusChecks: List<StatusCheckDto>? = null,
  )
  ```

  `StatusCheckDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Обязательная проверка правила `required_status_checks`: [context] — имя проверки. */
  @Serializable
  data class StatusCheckDto(
      val context: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RulesetRequestSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: тело эталона кодируется ровно в образец, `null`-параметры не пишутся
- [x] Крайние случаи обработаны: правило без параметров — без ключа `parameters`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 2: действия ruleset'ов выполняются
**Объём:** модель в `:core/action`, три действия, ветки обработчика; ≈ 9 файлов

### Задача 2: правила ruleset'а с типами API
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/RulesetRule.kt` — правило ruleset'а
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/RulesetRuleSpec.kt` — тип каждого правила

- [x] 1. Падающий тест: тип правила в API
  ```kotlin
  package io.github.nakulov.standards.action

  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class RulesetRuleSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "тип в API: ${case.arg2}" },
          case(arg1 = RulesetRule.Deletion, arg2 = "deletion"),
          case(arg1 = RulesetRule.NonFastForward, arg2 = "non_fast_forward"),
          case(arg1 = RulesetRule.Update, arg2 = "update"),
          case(arg1 = RulesetRule.PullRequest(), arg2 = "pull_request"),
          case(arg1 = RulesetRule.RequiredChecks(), arg2 = "required_status_checks"),
          case(arg1 = RulesetRule.Other(type = "merge_queue"), arg2 = "merge_queue"),
      ) { rule, expected ->
          shouldReturnTest(expected) {
              rule.type
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesetRuleSpec*'` — падает: `Unresolved reference: RulesetRule`
- [x] 3. Минимальный код: `RulesetRule.kt`
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Правило ruleset'а GitHub; [type] — тип правила в API. Параметр, которого GitHub не прислал, — `null`: такое правило
   * отличается от эталона. Тип, которого стандарт не знает, — [Other].
   */
  sealed interface RulesetRule {

      companion object {

          const val DELETION = "deletion"
          const val NON_FAST_FORWARD = "non_fast_forward"
          const val UPDATE = "update"
          const val PULL_REQUEST = "pull_request"
          const val REQUIRED_STATUS_CHECKS = "required_status_checks"
      }

      val type: String

      data object Deletion : RulesetRule {

          override val type: String = DELETION
      }

      data object NonFastForward : RulesetRule {

          override val type: String = NON_FAST_FORWARD
      }

      data object Update : RulesetRule {

          override val type: String = UPDATE
      }

      /**
       * Правило `pull_request`: [requiredApprovals] — сколько одобрений нужно для слияния, [mergeMethods] — разрешённые
       * способы слияния.
       */
      data class PullRequest(
          val requiredApprovals: Int? = null,
          val shouldDismissStaleReviews: Boolean? = null,
          val isCodeOwnerReviewRequired: Boolean? = null,
          val isLastPushApprovalRequired: Boolean? = null,
          val isThreadResolutionRequired: Boolean? = null,
          val mergeMethods: List<String>? = null,
      ) : RulesetRule {

          override val type: String = PULL_REQUEST
      }

      /** Правило `required_status_checks`: [contexts] — имена обязательных проверок, [isStrict] — ветка PR свежая. */
      data class RequiredChecks(
          val isStrict: Boolean? = null,
          val contexts: List<String>? = null,
      ) : RulesetRule {

          override val type: String = REQUIRED_STATUS_CHECKS
      }

      /** Правило типа [type], которого стандарт не знает: в эталоне его нет, ruleset с ним отличается. */
      data class Other(
          override val type: String,
      ) : RulesetRule
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesetRuleSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 3: ruleset, три действия и их выполнение
Действия и ветки обработчика — одна задача: `when (action)` обработчика (`RepositorySetupActionHandler.kt:19`) по sealed-типу без ветки нового действия не компилируется.

- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/Ruleset.kt` — ruleset в терминах стандарта
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/action/GitHubAction.kt:106` — три действия в `RepositorySetupAction`
- Изменить: `scripts/core/src/test/kotlin/io/github/nakulov/standards/action/GitHubActionSpec.kt`, `GitHubActionSpecData.kt`
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandler.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/action/RepositorySetupActionHandlerSpec.kt`, `RepositorySetupActionHandlerSpecData.kt`

- [x] 1. Падающие тесты: строки и «удаляющее» действий; аргументы и тело `gh` по действиям

  `GitHubActionSpecData.kt` — дописать в конец:
  ```kotlin
  const val RULESET_ACTION_CREATE_DESCRIPTION = "нет ruleset standards/tags"
  const val RULESET_ACTION_CREATE_REPORT = "создан ruleset standards/tags"
  const val RULESET_ACTION_UPDATE_DESCRIPTION = "ruleset standards/dev отличается: enforcement, pull_request"
  const val RULESET_ACTION_UPDATE_REPORT = "ruleset standards/dev исправлен"
  const val PROTECTION_ACTION_DELETE_DESCRIPTION = "удалит классическую защиту dev — её заменяет ruleset"
  const val PROTECTION_ACTION_DELETE_REPORT = "классическая защита dev удалена"

  fun makeTagsRulesetCreate(): GitHubAction.RepositorySetupAction.CreateRuleset {
      return GitHubAction.RepositorySetupAction.CreateRuleset(
          ruleset = Ruleset(
              name = "standards/tags",
              target = "tag",
              include = listOf(element = "refs/tags/v*"),
              isActive = true,
              bypassCount = 0,
              rules = listOf(
                  RulesetRule.Deletion,
                  RulesetRule.Update,
                  RulesetRule.NonFastForward,
              ),
          ),
      )
  }

  fun makeDevRulesetUpdate(): GitHubAction.RepositorySetupAction.UpdateRuleset {
      return GitHubAction.RepositorySetupAction.UpdateRuleset(
          id = 7L,
          ruleset = Ruleset(
              name = "standards/dev",
              target = "branch",
              include = listOf(element = "refs/heads/dev"),
              isActive = true,
              bypassCount = 0,
              rules = listOf(RulesetRule.Deletion),
          ),
          differing = listOf("enforcement", "pull_request"),
      )
  }

  fun makeDevProtectionDelete(): GitHubAction.RepositorySetupAction.DeleteBranchProtection {
      return GitHubAction.RepositorySetupAction.DeleteBranchProtection(branch = "dev")
  }
  ```

  `GitHubActionSpec.kt` — в три набора `withGivens` дописать случаи после `makeSquashWikiSettingsUpdate()`:
  ```kotlin
  // «строка вместо выполнения»
          case(arg1 = makeTagsRulesetCreate(), arg2 = RULESET_ACTION_CREATE_DESCRIPTION),
          case(arg1 = makeDevRulesetUpdate(), arg2 = RULESET_ACTION_UPDATE_DESCRIPTION),
          case(arg1 = makeDevProtectionDelete(), arg2 = PROTECTION_ACTION_DELETE_DESCRIPTION),
  // «строка после выполнения»
          case(arg1 = makeTagsRulesetCreate(), arg2 = RULESET_ACTION_CREATE_REPORT),
          case(arg1 = makeDevRulesetUpdate(), arg2 = RULESET_ACTION_UPDATE_REPORT),
          case(arg1 = makeDevProtectionDelete(), arg2 = PROTECTION_ACTION_DELETE_REPORT),
  // «удаляющее»
          case(arg1 = makeTagsRulesetCreate(), arg2 = false),
          case(arg1 = makeDevRulesetUpdate(), arg2 = false),
          case(arg1 = makeDevProtectionDelete(), arg2 = true),
  ```

  `RepositorySetupActionHandlerSpecData.kt` — импорты `io.github.nakulov.standards.action.Ruleset`, `io.github.nakulov.standards.action.RulesetRule`; дописать в конец:
  ```kotlin
  const val RULESET_WRITE_RESPONSE = "{\"id\":7}"
  const val TAGS_RULESET_BODY = "{\"name\":\"standards/tags\",\"target\":\"tag\",\"enforcement\":\"active\"," +
      "\"bypass_actors\":[],\"conditions\":{\"ref_name\":{\"include\":[\"refs/tags/v*\"],\"exclude\":[]}}," +
      "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"update\"},{\"type\":\"non_fast_forward\"}]}"
  const val DEV_RULESET_BODY = "{\"name\":\"standards/dev\",\"target\":\"branch\",\"enforcement\":\"disabled\"," +
      "\"bypass_actors\":[],\"conditions\":{\"ref_name\":{\"include\":[\"refs/heads/dev\"],\"exclude\":[]}}," +
      "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"non_fast_forward\"},{\"type\":\"pull_request\",\"parameters\":{" +
      "\"required_approving_review_count\":0,\"dismiss_stale_reviews_on_push\":false," +
      "\"require_code_owner_review\":false,\"require_last_push_approval\":false," +
      "\"required_review_thread_resolution\":true,\"allowed_merge_methods\":[\"squash\"]}}," +
      "{\"type\":\"required_status_checks\",\"parameters\":{\"strict_required_status_checks_policy\":true," +
      "\"required_status_checks\":[{\"context\":\"check\"}]}}]}"

  fun makeTagsRulesetCreate(): RepositorySetupAction.CreateRuleset {
      return RepositorySetupAction.CreateRuleset(
          ruleset = Ruleset(
              name = "standards/tags",
              target = "tag",
              include = listOf(element = "refs/tags/v*"),
              isActive = true,
              bypassCount = 0,
              rules = listOf(
                  RulesetRule.Deletion,
                  RulesetRule.Update,
                  RulesetRule.NonFastForward,
              ),
          ),
      )
  }

  // isActive = false — в теле disabled: обработчик пишет то, что в действии, а не эталон.
  fun makeDevRulesetUpdate(): RepositorySetupAction.UpdateRuleset {
      return RepositorySetupAction.UpdateRuleset(
          id = 7L,
          ruleset = Ruleset(
              name = "standards/dev",
              target = "branch",
              include = listOf(element = "refs/heads/dev"),
              isActive = false,
              bypassCount = 0,
              rules = listOf(
                  RulesetRule.Deletion,
                  RulesetRule.NonFastForward,
                  RulesetRule.PullRequest(
                      requiredApprovals = 0,
                      shouldDismissStaleReviews = false,
                      isCodeOwnerReviewRequired = false,
                      isLastPushApprovalRequired = false,
                      isThreadResolutionRequired = true,
                      mergeMethods = listOf(element = "squash"),
                  ),
                  RulesetRule.RequiredChecks(
                      isStrict = true,
                      contexts = listOf(element = "check"),
                  ),
              ),
          ),
          differing = listOf(element = "pull_request"),
      )
  }

  fun makeDevProtectionDelete(): RepositorySetupAction.DeleteBranchProtection {
      return RepositorySetupAction.DeleteBranchProtection(branch = "dev")
  }

  fun makeRulesetCreateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "POST",
          "repos/{owner}/{repo}/rulesets",
          "--input",
          "-",
      )
  }

  fun makeDevRulesetUpdateArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "PUT",
          "repos/{owner}/{repo}/rulesets/7",
          "--input",
          "-",
      )
  }

  fun makeDevProtectionDeleteArgs(): List<String> {
      return listOf(
          "api",
          "--method",
          "DELETE",
          "repos/{owner}/{repo}/branches/dev/protection",
      )
  }
  ```

  `RepositorySetupActionHandlerSpec.kt` — дописать после случая настроек:
  ```kotlin
      given(name = "создать ruleset: тело в stdin") {
          every { gitHub.write(makeRulesetCreateArgs(), input = TAGS_RULESET_BODY) } returns RULESET_WRITE_RESPONSE
          `when` {
              handler.perform(makeTagsRulesetCreate())
              then {
                  verifySequence { gitHub.write(makeRulesetCreateArgs(), input = TAGS_RULESET_BODY) }
              }
          }
      }

      given(name = "перезаписать ruleset: параметры правил, обязательная проверка, выключен") {
          every { gitHub.write(makeDevRulesetUpdateArgs(), input = DEV_RULESET_BODY) } returns RULESET_WRITE_RESPONSE
          `when` {
              handler.perform(makeDevRulesetUpdate())
              then {
                  verifySequence { gitHub.write(makeDevRulesetUpdateArgs(), input = DEV_RULESET_BODY) }
              }
          }
      }

      given(name = "снять классическую защиту dev") {
          every { gitHub.write(makeDevProtectionDeleteArgs()) } returns ""
          `when` {
              handler.perform(makeDevProtectionDelete())
              then {
                  verifySequence { gitHub.write(makeDevProtectionDeleteArgs()) }
              }
          }
      }
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` — падает: `Unresolved reference: Ruleset`
- [x] 3. Минимальный код: модель, действия, ветки обработчика

  `Ruleset.kt`:
  ```kotlin
  package io.github.nakulov.standards.action

  /**
   * Ruleset GitHub в терминах стандарта: [include] — шаблоны ссылок, [isActive] — `enforcement: active`, [bypassCount] —
   * сколько участников обходят правила. Исключения ссылок стандарт не задаёт и не сверяет.
   */
  data class Ruleset(
      val name: String,
      val target: String,
      val include: List<String>,
      val isActive: Boolean,
      val bypassCount: Int,
      val rules: List<RulesetRule>,
  )
  ```

  `GitHubAction.kt` — внутри `RepositorySetupAction` после `UpdateRepositorySettings` (строка 106):
  ```kotlin

          /** Создать ruleset [ruleset] — его ещё нет в репозитории. */
          data class CreateRuleset(
              val ruleset: Ruleset,
          ) : RepositorySetupAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "нет ruleset ${ruleset.name}"
              }

              override fun report(): String {
                  return "создан ruleset ${ruleset.name}"
              }
          }

          /** Перезаписать ruleset [id] эталоном [ruleset]; [differing] — отличавшиеся поля и типы правил. */
          data class UpdateRuleset(
              val id: Long,
              val ruleset: Ruleset,
              val differing: List<String>,
          ) : RepositorySetupAction {

              override val isDestructive: Boolean = false

              override fun describe(): String {
                  return "ruleset ${ruleset.name} отличается: ${differing.joinToString(separator = ", ")}"
              }

              override fun report(): String {
                  return "ruleset ${ruleset.name} исправлен"
              }
          }

          /** Снять классическую защиту ветки [branch] — её заменяет ruleset; всегда удаляющее. */
          data class DeleteBranchProtection(
              val branch: String,
          ) : RepositorySetupAction {

              override val isDestructive: Boolean = true

              override fun describe(): String {
                  return "удалит классическую защиту $branch — её заменяет ruleset"
              }

              override fun report(): String {
                  return "классическая защита $branch удалена"
              }
          }
  ```

  `RepositorySetupActionHandler.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.action

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.Ruleset
  import io.github.nakulov.standards.action.RulesetRule
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
  import io.github.nakulov.standards.task.github.GitHubJson
  import io.github.nakulov.standards.task.github.RefNameConditionDto
  import io.github.nakulov.standards.task.github.RulesetConditionsDto
  import io.github.nakulov.standards.task.github.RulesetParametersDto
  import io.github.nakulov.standards.task.github.RulesetRequest
  import io.github.nakulov.standards.task.github.RulesetRuleDto
  import io.github.nakulov.standards.task.github.StatusCheckDto
  import jakarta.inject.Inject

  private const val BOOLEAN_FIELD = "-F"
  private const val STRING_FIELD = "-f"
  private const val METHOD = "--method"
  private const val RULESETS = "$REPOSITORY/rulesets"
  private const val ACTIVE = "active"
  private const val DISABLED = "disabled"

  /** Выполнение действий шагов `setup` над репозиторием GitHub. Новый тип [RepositorySetupAction] — ветка здесь. */
  class RepositorySetupActionHandler
  @Inject constructor(
      private val gitHub: GitHub,
  ) {

      fun perform(action: RepositorySetupAction) {
          when (action) {
              is RepositorySetupAction.UpdateRepositorySettings -> updateSettings(action)
              is RepositorySetupAction.CreateRuleset -> createRuleset(action)
              is RepositorySetupAction.UpdateRuleset -> updateRuleset(action)
              is RepositorySetupAction.DeleteBranchProtection -> deleteBranchProtection(action)
          }
      }

      private fun updateSettings(action: RepositorySetupAction.UpdateRepositorySettings) {
          val fields = action.changes
              .flatMap { change -> listOf(toFieldFlag(change.to), "${change.name}=${change.to}") }
          val patch = listOf(
              API,
              METHOD,
              "PATCH",
              REPOSITORY,
          )
          gitHub.write(patch + fields)
      }

      // -F передаёт true/false JSON-булевым, -f — строкой: булево поле GitHub строку "true" не принимает.
      private fun toFieldFlag(value: String): String {
          return if (value == "true" || value == "false") BOOLEAN_FIELD else STRING_FIELD
      }

      private fun createRuleset(action: RepositorySetupAction.CreateRuleset) {
          sendRuleset(
              method = "POST",
              path = RULESETS,
              ruleset = action.ruleset,
          )
      }

      private fun updateRuleset(action: RepositorySetupAction.UpdateRuleset) {
          sendRuleset(
              method = "PUT",
              path = "$RULESETS/${action.id}",
              ruleset = action.ruleset,
          )
      }

      private fun deleteBranchProtection(action: RepositorySetupAction.DeleteBranchProtection) {
          gitHub.write(
              listOf(
                  API,
                  METHOD,
                  "DELETE",
                  "$REPOSITORY/branches/${action.branch}/protection",
              ),
          )
      }

      // Тело — в stdin `gh` (`--input -`): временный файл остался бы на диске после `kill -9`.
      private fun sendRuleset(
          method: String,
          path: String,
          ruleset: Ruleset,
      ) {
          val body = GitHubJson.format
              .encodeToString(RulesetRequest.serializer(), toRequest(ruleset))
          val args = listOf(
              API,
              METHOD,
              method,
              path,
              "--input",
              "-",
          )
          gitHub.write(args, input = body)
      }

      // Обходов стандарт не допускает: пустой список снимает чужие.
      private fun toRequest(ruleset: Ruleset): RulesetRequest {
          return RulesetRequest(
              name = ruleset.name,
              target = ruleset.target,
              enforcement = if (ruleset.isActive) ACTIVE else DISABLED,
              bypassActors = emptyList(),
              conditions = RulesetConditionsDto(
                  refName = RefNameConditionDto(
                      include = ruleset.include,
                      exclude = emptyList(),
                  ),
              ),
              rules = ruleset.rules
                  .map { rule -> RulesetRuleDto(type = rule.type, parameters = toParameters(rule)) },
          )
      }

      // Параметры есть только у pull_request и required_status_checks; у остальных правил GitHub их не ждёт.
      private fun toParameters(rule: RulesetRule): RulesetParametersDto? {
          return when (rule) {
              is RulesetRule.PullRequest -> RulesetParametersDto(
                  requiredApprovals = rule.requiredApprovals,
                  shouldDismissStaleReviews = rule.shouldDismissStaleReviews,
                  isCodeOwnerReviewRequired = rule.isCodeOwnerReviewRequired,
                  isLastPushApprovalRequired = rule.isLastPushApprovalRequired,
                  isThreadResolutionRequired = rule.isThreadResolutionRequired,
                  mergeMethods = rule.mergeMethods,
              )

              is RulesetRule.RequiredChecks -> RulesetParametersDto(
                  isStrict = rule.isStrict,
                  statusChecks = rule.contexts
                      ?.map { context -> StatusCheckDto(context = context) },
              )

              RulesetRule.Deletion, RulesetRule.NonFastForward, RulesetRule.Update, is RulesetRule.Other -> null
          }
      }
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*GitHubActionSpec*'` и `./gradlew :adapters:test --tests '*RepositorySetupActionHandlerSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: три действия — строки отчёта, «удаляющее» только у `DeleteBranchProtection`; обработчик шлёт POST/PUT с телом в stdin и DELETE защиты
- [x] Крайние случаи обработаны: выключенный ruleset → `disabled` в теле; правило без параметров — без `parameters`
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 3: решение шага «защита»
**Объём:** `scripts/core/…/setup/` — факты, эталоны, `decideRulesets()`, спека; ≈ 4 файла

### Задача 4: факты ruleset'ов и `decideRulesets()`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/ExistingRuleset.kt` — ruleset репозитория с `id`
- Создать: `scripts/core/src/main/kotlin/io/github/nakulov/standards/setup/RulesetFacts.kt` — факты, эталоны, решение
- Создать: `scripts/core/src/test/kotlin/io/github/nakulov/standards/setup/RulesetFactsSpec.kt`, `RulesetFactsSpecData.kt`

- [x] 1. Падающий тест: решение по случаям — списки целиком, сообщения точным текстом

  `RulesetFactsSpecData.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.Ruleset
  import io.github.nakulov.standards.action.RulesetRule

  const val RULESETS_AREA = "защита"
  const val DEV_RULESET_ID = 1L
  const val LONG_RULESET_ID = 2L
  const val TAGS_RULESET_ID = 3L
  const val RULESETS_UNAVAILABLE = "приватный репозиторий на бесплатном плане — защиты веток и тегов нет"
  const val RULESETS_NO_CI = "обязательной проверки нет: CI не настроен"
  const val RULESETS_MISSING_RUN = "workflow есть, а прогона check на dev нет — обязательная проверка должна " +
      "называться check"
  const val RULESETS_FOREIGN = "ruleset вне стандарта: legacy"

  fun makeUnavailableRulesetsResult(): StepResult {
      return makeRulesetsResult(
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.UNAVAILABLE, text = RULESETS_UNAVAILABLE)),
      )
  }

  fun makeStandardRulesetsFacts(): RulesetFacts.Available {
      return makeCheckedFacts(
          rulesets = makeStandardExistingRulesets(),
          foreignNames = emptyList(),
          isDevProtected = false,
      )
  }

  fun makeOkRulesetsResult(): StepResult {
      return makeRulesetsResult(actions = emptyList(), messages = emptyList())
  }

  fun makeForeignRulesetFacts(): RulesetFacts.Available {
      return makeCheckedFacts(
          rulesets = makeStandardExistingRulesets(),
          foreignNames = listOf(element = "legacy"),
          isDevProtected = false,
      )
  }

  fun makeForeignRulesetResult(): StepResult {
      return makeRulesetsResult(
          actions = emptyList(),
          messages = listOf(StepMessage(kind = MessageKind.NOTE, text = RULESETS_FOREIGN)),
      )
  }

  fun makeProtectedWithoutDevFacts(): RulesetFacts.Available {
      return makeCheckedFacts(
          rulesets = listOf(
              ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
              ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
          ),
          foreignNames = emptyList(),
          isDevProtected = true,
      )
  }

  fun makeProtectedWithoutDevResult(): StepResult {
      return makeRulesetsResult(
          actions = listOf(
              RepositorySetupAction.CreateRuleset(ruleset = makeStandardDev()),
              RepositorySetupAction.DeleteBranchProtection(branch = "dev"),
          ),
          messages = emptyList(),
      )
  }

  fun makeNoRulesetsFacts(hasWorkflows: Boolean): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = emptyList(),
          foreignNames = emptyList(),
          hasCheckRun = false,
          hasWorkflows = hasWorkflows,
          isDevProtected = false,
      )
  }

  fun makeNoCiCreateResult(): StepResult {
      return makeRulesetsResult(
          actions = makeCreateWithoutChecks(),
          messages = listOf(StepMessage(kind = MessageKind.WAITING_CI, text = RULESETS_NO_CI)),
      )
  }

  fun makeMissingRunCreateResult(): StepResult {
      return makeRulesetsResult(
          actions = makeCreateWithoutChecks(),
          messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_MISSING_RUN)),
      )
  }

  fun makeDevDiffersFacts(dev: Ruleset): RulesetFacts.Available {
      return makeCheckedFacts(
          rulesets = listOf(
              ExistingRuleset(id = DEV_RULESET_ID, ruleset = dev),
              ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
              ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
          ),
          foreignNames = emptyList(),
          isDevProtected = false,
      )
  }

  fun makeDevUpdateResult(differing: List<String>): StepResult {
      return makeRulesetsResult(
          actions = listOf(
              RepositorySetupAction.UpdateRuleset(
                  id = DEV_RULESET_ID,
                  ruleset = makeStandardDev(),
                  differing = differing,
              ),
          ),
          messages = emptyList(),
      )
  }

  fun makeTagsDiffersFacts(tags: Ruleset): RulesetFacts.Available {
      return makeCheckedFacts(
          rulesets = listOf(
              ExistingRuleset(id = DEV_RULESET_ID, ruleset = makeStandardDev()),
              ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
              ExistingRuleset(id = TAGS_RULESET_ID, ruleset = tags),
          ),
          foreignNames = emptyList(),
          isDevProtected = false,
      )
  }

  fun makeTagsUpdateResult(differing: List<String>): StepResult {
      return makeRulesetsResult(
          actions = listOf(
              RepositorySetupAction.UpdateRuleset(
                  id = TAGS_RULESET_ID,
                  ruleset = makeStandardTags(),
                  differing = differing,
              ),
          ),
          messages = emptyList(),
      )
  }

  fun makeDevWithRules(rules: List<RulesetRule>): Ruleset {
      return makeBranchRuleset(
          name = "standards/dev",
          include = "refs/heads/dev",
          isActive = true,
          bypassCount = 0,
          rules = rules,
      )
  }

  fun makeTagsWithRules(rules: List<RulesetRule>): Ruleset {
      return makeTagRuleset(
          name = "standards/tags",
          include = "refs/tags/v*",
          rules = rules,
      )
  }

  fun makeDisabledDev(): Ruleset {
      return makeBranchRuleset(
          name = "standards/dev",
          include = "refs/heads/dev",
          isActive = false,
          bypassCount = 0,
          rules = makeStandardDevRules(),
      )
  }

  fun makeMainIncludeDev(): Ruleset {
      return makeBranchRuleset(
          name = "standards/dev",
          include = "refs/heads/main",
          isActive = true,
          bypassCount = 0,
          rules = makeStandardDevRules(),
      )
  }

  fun makeBypassedDev(): Ruleset {
      return makeBranchRuleset(
          name = "standards/dev",
          include = "refs/heads/dev",
          isActive = true,
          bypassCount = 1,
          rules = makeStandardDevRules(),
      )
  }

  fun makeTagTargetDev(): Ruleset {
      return makeTagRuleset(
          name = "standards/dev",
          include = "refs/heads/dev",
          rules = makeStandardDevRules(),
      )
  }

  fun makeOneApprovalDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          makePullRequest(requiredApprovals = 1, isThreadResolutionRequired = true),
          makeCheckRequiredChecks(),
      )
  }

  fun makeNoThreadResolutionDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          makePullRequest(requiredApprovals = 0, isThreadResolutionRequired = null),
          makeCheckRequiredChecks(),
      )
  }

  fun makeNoDeletionDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.NonFastForward,
          makeStandardPullRequest(),
          makeCheckRequiredChecks(),
      )
  }

  fun makeNoNonFastForwardDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          makeStandardPullRequest(),
          makeCheckRequiredChecks(),
      )
  }

  fun makeNoChecksDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          makeStandardPullRequest(),
      )
  }

  fun makeMergeQueueDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          makeStandardPullRequest(),
          makeCheckRequiredChecks(),
          RulesetRule.Other(type = "merge_queue"),
      )
  }

  fun makeNoUpdateTagsRules(): List<RulesetRule> {
      return listOf(RulesetRule.Deletion, RulesetRule.NonFastForward)
  }

  private fun makeStandardDev(): Ruleset {
      return makeDevWithRules(rules = makeStandardDevRules())
  }

  private fun makeStandardLong(): Ruleset {
      return makeLongWithRules(
          rules = listOf(
              RulesetRule.NonFastForward,
              makeStandardPullRequest(),
              makeCheckRequiredChecks(),
          ),
      )
  }

  private fun makeStandardTags(): Ruleset {
      return makeTagsWithRules(
          rules = listOf(
              RulesetRule.Deletion,
              RulesetRule.Update,
              RulesetRule.NonFastForward,
          ),
      )
  }

  private fun makeLongWithRules(rules: List<RulesetRule>): Ruleset {
      return makeBranchRuleset(
          name = "standards/long",
          include = "refs/heads/long/**",
          isActive = true,
          bypassCount = 0,
          rules = rules,
      )
  }

  private fun makeStandardExistingRulesets(): List<ExistingRuleset> {
      return listOf(
          ExistingRuleset(id = DEV_RULESET_ID, ruleset = makeStandardDev()),
          ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
          ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
      )
  }

  // Прогона check нет — в эталонах dev и long нет required_status_checks.
  private fun makeCreateWithoutChecks(): List<RepositorySetupAction> {
      return listOf(
          RepositorySetupAction.CreateRuleset(ruleset = makeDevWithRules(rules = makeNoChecksDevRules())),
          RepositorySetupAction.CreateRuleset(
              ruleset = makeLongWithRules(rules = listOf(RulesetRule.NonFastForward, makeStandardPullRequest())),
          ),
          RepositorySetupAction.CreateRuleset(ruleset = makeStandardTags()),
      )
  }

  private fun makeStandardDevRules(): List<RulesetRule> {
      return listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          makeStandardPullRequest(),
          makeCheckRequiredChecks(),
      )
  }

  private fun makeStandardPullRequest(): RulesetRule.PullRequest {
      return makePullRequest(requiredApprovals = 0, isThreadResolutionRequired = true)
  }

  private fun makePullRequest(requiredApprovals: Int, isThreadResolutionRequired: Boolean?): RulesetRule.PullRequest {
      return RulesetRule.PullRequest(
          requiredApprovals = requiredApprovals,
          shouldDismissStaleReviews = false,
          isCodeOwnerReviewRequired = false,
          isLastPushApprovalRequired = false,
          isThreadResolutionRequired = isThreadResolutionRequired,
          mergeMethods = listOf(element = "squash"),
      )
  }

  private fun makeCheckRequiredChecks(): RulesetRule.RequiredChecks {
      return RulesetRule.RequiredChecks(isStrict = true, contexts = listOf(element = "check"))
  }

  private fun makeCheckedFacts(
      rulesets: List<ExistingRuleset>,
      foreignNames: List<String>,
      isDevProtected: Boolean,
  ): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = rulesets,
          foreignNames = foreignNames,
          hasCheckRun = true,
          hasWorkflows = false,
          isDevProtected = isDevProtected,
      )
  }

  private fun makeBranchRuleset(
      name: String,
      include: String,
      isActive: Boolean,
      bypassCount: Int,
      rules: List<RulesetRule>,
  ): Ruleset {
      return Ruleset(
          name = name,
          target = "branch",
          include = listOf(include),
          isActive = isActive,
          bypassCount = bypassCount,
          rules = rules,
      )
  }

  private fun makeTagRuleset(
      name: String,
      include: String,
      rules: List<RulesetRule>,
  ): Ruleset {
      return Ruleset(
          name = name,
          target = "tag",
          include = listOf(include),
          isActive = true,
          bypassCount = 0,
          rules = rules,
      )
  }

  private fun makeRulesetsResult(actions: List<RepositorySetupAction>, messages: List<StepMessage>): StepResult {
      return StepResult(
          area = RULESETS_AREA,
          actions = actions,
          messages = messages,
      )
  }
  ```

  `RulesetFactsSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.kotestkit.TestOptions
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class RulesetFactsSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "защита: ${case.arg1}" },
          case(
              arg1 = "недоступно на плане",
              arg2 = RulesetFacts.Unavailable,
              arg3 = makeUnavailableRulesetsResult(),
          ),
          case(
              arg1 = "по стандарту, прогон check есть",
              arg2 = makeStandardRulesetsFacts(),
              arg3 = makeOkRulesetsResult(),
          ),
          case(
              arg1 = "чужой ruleset",
              arg2 = makeForeignRulesetFacts(),
              arg3 = makeForeignRulesetResult(),
          ),
          case(
              arg1 = "ruleset'ов нет, CI нет",
              arg2 = makeNoRulesetsFacts(hasWorkflows = false),
              arg3 = makeNoCiCreateResult(),
          ),
          case(
              arg1 = "ruleset'ов нет, workflow без прогона",
              arg2 = makeNoRulesetsFacts(hasWorkflows = true),
              arg3 = makeMissingRunCreateResult(),
          ),
          case(
              arg1 = "нет dev, классическая защита — снять последним",
              arg2 = makeProtectedWithoutDevFacts(),
              arg3 = makeProtectedWithoutDevResult(),
          ),
          case(
              arg1 = "dev: одно одобрение",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeOneApprovalDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "pull_request")),
          ),
          case(
              arg1 = "dev: параметра pull_request нет",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoThreadResolutionDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "pull_request")),
          ),
          case(
              arg1 = "dev: нет deletion",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoDeletionDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "deletion")),
          ),
          case(
              arg1 = "dev: нет non_fast_forward",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoNonFastForwardDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "non_fast_forward")),
          ),
          case(
              arg1 = "dev: нет required_status_checks при прогоне",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoChecksDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "required_status_checks")),
          ),
          case(
              arg1 = "dev: лишний тип правила",
              arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeMergeQueueDevRules())),
              arg3 = makeDevUpdateResult(differing = listOf(element = "merge_queue")),
          ),
          case(
              arg1 = "dev: выключен",
              arg2 = makeDevDiffersFacts(dev = makeDisabledDev()),
              arg3 = makeDevUpdateResult(differing = listOf(element = "enforcement")),
          ),
          case(
              arg1 = "dev: другая ветка",
              arg2 = makeDevDiffersFacts(dev = makeMainIncludeDev()),
              arg3 = makeDevUpdateResult(differing = listOf(element = "include")),
          ),
          case(
              arg1 = "dev: есть обход",
              arg2 = makeDevDiffersFacts(dev = makeBypassedDev()),
              arg3 = makeDevUpdateResult(differing = listOf(element = "bypass_actors")),
          ),
          case(
              arg1 = "dev: цель tag",
              arg2 = makeDevDiffersFacts(dev = makeTagTargetDev()),
              arg3 = makeDevUpdateResult(differing = listOf(element = "target")),
          ),
          case(
              arg1 = "tags: нет update",
              arg2 = makeTagsDiffersFacts(tags = makeTagsWithRules(rules = makeNoUpdateTagsRules())),
              arg3 = makeTagsUpdateResult(differing = listOf(element = "update")),
          ),
      ) { name, facts, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              facts.decideRulesets()
          }
      }

      shouldReturnTest(
          expected = setOf("standards/dev", "standards/long", "standards/tags"),
          options = TestOptions(name = "имена эталона для сборщика"),
      ) {
          RulesetFacts.STANDARD_NAMES
      }
  })
  ```
- [x] 2. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — падает: `Unresolved reference: RulesetFacts`
- [x] 3. Минимальный код

  `ExistingRuleset.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.Ruleset

  /** Ruleset, который уже есть в репозитории: [id] — для перезаписи. */
  data class ExistingRuleset(
      val id: Long,
      val ruleset: Ruleset,
  )
  ```

  `RulesetFacts.kt`:
  ```kotlin
  package io.github.nakulov.standards.setup

  import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
  import io.github.nakulov.standards.action.Ruleset
  import io.github.nakulov.standards.action.RulesetRule

  private const val AREA = "защита"
  private const val DEV = "standards/dev"
  private const val LONG = "standards/long"
  private const val TAGS = "standards/tags"
  private const val BRANCH = "branch"
  private const val UNAVAILABLE_TEXT = "приватный репозиторий на бесплатном плане — защиты веток и тегов нет"
  private const val NO_CI_TEXT = "обязательной проверки нет: CI не настроен"
  private const val MISSING_RUN_TEXT = "workflow есть, а прогона ${RulesetFacts.REQUIRED_CHECK} на " +
      "${InitialBranchFacts.DEV} нет — обязательная проверка должна называться ${RulesetFacts.REQUIRED_CHECK}"
  private val PULL_REQUEST = RulesetRule.PullRequest(
      requiredApprovals = 0,
      shouldDismissStaleReviews = false,
      isCodeOwnerReviewRequired = false,
      isLastPushApprovalRequired = false,
      isThreadResolutionRequired = true,
      mergeMethods = listOf(element = "squash"),
  )
  private val REQUIRED_CHECKS = RulesetRule.RequiredChecks(
      isStrict = true,
      contexts = listOf(RulesetFacts.REQUIRED_CHECK),
  )

  /**
   * Защита ruleset'ами: `dev`, long-ветки `long/…`, теги `v…`. Ruleset задаётся шаблоном имени и существует до
   * появления ветки; защита тегов есть только у ruleset'ов. [Unavailable] — приватный репозиторий на бесплатном плане.
   */
  sealed interface RulesetFacts {

      companion object {

          /** Имя обязательной проверки: её прогон на `dev` включает правило `required_status_checks` в эталоны. */
          const val REQUIRED_CHECK = "check"

          /** Имена ruleset'ов стандарта: подробности сборщик читает только для них. */
          val STANDARD_NAMES: Set<String> = setOf(DEV, LONG, TAGS)
      }

      data object Unavailable : RulesetFacts

      /**
       * [rulesets] — ruleset'ы стандарта, которые уже есть; [foreignNames] — имена прочих; [hasWorkflows] собирается,
       * только когда [hasCheckRun] ложно; [isDevProtected] — на `dev` классическая защита.
       */
      data class Available(
          val rulesets: List<ExistingRuleset>,
          val foreignNames: List<String>,
          val hasCheckRun: Boolean,
          val hasWorkflows: Boolean,
          val isDevProtected: Boolean,
      ) : RulesetFacts
  }

  /**
   * Ruleset'ы стандарта: нет — создать, отличаются — перезаписать эталоном; классическая защита `dev` снимается последним
   * действием, после ruleset'ов. Обязательная проверка входит в эталоны `dev` и `long`, только когда её прогон уже есть
   * на `dev`: без CI она повесила бы все PR.
   */
  fun RulesetFacts.decideRulesets(): StepResult {
      return when (this) {
          RulesetFacts.Unavailable -> StepResult(
              area = AREA,
              actions = emptyList(),
              messages = listOf(StepMessage(kind = MessageKind.UNAVAILABLE, text = UNAVAILABLE_TEXT)),
          )

          is RulesetFacts.Available -> decideAvailable()
      }
  }

  private fun RulesetFacts.Available.decideAvailable(): StepResult {
      val syncActions = createStandardRulesets(hasCheckRun)
          .mapNotNull { standard -> decideRuleset(standard) }
      val protectionActions = if (isDevProtected) {
          listOf(RepositorySetupAction.DeleteBranchProtection(branch = InitialBranchFacts.DEV))
      } else {
          emptyList()
      }
      val foreignMessages = foreignNames.map { name ->
          StepMessage(kind = MessageKind.NOTE, text = "ruleset вне стандарта: $name")
      }
      return StepResult(
          area = AREA,
          actions = syncActions + protectionActions,
          messages = listOfNotNull(decideRequiredCheck()) + foreignMessages,
      )
  }

  private fun RulesetFacts.Available.decideRuleset(standard: Ruleset): RepositorySetupAction? {
      val existing = rulesets.find { (_, ruleset) -> ruleset.name == standard.name }
          ?: return RepositorySetupAction.CreateRuleset(ruleset = standard)
      val differing = findDifferences(actual = existing.ruleset, standard = standard)
      return if (differing.isEmpty()) {
          null
      } else {
          RepositorySetupAction.UpdateRuleset(
              id = existing.id,
              ruleset = standard,
              differing = differing,
          )
      }
  }

  // Поля — именами API; правила — по типу целиком: другой параметр, нет правила или лишний тип — отличие.
  private fun findDifferences(actual: Ruleset, standard: Ruleset): List<String> {
      val isFieldSame = mapOf(
          "target" to (actual.target == standard.target),
          "include" to (actual.include == standard.include),
          "enforcement" to (actual.isActive == standard.isActive),
          "bypass_actors" to (actual.bypassCount == standard.bypassCount),
      )
      val actualRules = actual.rules
          .associateBy { rule -> rule.type }
      val standardRules = standard.rules
          .associateBy { rule -> rule.type }
      val differingFields = isFieldSame.filterValues { isSame -> !isSame }
          .keys
          .toList()
      val differingRules = (standardRules.keys + actualRules.keys)
          .filter { type -> actualRules[type] != standardRules[type] }
      return differingFields + differingRules
  }

  private fun RulesetFacts.Available.decideRequiredCheck(): StepMessage? {
      if (hasCheckRun) return null
      return if (hasWorkflows) {
          StepMessage(kind = MessageKind.DEVIATION, text = MISSING_RUN_TEXT)
      } else {
          StepMessage(kind = MessageKind.WAITING_CI, text = NO_CI_TEXT)
      }
  }

  private fun createStandardRulesets(hasCheckRun: Boolean): List<Ruleset> {
      val checks = if (hasCheckRun) listOf(REQUIRED_CHECKS) else emptyList()
      val devRules = listOf(
          RulesetRule.Deletion,
          RulesetRule.NonFastForward,
          PULL_REQUEST,
      )
      val tagsRules = listOf(
          RulesetRule.Deletion,
          RulesetRule.Update,
          RulesetRule.NonFastForward,
      )
      return listOf(
          createActiveRuleset(
              name = DEV,
              target = BRANCH,
              include = "refs/heads/${InitialBranchFacts.DEV}",
              rules = devRules + checks,
          ),
          createActiveRuleset(
              name = LONG,
              target = BRANCH,
              include = "refs/heads/long/**",
              rules = listOf(RulesetRule.NonFastForward, PULL_REQUEST) + checks,
          ),
          createActiveRuleset(
              name = TAGS,
              target = "tag",
              include = "refs/tags/v*",
              rules = tagsRules,
          ),
      )
  }

  // Ruleset стандарта действует всегда и обходов не допускает.
  private fun createActiveRuleset(
      name: String,
      target: String,
      include: String,
      rules: List<RulesetRule>,
  ): Ruleset {
      return Ruleset(
          name = name,
          target = target,
          include = listOf(include),
          isActive = true,
          bypassCount = 0,
          rules = rules,
      )
  }
  ```
- [x] 4. Запустить `./gradlew :core:test --tests '*RulesetFactsSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check` — `BUILD SUCCESSFUL` (покрытие `:core` — 100)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: каждое решение из «Технических деталей» — случай спеки
- [x] Крайние случаи обработаны: параметр `null`, лишний тип правила, `DeleteBranchProtection` последним, три случая прогона и workflow
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 4: слой `gh` читает ruleset'ы
**Объём:** DTO ответов, образцы, `GitHub.readPagesUnlessPlanLimited`; ≈ 9 файлов

### Задача 5: DTO числа элементов
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/TotalCountResponse.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/TotalCountResponseSpec.kt`
- Создать: `scripts/adapters/src/test/resources/dto/github/check_runs.json`

- [x] 1. Падающий тест: ответ `check-runs` → число прогонов

  `check_runs.json`:
  ```json
  {
    "total_count": 1,
    "check_runs": [
      {
        "id": 4,
        "name": "check",
        "status": "completed",
        "conclusion": "success"
      }
    ]
  }
  ```

  `TotalCountResponseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class TotalCountResponseSpec : BehaviorSpec({
      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/check_runs.json", expected = TotalCountResponse(totalCount = 1))
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*TotalCountResponseSpec*'` — падает: `Unresolved reference: TotalCountResponse`
- [x] 3. Минимальный код: `TotalCountResponse.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Ответ списка GitHub, где нужно только число элементов: прогоны проверки, workflow. */
  @Serializable
  data class TotalCountResponse(
      @SerialName("total_count")
      val totalCount: Int,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*TotalCountResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 6: DTO ruleset'а из ответа
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetResponse.kt`
- Создать: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/RulesetResponseSpec.kt`
- Создать: `scripts/adapters/src/test/resources/dto/github/ruleset.json`

- [x] 1. Падающий тест: ответ `rulesets/{id}` с лишними ключами → DTO

  `ruleset.json` — снят с репозитория, владелец заменён на `owner/repo`; правило `required_status_checks` — по документации GitHub:
  ```json
  {
    "id": 7,
    "name": "standards/dev",
    "target": "branch",
    "source_type": "Repository",
    "source": "owner/repo",
    "enforcement": "active",
    "conditions": {
      "ref_name": {
        "exclude": [],
        "include": ["refs/heads/dev"]
      }
    },
    "rules": [
      {"type": "deletion"},
      {"type": "non_fast_forward"},
      {
        "type": "pull_request",
        "parameters": {
          "required_approving_review_count": 0,
          "dismiss_stale_reviews_on_push": false,
          "required_reviewers": [],
          "require_code_owner_review": false,
          "require_last_push_approval": false,
          "required_review_thread_resolution": true,
          "require_extra_approval_for_unattributed_changes": true,
          "allowed_merge_methods": ["squash"]
        }
      },
      {
        "type": "required_status_checks",
        "parameters": {
          "strict_required_status_checks_policy": true,
          "do_not_enforce_on_create": false,
          "required_status_checks": [{"context": "check", "integration_id": 15368}]
        }
      }
    ],
    "bypass_actors": [],
    "current_user_can_bypass": "never"
  }
  ```

  `RulesetResponseSpec.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import io.github.nakulov.kotestkit.serialization.withJson
  import io.kotest.core.spec.style.BehaviorSpec

  class RulesetResponseSpec : BehaviorSpec({
      val response = RulesetResponse(
          id = 7,
          name = "standards/dev",
          target = "branch",
          enforcement = "active",
          conditions = RulesetConditionsDto(
              refName = RefNameConditionDto(
                  include = listOf(element = "refs/heads/dev"),
                  exclude = emptyList(),
              ),
          ),
          rules = listOf(
              RulesetRuleDto(type = "deletion"),
              RulesetRuleDto(type = "non_fast_forward"),
              RulesetRuleDto(
                  type = "pull_request",
                  parameters = RulesetParametersDto(
                      requiredApprovals = 0,
                      shouldDismissStaleReviews = false,
                      isCodeOwnerReviewRequired = false,
                      isLastPushApprovalRequired = false,
                      isThreadResolutionRequired = true,
                      mergeMethods = listOf(element = "squash"),
                  ),
              ),
              RulesetRuleDto(
                  type = "required_status_checks",
                  parameters = RulesetParametersDto(
                      isStrict = true,
                      statusChecks = listOf(StatusCheckDto(context = "check")),
                  ),
              ),
          ),
          bypassActors = emptyList(),
      )

      withJson(json = GitHubJson.format) {
          shouldDecodeTest(resource = "dto/github/ruleset.json", expected = response)
      }
  })
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RulesetResponseSpec*'` — падает: `Unresolved reference: RulesetResponse`
- [x] 3. Минимальный код: `RulesetResponse.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable
  import kotlinx.serialization.json.JsonObject

  /**
   * Ответ `gh api repos/{owner}/{repo}/rulesets/{id}`: ruleset целиком. Нет `bypass_actors` в ответе — обходов не видно,
   * как `length` пустого значения у старого шага.
   */
  @Serializable
  data class RulesetResponse(
      val id: Long,
      val name: String,
      val target: String,
      val enforcement: String,
      val conditions: RulesetConditionsDto,
      val rules: List<RulesetRuleDto>,
      @SerialName("bypass_actors")
      val bypassActors: List<JsonObject> = emptyList(),
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RulesetResponseSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 7: все страницы списка с 403 плана
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/GitHub.kt:95` — `readPagesUnlessPlanLimited(path): String?` после `readPages`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/github/GitHubSpec.kt`, `GitHubSpecData.kt`

- [x] 1. Падающий тест: все страницы, 403 плана → `null`, прочая ошибка — сбой

  `GitHubSpecData.kt` — константа рядом с `LABELS_PATH`, функция после `makePagesResult()`:
  ```kotlin
  const val RULESETS_PATH = "repos/owner/repo/rulesets"

  fun makeRulesetsPagesCommand(): List<String> {
      return listOf(
          "gh",
          "api",
          "--paginate",
          "--slurp",
          "repos/owner/repo/rulesets?per_page=100",
      )
  }
  ```

  `GitHubSpec.kt` — в конец спеки, после случаев `readUnlessPlanLimited`:
  ```kotlin
      withGivens(
          nameFn = { case -> "все страницы без 403 плана: ${case.arg1}" },
          case(arg1 = "есть", arg2 = makePagesResult(), arg3 = PAGES),
          case(arg1 = "403 плана", arg2 = makePlanLimited(), arg3 = null),
      ) { name, result, expected ->
          shouldReturnTest(expected, options = TestOptions(name)) {
              every { shell.run(command = makeRulesetsPagesCommand()) } returns result
              gitHub.readPagesUnlessPlanLimited(RULESETS_PATH)
          }
      }

      shouldThrowWithMessageTest<TaskError.Failure>(
          message = NOT_FOUND_MESSAGE,
          options = TestOptions(name = "все страницы без 403 плана: прочая ошибка"),
      ) {
          every { shell.run(command = makeRulesetsPagesCommand()) } returns makeNotFound()
          gitHub.readPagesUnlessPlanLimited(RULESETS_PATH)
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — падает: `Unresolved reference: readPagesUnlessPlanLimited`
- [x] 3. Минимальный код: `GitHub.kt` — после `readPages`:
  ```kotlin
      /**
       * Все страницы REST-списка [path], как [readPages], где «недоступно на плане» — ответ, а не сбой: 403 «Upgrade to
       * GitHub Pro» → `null`, прочие ошибки — как у [read]. Список ruleset'ов приватного репозитория на бесплатном плане.
       */
      fun readPagesUnlessPlanLimited(path: String): String? {
          return try {
              readPages(path)
          } catch (error: TaskError.Failure) {
              if (PLAN_LIMITED !in error.message.orEmpty()) throw error
              null
          }
      }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*GitHubSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :adapters:check` — `BUILD SUCCESSFUL` (`TooManyFunctions`: в `GitHub` 11 функций при допустимых 11)
- [x] 6. Коммит — тест и код вместе

### Приёмка
- [x] Что даёт этот PR — проверено: ответ ruleset'а и счётчики разбираются по DTO, список — всеми страницами
- [x] Крайние случаи обработаны: лишние ключи ответа пропускаются; 403 плана → `null`; прочая ошибка — сбой
- [x] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`

## PR 5: шаг «защита» на схеме ядра
**Объём:** порт, сборщик, `SetupModule`, удаление старого шага и строк бейзлайна; ≈ 9 файлов (удаления не считаются)

### Задача 8: факты ruleset'ов из `gh api`
- Изменить: `scripts/core/src/main/kotlin/io/github/nakulov/standards/fact/RepositorySetupFactSource.kt` — `getRulesets()`
- Создать: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/RulesetSummaryDto.kt` — своей спеки нет: разбор покрыт `RepositorySetupFactsSpec` (случай «две страницы»), PR 4 для пары «спека + образец» уже на 9 файлах
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFacts.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/RepositorySetupFactsSpec.kt`, `RepositorySetupFactsSpecData.kt`
- Изменить: `scripts/adapters/src/test/kotlin/io/github/nakulov/standards/task/fact/AdapterFactSourceSpec.kt`

- [x] 1. Падающий тест: случаи сборщика

  `RepositorySetupFactsSpecData.kt` — импорты `io.github.nakulov.standards.action.Ruleset`, `io.github.nakulov.standards.action.RulesetRule`, `io.github.nakulov.standards.setup.ExistingRuleset`, `io.github.nakulov.standards.setup.RulesetFacts`; дописать в конец:
  ```kotlin
  const val SETUP_FACTS_RULESETS_PATH = "repos/{owner}/{repo}/rulesets"
  const val SETUP_FACTS_RULESET_PAGES = "[[{\"id\":3,\"name\":\"standards/tags\"},{\"id\":9,\"name\":\"legacy\"}]," +
      "[{\"id\":1,\"name\":\"standards/dev\"}]]"
  const val SETUP_FACTS_DEV_PAGES = "[[{\"id\":1,\"name\":\"standards/dev\"}]]"
  const val SETUP_FACTS_EMPTY_PAGES = "[[]]"
  const val SETUP_FACTS_TAGS_RULESET = "{\"id\":3,\"name\":\"standards/tags\",\"target\":\"tag\"," +
      "\"enforcement\":\"active\",\"conditions\":{\"ref_name\":{\"exclude\":[],\"include\":[\"refs/tags/v*\"]}}," +
      "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"update\"},{\"type\":\"non_fast_forward\"}]}"
  const val SETUP_FACTS_DEV_RULESET = "{\"id\":1,\"name\":\"standards/dev\",\"target\":\"branch\"," +
      "\"enforcement\":\"evaluate\",\"conditions\":{\"ref_name\":{\"exclude\":[],\"include\":[\"refs/heads/dev\"]}}," +
      "\"rules\":[{\"type\":\"non_fast_forward\"},{\"type\":\"pull_request\",\"parameters\":{" +
      "\"required_approving_review_count\":0,\"dismiss_stale_reviews_on_push\":false," +
      "\"require_code_owner_review\":false,\"require_last_push_approval\":false," +
      "\"allowed_merge_methods\":[\"squash\"]}},{\"type\":\"required_status_checks\",\"parameters\":{" +
      "\"strict_required_status_checks_policy\":true,\"required_status_checks\":[{\"context\":\"check\"}]}}," +
      "{\"type\":\"merge_queue\",\"parameters\":{\"merge_method\":\"SQUASH\"}}]," +
      "\"bypass_actors\":[{\"actor_id\":5,\"actor_type\":\"RepositoryRole\"}]}"
  const val SETUP_FACTS_BROKEN_RULESET = "{\"id\":1,\"name\":\"standards/dev\"}"
  const val SETUP_FACTS_DEV_BRANCH = "{\"name\":\"dev\"}"
  const val SETUP_FACTS_ONE_RUN = "{\"total_count\":1}"
  const val SETUP_FACTS_ZERO_COUNT = "{\"total_count\":0}"
  const val SETUP_FACTS_TWO_WORKFLOWS = "{\"total_count\":2}"
  const val SETUP_FACTS_PROTECTION = "{\"url\":\"https://api.github.com/repos/owner/repo/branches/dev/protection\"}"

  fun makeTagsRulesetArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/rulesets/3")
  }

  fun makeDevRulesetArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/rulesets/1")
  }

  fun makeCheckRunsArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/commits/dev/check-runs?check_name=check")
  }

  fun makeWorkflowsArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/actions/workflows")
  }

  fun makeDevProtectionArgs(): List<String> {
      return listOf("api", "repos/{owner}/{repo}/branches/dev/protection")
  }

  // tags: ключа bypass_actors нет → обходов 0. dev: enforcement evaluate → выключен, параметра thread resolution нет →
  // null, merge_queue → Other, один обход.
  fun makeTagsAndDevRulesetFacts(): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = listOf(
              ExistingRuleset(id = 3L, ruleset = makeStandardTagsRuleset()),
              ExistingRuleset(id = 1L, ruleset = makeEvaluatedDevRuleset()),
          ),
          foreignNames = listOf(element = "legacy"),
          hasCheckRun = true,
          hasWorkflows = false,
          isDevProtected = false,
      )
  }

  fun makeNoDevRulesetFacts(): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = emptyList(),
          foreignNames = emptyList(),
          hasCheckRun = false,
          hasWorkflows = false,
          isDevProtected = false,
      )
  }

  fun makeProtectedNoRunRulesetFacts(): RulesetFacts.Available {
      return RulesetFacts.Available(
          rulesets = emptyList(),
          foreignNames = emptyList(),
          hasCheckRun = false,
          hasWorkflows = true,
          isDevProtected = true,
      )
  }

  private fun makeStandardTagsRuleset(): Ruleset {
      return Ruleset(
          name = "standards/tags",
          target = "tag",
          include = listOf(element = "refs/tags/v*"),
          isActive = true,
          bypassCount = 0,
          rules = listOf(
              RulesetRule.Deletion,
              RulesetRule.Update,
              RulesetRule.NonFastForward,
          ),
      )
  }

  private fun makeEvaluatedDevRuleset(): Ruleset {
      return Ruleset(
          name = "standards/dev",
          target = "branch",
          include = listOf(element = "refs/heads/dev"),
          isActive = false,
          bypassCount = 1,
          rules = listOf(
              RulesetRule.NonFastForward,
              RulesetRule.PullRequest(
                  requiredApprovals = 0,
                  shouldDismissStaleReviews = false,
                  isCodeOwnerReviewRequired = false,
                  isLastPushApprovalRequired = false,
                  mergeMethods = listOf(element = "squash"),
              ),
              RulesetRule.RequiredChecks(
                  isStrict = true,
                  contexts = listOf(element = "check"),
              ),
              RulesetRule.Other(type = "merge_queue"),
          ),
      )
  }
  ```

  `RepositorySetupFactsSpec.kt` — импорт `io.github.nakulov.standards.setup.RulesetFacts`; дописать в конец спеки (`makeDevBranchArgs()` — уже есть, `RepositoryBranchFactsSpecData.kt:27`):
  ```kotlin
      shouldReturnTest(
          expected = RulesetFacts.Unavailable,
          options = TestOptions(name = "ruleset'ы: 403 плана — других запросов нет"),
      ) {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns null
          facts.getRulesets()
      }

      given(name = "ruleset'ы: две страницы, чужой без подробностей, прогон check есть — без workflow") {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_RULESET_PAGES
          every { gitHub.read(makeTagsRulesetArgs()) } returns SETUP_FACTS_TAGS_RULESET
          every { gitHub.read(makeDevRulesetArgs()) } returns SETUP_FACTS_DEV_RULESET
          every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
          every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ONE_RUN
          every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
          shouldReturnTest(makeTagsAndDevRulesetFacts()) {
              facts.getRulesets()
          }
      }

      given(name = "ruleset'ов нет, ветки dev нет — без check-runs") {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
          every { gitHub.findOrNull(makeDevBranchArgs()) } returns null
          every { gitHub.read(makeWorkflowsArgs()) } returns SETUP_FACTS_ZERO_COUNT
          every { gitHub.findOrNull(makeDevProtectionArgs()) } returns null
          shouldReturnTest(makeNoDevRulesetFacts()) {
              facts.getRulesets()
          }
      }

      given(name = "прогона check нет, workflow есть, классическая защита dev есть") {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_EMPTY_PAGES
          every { gitHub.findOrNull(makeDevBranchArgs()) } returns SETUP_FACTS_DEV_BRANCH
          every { gitHub.read(makeCheckRunsArgs()) } returns SETUP_FACTS_ZERO_COUNT
          every { gitHub.read(makeWorkflowsArgs()) } returns SETUP_FACTS_TWO_WORKFLOWS
          every { gitHub.findOrNull(makeDevProtectionArgs()) } returns SETUP_FACTS_PROTECTION
          shouldReturnTest(makeProtectedNoRunRulesetFacts()) {
              facts.getRulesets()
          }
      }

      given(name = "ruleset не по DTO") {
          every { gitHub.readPagesUnlessPlanLimited(SETUP_FACTS_RULESETS_PATH) } returns SETUP_FACTS_DEV_PAGES
          every { gitHub.read(makeDevRulesetArgs()) } returns SETUP_FACTS_BROKEN_RULESET
          shouldThrowExactlyTest<TaskError.Failure> {
              facts.getRulesets()
          }
      }
  ```
  Мок `gitHub` без заглушки на вызов падает — лишний запрос (подробности чужого, `check-runs` без `dev`, `workflows` при прогоне, что-либо после 403) роняет случай.

  `AdapterFactSourceSpec.kt` — в блок `mockk<RepositorySetupFacts>` строку `every { getRulesets() } returns makeNoDevRulesetFacts()`; в конец спеки:
  ```kotlin
      shouldReturnTest(expected = makeNoDevRulesetFacts()) {
          source.getRulesets()
      }
  ```
- [x] 2. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` — падает: `Unresolved reference: getRulesets`
- [x] 3. Минимальный код

  `RepositorySetupFactSource.kt` — импорт `io.github.nakulov.standards.setup.RulesetFacts`; в интерфейс:
  ```kotlin

      /**
       * Ruleset'ы и классическая защита `dev`;
       * приватный репозиторий на бесплатном плане — [RulesetFacts.Unavailable].
       */
      fun getRulesets(): RulesetFacts
  ```

  `RulesetSummaryDto.kt`:
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.Serializable

  /** Элемент списка `gh api repos/{owner}/{repo}/rulesets`: подробности ruleset'а — отдельным запросом по [id]. */
  @Serializable
  data class RulesetSummaryDto(
      val id: Long,
      val name: String,
  )
  ```

  `RepositorySetupFacts.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.fact

  import io.github.nakulov.standards.action.Ruleset
  import io.github.nakulov.standards.action.RulesetRule
  import io.github.nakulov.standards.fact.RepositorySetupFactSource
  import io.github.nakulov.standards.setup.ExistingRuleset
  import io.github.nakulov.standards.setup.InitialBranchFacts
  import io.github.nakulov.standards.setup.RepositorySettingsFacts
  import io.github.nakulov.standards.setup.RulesetFacts
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.github.GitHub.Companion.API
  import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
  import io.github.nakulov.standards.task.github.GitHubJson
  import io.github.nakulov.standards.task.github.RepositorySettingsResponse
  import io.github.nakulov.standards.task.github.RulesetResponse
  import io.github.nakulov.standards.task.github.RulesetRuleDto
  import io.github.nakulov.standards.task.github.RulesetSummaryDto
  import io.github.nakulov.standards.task.github.TotalCountResponse
  import jakarta.inject.Inject
  import kotlinx.serialization.builtins.ListSerializer

  private const val RULESETS = "$REPOSITORY/rulesets"
  private const val DEV_BRANCH = "$REPOSITORY/branches/${InitialBranchFacts.DEV}"
  private const val CHECK_RUNS = "$REPOSITORY/commits/${InitialBranchFacts.DEV}/check-runs?check_name=" +
      RulesetFacts.REQUIRED_CHECK
  private const val WORKFLOWS = "$REPOSITORY/actions/workflows"
  private const val ACTIVE = "active"
  private val SUMMARY_PAGES = ListSerializer(ListSerializer(RulesetSummaryDto.serializer()))

  /**
   * Факты шагов `setup` над репозиторием GitHub: `gh api` с разбором по DTO. Ошибки `gh` и ответ не по DTO идут дальше
   * без обёртки, как в [RepositoryBranchFacts].
   */
  class RepositorySetupFacts
  @Inject constructor(
      private val gitHub: GitHub,
  ) : RepositorySetupFactSource {

      override fun getRepositorySettings(): RepositorySettingsFacts {
          val response = GitHubJson.decode(RepositorySettingsResponse.serializer(), gitHub.read(listOf(API, REPOSITORY)))
          return RepositorySettingsFacts(
              canSquashMerge = response.canSquashMerge,
              canMergeCommit = response.canMergeCommit,
              canRebaseMerge = response.canRebaseMerge,
              squashMergeCommitTitle = response.squashMergeCommitTitle,
              squashMergeCommitMessage = response.squashMergeCommitMessage,
              shouldDeleteBranchOnMerge = response.shouldDeleteBranchOnMerge,
              canUpdateBranch = response.canUpdateBranch,
              canAutoMerge = response.canAutoMerge,
              hasIssues = response.hasIssues,
              hasProjects = response.hasProjects,
              hasWiki = response.hasWiki,
              hasDiscussions = response.hasDiscussions,
          )
      }

      override fun getRulesets(): RulesetFacts {
          val pages = gitHub.readPagesUnlessPlanLimited(RULESETS) ?: return RulesetFacts.Unavailable
          val (standard, foreign) = GitHubJson.decode(SUMMARY_PAGES, pages)
              .flatten()
              .partition { summary -> summary.name in RulesetFacts.STANDARD_NAMES }
          val rulesets = standard.map { summary -> readRuleset(summary.id) }
          val hasCheckRun = hasDevCheckRun()
          val hasWorkflows = !hasCheckRun && countTotal(WORKFLOWS) > 0
          val protection = gitHub.findOrNull(listOf(API, "$DEV_BRANCH/protection"))
          return RulesetFacts.Available(
              rulesets = rulesets,
              foreignNames = foreign.map { summary -> summary.name },
              hasCheckRun = hasCheckRun,
              hasWorkflows = hasWorkflows,
              isDevProtected = protection != null,
          )
      }

      // Любой enforcement, кроме active (evaluate, disabled), — ruleset не действует.
      private fun readRuleset(id: Long): ExistingRuleset {
          val response = GitHubJson.decode(RulesetResponse.serializer(), gitHub.read(listOf(API, "$RULESETS/$id")))
          return ExistingRuleset(
              id = response.id,
              ruleset = Ruleset(
                  name = response.name,
                  target = response.target,
                  include = response.conditions
                      .refName
                      .include,
                  isActive = response.enforcement == ACTIVE,
                  bypassCount = response.bypassActors
                      .size,
                  rules = response.rules
                      .map { rule -> toRule(rule) },
              ),
          )
      }

      // Тип, которого стандарт не знает, — Other: он отличается от эталона, и ruleset перезаписывается.
      private fun toRule(rule: RulesetRuleDto): RulesetRule {
          val parameters = rule.parameters
          return when (rule.type) {
              RulesetRule.DELETION -> RulesetRule.Deletion

              RulesetRule.NON_FAST_FORWARD -> RulesetRule.NonFastForward

              RulesetRule.UPDATE -> RulesetRule.Update

              RulesetRule.PULL_REQUEST -> RulesetRule.PullRequest(
                  requiredApprovals = parameters?.requiredApprovals,
                  shouldDismissStaleReviews = parameters?.shouldDismissStaleReviews,
                  isCodeOwnerReviewRequired = parameters?.isCodeOwnerReviewRequired,
                  isLastPushApprovalRequired = parameters?.isLastPushApprovalRequired,
                  isThreadResolutionRequired = parameters?.isThreadResolutionRequired,
                  mergeMethods = parameters?.mergeMethods,
              )

              RulesetRule.REQUIRED_STATUS_CHECKS -> RulesetRule.RequiredChecks(
                  isStrict = parameters?.isStrict,
                  contexts = parameters?.statusChecks
                      ?.map { check -> check.context },
              )

              else -> RulesetRule.Other(type = rule.type)
          }
      }

      // Нет ветки dev — прогонов нет: check-runs по несуществующей ветке GitHub отвечает 422.
      private fun hasDevCheckRun(): Boolean {
          if (gitHub.findOrNull(listOf(API, DEV_BRANCH)) == null) return false
          return countTotal(CHECK_RUNS) > 0
      }

      private fun countTotal(path: String): Int {
          return GitHubJson.decode(TotalCountResponse.serializer(), gitHub.read(listOf(API, path)))
              .totalCount
      }
  }
  ```
- [x] 4. Запустить `./gradlew :adapters:test --tests '*RepositorySetupFactsSpec*'` и `./gradlew :adapters:test --tests '*AdapterFactSourceSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Запустить `./gradlew :core:check :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — тест и код вместе

### Задача 9: шаг ядра вместо старого `Rulesets`
Тест: не применим — в `SetupModule` нет логики, только список шагов; поведение шага проверено задачами 4 и 8, сборка графа — `./gradlew build`.

- Изменить: `scripts/app/src/main/kotlin/io/github/nakulov/standards/task/graph/SetupModule.kt` — `createRulesetsEntry()` на месте `Legacy(Rulesets…)`; все `create…Entry` — приватные функции файла
- Изменить: `scripts/detekt-baseline-main.xml`, `scripts/detekt-baseline-test.xml` — строки `Rulesets`
- Удалить: `scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt`, `scripts/src/test/kotlin/io/github/nakulov/standards/setup/RulesetsSpec.kt`, `RulesetsSpecData.kt`

- [ ] 1. `SetupModule.kt` — целиком:
  ```kotlin
  package io.github.nakulov.standards.task.graph

  import dagger.Module
  import dagger.Provides
  import io.github.nakulov.standards.action.ActionExecutor
  import io.github.nakulov.standards.fact.FactSource
  import io.github.nakulov.standards.setup.BoardSetup
  import io.github.nakulov.standards.setup.Labels
  import io.github.nakulov.standards.setup.decideGitignoreBlock
  import io.github.nakulov.standards.setup.decideInitialBranch
  import io.github.nakulov.standards.setup.decidePluginSettings
  import io.github.nakulov.standards.setup.decidePythonConfig
  import io.github.nakulov.standards.setup.decideRepositorySettings
  import io.github.nakulov.standards.setup.decideRulesets
  import io.github.nakulov.standards.setup.decideStandardFiles
  import io.github.nakulov.standards.setup.decideTaskLink
  import io.github.nakulov.standards.task.cli.Console
  import io.github.nakulov.standards.task.cli.Launch
  import io.github.nakulov.standards.task.fact.TaskProgram
  import io.github.nakulov.standards.task.github.GitHub
  import io.github.nakulov.standards.task.install.TaskInstallation
  import io.github.nakulov.standards.task.setup.SetupEntry
  import io.github.nakulov.standards.task.setup.SetupRunner
  import io.github.nakulov.standards.task.setup.SetupStep
  import java.nio.file.Path
  import kotlin.io.path.readText

  private const val LABELS = "templates/github/labels.yml"
  private const val BOARD = "templates/github/board.yml"
  private const val PROGRAM = "bin/task"

  /**
   * Исполнитель `setup` и шаги стандарта в рабочем графе: шаблоны — от папки установки, репозиторий — папка `-C`.
   * Порядок списка — порядок шагов.
   * Перевод шага на схему ядра — замена `Legacy(…)` на вызов `create…Entry()` на том же месте. `create…Entry()` —
   * функции файла, не объекта: объект не перерастает порог `TooManyFunctions`.
   */
  @Module
  object SetupModule {

      @Provides
      fun provideSetupRunner(
          facts: FactSource,
          entries: List<@JvmSuppressWildcards SetupEntry>,
          executor: ActionExecutor,
          console: Console,
      ): SetupRunner {
          return SetupRunner(
              facts = facts,
              entries = entries,
              executor = executor,
              console = console,
          )
      }

      @Provides
      fun provideEntries(gitHub: GitHub, launch: Launch): List<@JvmSuppressWildcards SetupEntry> {
          val scratch = launch.getScratchDirectory()
              .toFile()
          val labels = Labels.parse(text = readTemplate(launch, path = LABELS), file = LABELS)
          val board = BoardSetup.parse(text = readTemplate(launch, path = BOARD), file = BOARD)
          return listOf(
              createStandardFilesEntry(),
              createPythonConfigEntry(),
              createGitignoreEntry(),
              createPluginSettingsEntry(),
              createInitialBranchEntry(),
              createRepositorySettingsEntry(),
              createRulesetsEntry(),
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

      @Provides
      @TaskProgram
      fun provideTaskProgram(launch: Launch): Path {
          return launch.home
              .resolve(TaskInstallation.DIRECTORY)
              .resolve(PROGRAM)
      }

      private fun readTemplate(launch: Launch, path: String): String {
          return launch.pluginRoot
              .resolve(path)
              .readText()
      }
  }

  private fun createStandardFilesEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getStandardFiles()
                  .decideStandardFiles()
          },
      )
  }

  private fun createPythonConfigEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getPythonConfig()
                  .decidePythonConfig()
          },
      )
  }

  private fun createGitignoreEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getGitignore()
                  .decideGitignoreBlock()
          },
      )
  }

  private fun createPluginSettingsEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getPluginSettings()
                  .decidePluginSettings()
          },
      )
  }

  private fun createInitialBranchEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getInitialBranch()
                  .decideInitialBranch()
          },
      )
  }

  private fun createRepositorySettingsEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getRepositorySettings()
                  .decideRepositorySettings()
          },
      )
  }

  private fun createRulesetsEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getRulesets()
                  .decideRulesets()
          },
      )
  }

  private fun createTaskLinkEntry(): SetupEntry {
      return SetupEntry.Core(
          step = SetupStep { facts ->
              facts.getTaskLink()
                  .decideTaskLink()
          },
      )
  }
  ```
- [ ] 2. Удалить старый шаг: `git rm scripts/src/main/kotlin/io/github/nakulov/standards/setup/Rulesets.kt scripts/src/test/kotlin/io/github/nakulov/standards/setup/RulesetsSpec.kt scripts/src/test/kotlin/io/github/nakulov/standards/setup/RulesetsSpecData.kt` — `rm '…Rulesets.kt'` на каждый файл
- [ ] 3. Бейзлайны — удалить строки с `Rulesets` (Edit, по строке):
  - `scripts/detekt-baseline-main.xml`: `BlankLineBetweenWhenConditions:Rulesets.kt:…`, `FunctionSignature:Rulesets.kt:Rulesets$private fun countOrZero: Int`, `NamedLiteralArgument:Rulesets.kt:Rulesets$"ruleset-…`, `NamedLiteralArgument:Rulesets.kt:Rulesets.Ruleset$"$RULE$type"`, `ReturnCount:Rulesets.kt:Rulesets$private fun sync: Finding`
  - `scripts/detekt-baseline-test.xml`: три `FunctionOnlyReturningConstant:RulesetsSpecData.kt:…`, четыре `NamedLiteralArgument:RulesetsSpec…`, четыре `StubsInMockBlock:RulesetsSpec.kt:…`
  - проверка: `git grep -n "Rulesets" -- scripts/detekt-baseline-main.xml scripts/detekt-baseline-test.xml` — пусто
- [ ] 4. Запустить `git grep -n "setup.Rulesets\|Rulesets(" -- scripts` — пусто
- [ ] 5. Запустить `./gradlew build` — `BUILD SUCCESSFUL` (`:app:check` — `TooManyFunctions`: в объекте 4 функции, в файле 8)
- [ ] 6. Коммит — `SetupModule`, удаления и бейзлайны вместе

### Приёмка
- [ ] Что даёт этот PR — проверено: `setup` идёт шагом ядра, старый шаг удалён
- [ ] Крайние случаи обработаны: 403 плана — без других запросов; нет `dev` — без check-runs; прогон есть — без workflow; ответ не по DTO — `Failure`
- [ ] Полный набор тестов зелёный: `./gradlew build` — `BUILD SUCCESSFUL`
- [ ] Последний блок: критерии цели из «Обзора» — по пунктам: спеки `decideRulesets`, обработчика, сборщика и DTO зелёные; старый шаг и его спеки удалены; `[ok] защита` и классическая защита — раздел «После завершения»

## Открыто
- Нет

## После завершения
- Ручная проверка — `task setup --check` из сборки ветки в настроенном репозитории, где на `dev` есть прогон `check`, а ruleset'ы `dev` и `long` — с `required_status_checks`: ожидается строка `[ok] защита`.
- Ручная проверка — `task setup --check` из сборки ветки в этом репозитории (workflow есть, прогона `check` на `dev` нет): ожидается строка `[отклонение] защита: workflow есть, а прогона check на dev нет — обязательная проверка должна называться check`, других строк «защита» нет.
- Ручная проверка — классическая защита `dev` в тестовом репозитории: `task setup` без `--confirm` → `[нужен --confirm] защита: удалит классическую защиту dev — её заменяет ruleset`, защита на месте; `task setup --confirm` → `[исправлено] защита: классическая защита dev удалена`, ruleset `standards/dev` действует (`gh api repos/{owner}/{repo}/rulesets` — есть).

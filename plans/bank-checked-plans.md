# План по банку знаний, ключи JSON закреплены @SerialName

**Цель:** план пишется и проверяется по банку знаний, а у каждого поля и константы `enum` класса с `@Serializable` стоит `@SerialName`.
**Архитектура:** `decompose` читает банк вне бюджета контекста и пишет код шагов по нему; `plan-reviewer` получает «Корень плагина», блок `rules:bank` и проверку «код шагов по банку». Новое правило KT-CLASS-11 в банке ловит своё правило detekt `RequiredSerialName`; модели `scripts/adapters` размечаются до включения правила.
**Стек:** Markdown скиллов и агентов; Kotlin, detekt API (`dev.detekt.api`), Kotlin PSI; Kotest + KotestKit; kotlinx.serialization.

---

## Ограничения
- Без `@Suppress` и без бейзлайна detekt: всё, что упадёт на `RequiredSerialName`, исправляется в этом плане — решение груминга 5/5, `docs/code-style/kotlin/README.md:48`, KT-DOC-7.
- `@SerialName("<ключ>")` повторяет текущее имя свойства буква в букву (`val sha` → `"sha"`): другой ключ молча меняет формат JSON. KT-KIT-10 ловит это только у моделей с образцом — ревью сверяет ключ с именем в каждом шаге PR 2.
- В текстах скилла и агента — без номеров задач (`(#N)`).
- Блоки-копии (`plan:*`, `rules:*`) правятся в источнике и копии вместе; совпадение проверяет `MarkersSpec`.
- Жёстких «не трогать» нет.

## Обзор
- Что реализуется:
  - `decompose` читает строки банка своей работы целиком, вне бюджета ~10 обращений; паттерны соседнего кода — для структуры и API, стиль, имена, тесты — по банку; расхождение образца с банком названо в плане;
  - `plan-reviewer` по «Корню плагина» читает банк и выдаёт «нарушено KT-…» в коде шагов;
  - правило KT-CLASS-11 и detekt `RequiredSerialName`: `@SerialName` у параметра основного конструктора, свойства тела с полем хранения и константы `enum` класса с `@Serializable`;
  - 8 моделей `scripts/adapters/.../task/github/` получают недостающие `@SerialName`.
- Какую проблему решает, что даёт: нарушение банка в коде плана больше не доходит до файлов незамеченным — план пишется по банку, а ревью плана ловит проскочившее до первого блока; переименование свойства модели не меняет ключ JSON молча.
- Как встраивается: правки текста скилла и агента; правило — в набор `standards` модуля `gradle-plugin/detekt-rules`, конфиг — `standards/detekt.yml`; `scripts` подхватывает правило через `includeBuild("gradle-plugin")` (`settings.gradle.kts:3`).
- Критерии цели:
  - `./gradlew :scripts:test --tests '*MarkersSpec*'` — зелёный: копии `rules:bank` (новая — в `plan-reviewer.md`) и `plan:decomposition` совпадают с источником;
  - `./gradlew -p gradle-plugin :detekt-rules:check` — зелёный, `RequiredSerialNameSpec` находит поле, свойство тела, свойство с `@Serializable(with = …)` и константу `enum` без `@SerialName`;
  - `./gradlew check` в корне — зелёный с включённым `RequiredSerialName`, бейзлайн не появился и не вырос;
  - ревью плана с `val` ожидаемого DTO в теле спеки — замечание «нарушено KT-TEST-2» со ссылкой на банк (ручная проверка, «После завершения»).

## Контекст
- Задействованные файлы:
  - `skills/decompose/SKILL.md:22` — бюджет контекста; `:99–106` — блок `plan:decomposition`; `:178–181` — входы агента ревью плана;
  - `agents/plan-reviewer.md` — назначение `:12–15`, принцип 2 `:22`, вход `:24–31`, копия `plan:decomposition` `:134–141`;
  - `rules/bank.md` — источник блока `rules:bank`;
  - `scripts/src/test/kotlin/io/github/nakulov/standards/task/MarkersSpecData.kt:11` — агенты с копией `rules:bank`;
  - `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/SpecDataContent.kt`, `StubsInMockBlock.kt` — образцы правил;
  - `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/FindLintLinesInFile.kt:9` — `Rule.findLintLinesInFile(code, filename): List<String>`;
  - `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:15–22` — список правил;
  - `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:10–19` — ожидаемые имена правил;
  - `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:81–97` — набор `standards`;
  - `docs/code-style/kotlin/classes.md` — последнее правило KT-CLASS-10 (`:251`);
  - `docs/testing/kotlin/kotest-kit.md:397`, `:489` — примеры `UserDto`, `PriceDto` без `@SerialName`.
- Паттерны:
  - вход агента «Корень плагина» — `agents/plan-executor.md:43`, `agents/standards-reviewer.md:29`; блок `rules:bank` после входа — `agents/standards-reviewer.md:40–45`;
  - спека правила detekt — `SpecDataContentSpec.kt`: `withGivens` + `shouldReturnTest` + `findLintLinesInFile`, код примеров — константы в `…SpecData.kt`. Образец `SpecDataContentSpec.kt:12–14` нарушает KT-FMT-11 (три аргумента `case` одной строкой) — пишем по банку, каждый аргумент с новой строки.
- Зависимости: новых нет.

## Структура файлов

Отвечает за сверку плана с банком (PR 1):
- Изменить: `skills/decompose/SKILL.md:22` — чтение банка вне бюджета
- Изменить: `skills/decompose/SKILL.md:103` — пункт паттернов блока `plan:decomposition`: структура и API — по паттернам, стиль, имена, тесты — по банку
- Изменить: `skills/decompose/SKILL.md:181` — четвёртый вход агента ревью: «Корень плагина»
- Изменить: `agents/plan-reviewer.md` — назначение, принцип 2, вход «Корень плагина», блок `rules:bank`, проверка 8 «Код шагов по банку», копия `plan:decomposition`
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/MarkersSpecData.kt:11` — `plan-reviewer` в агентах с копией `rules:bank`

Отвечает за ключи JSON моделей GitHub (PR 2):
- Изменить: `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/LabelDto.kt`, `RefNameConditionDto.kt`, `RefObjectDto.kt`, `RulesetResponse.kt`, `RulesetRequest.kt`, `RulesetRuleDto.kt`, `RulesetSummaryDto.kt`, `StatusCheckDto.kt` — `@SerialName` у каждого поля

Отвечает за правило `@SerialName` (PR 3):
- Изменить: `docs/code-style/kotlin/classes.md` — правило KT-CLASS-11
- Изменить: `docs/testing/kotlin/kotest-kit.md:397`, `:489` — примеры `UserDto`, `PriceDto` по KT-CLASS-11
- Создать: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/RequiredSerialName.kt` — находит поле и константу `enum` без `@SerialName`; вход: `RequiredSerialName(config: Config)`
- Создать: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/RequiredSerialNameSpec.kt`, `RequiredSerialNameSpecData.kt` — случаи с находкой и без
- Изменить: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:19` — регистрация правила
- Изменить: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:15` — имя правила в наборе
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:88` — правило включено

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подход и архитектура: из груминга — сверка с банком в обоих местах (`decompose` + `plan-reviewer`); `@SerialName` — правило в банке + своё правило detekt.
- Решения:
  - банк в `decompose` — вне бюджета, как воспроизведение бага: чтение BANK-строк целиком в ~10 обращений не помещается (груминг 2/5);
  - `plan-reviewer` получает «Корень плагина» путём, а не текстом банка — агент читает банк сам `Read`, как `plan-executor` и `standards-reviewer`;
  - замечание по банку — в «Важных»: план выполним, но исполнитель перенесёт нарушение в код;
  - `RequiredSerialName` — по аннотации `@Serializable`, не по суффиксу (груминг 4/5); исключения: свойство с `@Transient`, свойство без поля хранения и делегат (решение при плане, по ревью), класс с `@Serializable(with = …)`; свойство с `@Serializable(with = …)` аннотацию требует — сериализатор меняет значение, а не ключ (решение при плане);
  - модели размечаются в PR 2 до правила в PR 3: `includeBuild` включает правило в `scripts` сразу, иначе `check` упадёт;
  - примеры `kotest-kit.md` приводятся к KT-CLASS-11 в PR 3: банк не противоречит сам себе (решение при плане).
- Как вписывается в систему: правило — седьмое в наборе `standards`, конфиг — рядом с `OneClassPerFile` (правила основного кода, без `includes`).
- Обратная совместимость: не нужна — ключи JSON моделей не меняются: `@SerialName` повторяет имя свойства.
- Запасной: нет — подход груминга не зависит от неизвестных.
- Отклонено:
  - сверка только в `decompose` — ревью плана не даёт «нарушено KT-…», нарушение снова ловит только `standards-reviewer` после последнего блока;
  - сверка только в `plan-reviewer` — агент запускается лишь по выбору пользователя;
  - `@SerialName` только ревью — механическую проверку модель пропускает;
  - правило detekt на данные в теле спеки — KT-TEST-2/3/6 уже есть, сбой чинится чтением банка;
  - 4 PR (модели rulesets отдельно) — правка нужна 8 моделям, а не 14: 6 уже размечены полностью, один PR укладывается в лимит.

## Технические детали
- Структуры данных и изменения: `RequiredSerialName : Rule` — `visitClass(klass: KtClass)`; находки — `Finding(Entity.atName(declaration), message)`.
- Параметры и форматы: сообщение — `KT-CLASS-11. «<имя>»: без @SerialName — переименование меняет ключ JSON.`; строка теста — `<строка>:<столбец> <сообщение>` (`FindLintLinesInFile.kt:16`).
- Поток обработки:
  1. класс без `@Serializable` или с `@Serializable(…)` с аргументами — пропуск;
  2. `enum` — константы; иначе — параметры основного конструктора с `val`/`var` и свойства тела с полем хранения (не делегат, и `hasInitializer()` или нет `get()`);
  3. без `@Transient` и без `@SerialName` — находка.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: план пишется и проверяется по банку знаний
  - [x] Задача 1: `plan-reviewer` проверяет код шагов по банку
  - [x] Задача 2: `decompose` читает банк вне бюджета и пишет код шагов по нему
  - [x] Приёмка
- PR 2: ключи JSON моделей GitHub закреплены `@SerialName`
  - [x] Задача 3: `@SerialName` у каждого поля 8 моделей
  - [x] Приёмка
- PR 3: detekt требует `@SerialName` у полей сериализуемых классов
  - [x] Задача 4: правило KT-CLASS-11 в банке, примеры `kotest-kit.md` по нему
  - [x] Задача 5: правило detekt `RequiredSerialName`
  - [x] Задача 6: `RequiredSerialName` включено в набор `standards`
  - [x] Приёмка

**После завершения** (внешнее, без чекбоксов):
- ручная проверка `plan-reviewer` на плане с нарушением KT-TEST-2 — «После завершения» ниже.

## PR 1: план пишется и проверяется по банку знаний
**Объём:** `skills/decompose/SKILL.md`, `agents/plan-reviewer.md` — сверка с банком; `scripts/src/test/.../task/MarkersSpecData.kt` — новая копия `rules:bank`; ≈ 3 файла

### Задача 1: `plan-reviewer` проверяет код шагов по банку
- Изменить: `scripts/src/test/kotlin/io/github/nakulov/standards/task/MarkersSpecData.kt:11` — `plan-reviewer` в агентах с копией `rules:bank`
- Изменить: `scripts/detekt-baseline-test.xml` — удалить записи `RULE_COPIES` и `COPIES` (нарушения KT-TEST-5 исправлены в коде)
- Изменить: `agents/plan-reviewer.md` — назначение, принцип 2, вход, блок `rules:bank`, проверка 8
- Изменить: `skills/decompose/SKILL.md:181` — вход «Корень плагина» для агента ревью

- [x] 1. Падающий тест: копия `rules:bank` ожидается в `plan-reviewer.md`. `MarkersSpecData.kt:11`:
  было
  ```kotlin
      "bank" to listOf("plan-executor", "standards-reviewer"),
  ```
  стало
  ```kotlin
      "bank" to listOf("plan-executor", "plan-reviewer", "standards-reviewer"),
  ```
  Правка строки меняет текст объявления `RULE_COPIES` — ключ его записи в бейзлайне перестаёт совпадать, и KT-TEST-5 («val без const») срабатывает снова. Исправлено в коде, бейзлайн не перезаписывается: `private val RULE_COPIES = mapOf(` → `private fun makeRuleCopies(): Map<String, List<String>> = mapOf(`; так же `private val COPIES = listOf(` → `private fun makeCopies(): List<Copies> = listOf(`; вызовы `RULE_COPIES.flatMap` → `makeRuleCopies().flatMap`, `COPIES.flatMap` → `makeCopies().flatMap`. Записи `RULE_COPIES` и `COPIES` из `scripts/detekt-baseline-test.xml` удалены.
- [x] 2. Запустить `./gradlew :scripts:test --tests '*MarkersSpec*'` — падает: случай «блоки plan:*, execute:*, rules:* и agents:* — копии 1 в 1», ожидалось `[]`, получено `[rules:bank]` (блока нет в `plan-reviewer.md`)
- [x] 3. Минимальный код — `agents/plan-reviewer.md`:
  - `:12` — было «Проверить план реализации на три цели:», стало «Проверить план реализации на четыре цели:»; после `:15` («- **конкретная декомпозиция** — …») — строка:
    ```markdown
    - **по банку** — код шагов соответствует правилам банка знаний: исполнитель переносит его в файлы как есть.
    ```
  - `:22` — было
    ```markdown
    2. **Не проблема** — мелкие формулировки, стилистические и желательные предпочтения: не отмечай их вовсе.
    ```
    стало
    ```markdown
    2. **Не проблема** — мелкие формулировки, стилистические и желательные предпочтения без правила банка: не отмечай их вовсе. Нарушение правила банка знаний — не стилистика: замечание с ID правила (проверка 8).
    ```
  - `:29` — было «- журнал груминга `plans/journal/groom-<N>.md` — «Контекст груминга»; груминга не было — пути нет.», стало:
    ```markdown
    - журнал груминга `plans/journal/groom-<N>.md` — «Контекст груминга»; груминга не было — пути нет;
    - **Корень плагина** — абсолютный путь к корню плагина: оглавление банка знаний — `<корень плагина>/docs/README.md` (правило «Банк знаний» ниже).
    ```
  - после `:31` («Код проекта читай сам …») — пустая строка и блок, копия 1 в 1 из `rules/bank.md:1–6`:
    ```markdown
    <!-- >>> rules:bank -->
    Банк знаний — стандарты наших проектов в `docs/` корня плагина. Пишешь код в план или в файлы, правишь или проверяешь код, запускаешь `task` — сначала оглавление `<корень плагина>/docs/README.md`; прочитай целиком все файлы из строки своей работы, включая файлы из таблиц их README; `grep` по словам чтение не заменяет. Другие строки банка не читай.
    Банк решает, как писать: стиль, имена, тесты. Соседний код показывает, что есть в проекте: классы, API, структуру. Расходятся — прав банк: нарушение в соседнем коде не образец, оно может быть в бейзлайне detekt. Перед новым классом или функцией найди существующие с той же задачей и вызови их, не пиши заново.
    Корень плагина — строка «Корень плагина» в начале сессии или вход агента «Корень плагина». Корня нет или в оглавлении нет строки твоей работы — первой строкой итога «Банк знаний не найден — проверено только по образцам существующего кода» и работай по образцам; путь в кеше плагинов сам не ищи — найдёшь не ту версию. Ссылка оглавления битая — сообщи в итоге и продолжай по образцам.
    Причина: что и когда читать, знает банк, а не скилл или агент — новый раздел меняет только банк. Банк, прочитанный `grep`'ом, пропускает правила, а соседний код повторяет свои нарушения и дубли.
    <!-- <<< rules:bank -->
    ```
  - после блока `plan:decomposition` (`<!-- <<< plan:decomposition -->`, `:141`) — пустая строка и раздел:
    ```markdown
    ### 8. Код шагов по банку

    Код шагов исполнитель переносит в файлы как есть, без сверки с банком: нарушение в плане становится нарушением в коде.
    - По видам файлов из «Структуры файлов» плана найди строки оглавления банка (правило «Банк знаний» выше) и прочитай их файлы целиком.
    - Сверь с ними код каждого шага: стиль, имена, тесты, тестовые данные. Правила с «Проверка: detekt» — тоже: исполнитель узнает о них только падением `check`, лишней попыткой.
    - Образец из соседнего кода — не оправдание: код шага расходится с банком — замечание, даже если в плане сказано «по образцу».
    - Замечание — в «Важных», с ID правила и ссылкой на файл банка: «Где: задача 6, шаг 1 · Проверка: 8 · Проблема: нарушено KT-TEST-2 (`docs/testing/kotlin/organization.md`) — ожидаемое значение `val` в теле спеки · Влияние: исполнитель перенесёт нарушение в код · Исправление: функция `make…` в `<Имя>SpecData.kt`».
    - Банк не найден — проверка пропущена: в «Резюме» — «Банк знаний не найден — код шагов по банку не проверен», а не «Нет» в группах.
    ```
  - `skills/decompose/SKILL.md:181` — было «- журнал груминга `plans/journal/groom-<N>.md` — если есть.», стало:
    ```markdown
    - журнал груминга `plans/journal/groom-<N>.md` — если есть;
    - корень плагина — путь из строки «Корень плагина» в начале сессии: по нему агент читает банк знаний.
    ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*MarkersSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Проверки языка: `./gradlew :scripts:check` — `BUILD SUCCESSFUL` (изменены `MarkersSpecData.kt` и бейзлайн; Markdown — тест не применим, формат блоков проверяет `MarkersSpec`)
- [x] 6. Коммит — `MarkersSpecData.kt`, `scripts/detekt-baseline-test.xml`, `agents/plan-reviewer.md`, `skills/decompose/SKILL.md` вместе

### Задача 2: `decompose` читает банк вне бюджета и пишет код шагов по нему
- Изменить: `skills/decompose/SKILL.md:22` — банк вне бюджета
- Изменить: `skills/decompose/SKILL.md:103`, `agents/plan-reviewer.md` (пункт «Существующие паттерны», до задачи 1 — `:138`) — пункт паттернов блока `plan:decomposition`

- [x] 1. Падающий тест: правка источника без копии. `skills/decompose/SKILL.md:103` — было
  ```markdown
  - Существующие паттерны; отклонение — в плане с причиной. Ничего не переделывай молча — улучшение отдельной задачей с согласия.
  ```
  стало
  ```markdown
  - Существующие паттерны — для структуры и API: какие классы и функции есть, где что лежит; стиль, имена и тесты — по банку знаний. Образец расходится с банком — прав банк, расхождение строкой в плане: «образец `путь:строка` нарушает <ID правила>, пишем по банку». Отклонение от паттерна — в плане с причиной. Ничего не переделывай молча — улучшение отдельной задачей с согласия.
  ```
- [x] 2. Запустить `./gradlew :scripts:test --tests '*MarkersSpec*'` — падает: ожидалось `[]`, получено `[plan:decomposition]`
- [x] 3. Минимальный код:
  - `agents/plan-reviewer.md` — пункт «Существующие паттерны» блока `plan:decomposition` (до задачи 1 — `:138`, после её вставок ниже; искать по тексту) — та же замена, что в шаге 1, буква в букву;
  - `skills/decompose/SKILL.md:22` — после строки «Контекст — Read, Glob, Grep до ~10 обращений, … и вопрос пользователю.» новая строка:
    ```markdown
    Банк знаний — вне бюджета, как воспроизведение бага: по строке «Корень плагина» из начала сессии — оглавление `<корень плагина>/docs/README.md`, строки по видам файлов будущей карты (пример: код Kotlin и его тесты — строки оглавления про код и про тест), их файлы — целиком. Код шагов плана пишется по ним.
    ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*MarkersSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Проверки языка: не применимы — код Kotlin не менялся; формат блоков проверил `MarkersSpec`
- [x] 6. Коммит — `skills/decompose/SKILL.md`, `agents/plan-reviewer.md` вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `plan-reviewer.md` содержит вход «Корень плагина», блок `rules:bank`, проверку 8; `decompose` передаёт корень и читает банк вне бюджета
- [x] Крайние случаи обработаны: банк не найден — строка в «Резюме» (проверка 8, последний пункт)
- [x] Полный набор тестов зелёный: `./gradlew :scripts:test` — `BUILD SUCCESSFUL`
- [x] Текстов с номерами задач `(#N)` в правках нет

## PR 2: ключи JSON моделей GitHub закреплены `@SerialName`
**Объём:** `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/` — 8 моделей; ≈ 8 файлов

### Задача 3: `@SerialName` у каждого поля 8 моделей
- Изменить: `LabelDto.kt`, `RefNameConditionDto.kt`, `RefObjectDto.kt`, `RulesetResponse.kt`, `RulesetRequest.kt`, `RulesetRuleDto.kt`, `RulesetSummaryDto.kt`, `StatusCheckDto.kt` (папка `scripts/adapters/src/main/kotlin/io/github/nakulov/standards/task/github/`)

Тест: не применим — аннотация повторяет имя свойства, поведение и формат не меняются. Защита — существующие спеки формата (`LabelDtoSpec`, `RefResponseSpec`, `RulesetResponseSpec`, `RulesetRequestSpec` — ловят опечатку в ключе) и `RequiredSerialName` из PR 3. Ключ каждой аннотации — сверить с именем свойства буква в букву.

- [x] 1. Тест не применим — см. выше; до правки `./gradlew :adapters:test` — `BUILD SUCCESSFUL` (база)
- [x] 2. Запуск «падает» не применим — новой проверки в этом PR нет
- [x] 3. Минимальный код — файлы целиком:

  `LabelDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Метка в списке меток репозитория; описания нет — GitHub присылает `null`. */
  @Serializable
  data class LabelDto(
      @SerialName("name")
      val name: String,
      @SerialName("color")
      val color: String,
      @SerialName("description")
      val description: String? = null,
  )
  ```

  `RefNameConditionDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Шаблоны ссылок ruleset'а: [include] — к каким применяется, [exclude] — какие исключены. */
  @Serializable
  data class RefNameConditionDto(
      @SerialName("include")
      val include: List<String>,
      @SerialName("exclude")
      val exclude: List<String>,
  )
  ```

  `RefObjectDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Объект ссылки git: [sha] коммита, на который указывает ветка. */
  @Serializable
  data class RefObjectDto(
      @SerialName("sha")
      val sha: String,
  )
  ```

  `RulesetResponse.kt`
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
      @SerialName("id")
      val id: Long,
      @SerialName("name")
      val name: String,
      @SerialName("target")
      val target: String,
      @SerialName("enforcement")
      val enforcement: String,
      @SerialName("conditions")
      val conditions: RulesetConditionsDto,
      @SerialName("rules")
      val rules: List<RulesetRuleDto>,
      @SerialName("bypass_actors")
      val bypassActors: List<JsonObject> = emptyList(),
  )
  ```

  `RulesetRequest.kt`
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
      @SerialName("name")
      val name: String,
      @SerialName("target")
      val target: String,
      @SerialName("enforcement")
      val enforcement: String,
      @SerialName("bypass_actors")
      val bypassActors: List<JsonObject>,
      @SerialName("conditions")
      val conditions: RulesetConditionsDto,
      @SerialName("rules")
      val rules: List<RulesetRuleDto>,
  )
  ```

  `RulesetRuleDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Правило ruleset'а: [type] — тип в API, [parameters] — только у правил с параметрами. */
  @Serializable
  data class RulesetRuleDto(
      @SerialName("type")
      val type: String,
      @SerialName("parameters")
      val parameters: RulesetParametersDto? = null,
  )
  ```

  `RulesetSummaryDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Элемент списка `gh api repos/{owner}/{repo}/rulesets`: подробности ruleset'а — отдельным запросом по [id]. */
  @Serializable
  data class RulesetSummaryDto(
      @SerialName("id")
      val id: Long,
      @SerialName("name")
      val name: String,
  )
  ```

  `StatusCheckDto.kt`
  ```kotlin
  package io.github.nakulov.standards.task.github

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  /** Обязательная проверка правила `required_status_checks`: [context] — имя проверки. */
  @Serializable
  data class StatusCheckDto(
      @SerialName("context")
      val context: String,
  )
  ```
- [x] 4. Запустить `./gradlew :adapters:test` — `BUILD SUCCESSFUL`: спеки формата не заметили разницы, ключи прежние
- [x] 5. Проверки языка: `./gradlew :adapters:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — 8 моделей

### Приёмка
- [x] Что даёт этот PR — проверено: у каждого поля 14 файлов `@Serializable` в `task/github/` есть `@SerialName` (6 уже были размечены)
- [x] Крайние случаи обработаны: ключ каждой аннотации совпадает с именем свойства буква в букву
- [x] Полный набор тестов зелёный: `./gradlew check` — `BUILD SUCCESSFUL`

## PR 3: detekt требует `@SerialName` у полей сериализуемых классов
**Объём:** `docs/code-style/kotlin/classes.md`, `docs/testing/kotlin/kotest-kit.md` — правило и примеры банка; `gradle-plugin/detekt-rules/…/RequiredSerialName.kt` + спека + данные — правило; `StandardsProvider.kt`, `StandardsProviderSpecData.kt`, `standards/detekt.yml` — включение; ≈ 8 файлов

### Задача 4: правило KT-CLASS-11 в банке, примеры `kotest-kit.md` по нему
- Изменить: `docs/code-style/kotlin/classes.md` — правило KT-CLASS-11 в конце файла
- Изменить: `docs/testing/kotlin/kotest-kit.md:397–402`, `:489–493` — примеры с `@SerialName`

Тест: не применим — текст банка. Новый раздел банк не добавляет — `BankIndexSpec` не затронут.

- [x] 1. Тест не применим — текст банка
- [x] 2. Запуск «падает» не применим
- [x] 3. Текст:
  - `docs/code-style/kotlin/classes.md` — после KT-CLASS-10 (конец файла) пустая строка и:
    ````markdown
    ### KT-CLASS-11. Поле и константа `enum` сериализуемого класса — с `@SerialName`
    Почему: без аннотации ключ JSON — имя свойства в Kotlin, и переименование свойства молча меняет формат обмена; тесты формата (KT-KIT-10) ловят это, только если у модели есть образец.
    Проверка: detekt `RequiredSerialName` (своё правило)
    Правило — по аннотации `@Serializable`, а не по суффиксу (KT-NAME-4): `Response`, `Request`, `Dto` и модели без суффикса. `@SerialName` нужна параметру основного конструктора, свойству тела с полем хранения, свойству со своим сериализатором `@Serializable(with = …)` и константе `enum`. Не нужна свойству с `@Transient`, свойству без поля хранения (`get() = …`, делегат `by …`) и классу со своим сериализатором `@Serializable(with = …)` на классе. Ключ пишется, даже если совпадает с именем свойства.

    ```kotlin
    // Разрешено
    @Serializable
    data class UserDto(
        @SerialName("id")
        val id: Long,
        @SerialName("full_name")
        val name: String,
    )

    @Serializable
    enum class Role {
        @SerialName("admin")
        ADMIN,
    }

    // Запрещено
    @Serializable
    data class UserDto(
        val id: Long, // переименование в userId молча меняет ключ JSON
        @SerialName("full_name")
        val name: String,
    )
    ```
    ````
  - `docs/testing/kotlin/kotest-kit.md:397–402` — было
    ```kotlin
    @Serializable
    data class UserDto(
        val id: Long,
        val name: String,
        val nickname: String? = null,
    )
    ```
    стало
    ```kotlin
    @Serializable
    data class UserDto(
        @SerialName("id")
        val id: Long,
        @SerialName("name")
        val name: String,
        @SerialName("nickname")
        val nickname: String? = null,
    )
    ```
  - `docs/testing/kotlin/kotest-kit.md:489–493` — было
    ```kotlin
    @Serializable
    data class PriceDto(
        @Serializable(with = KopecksSerializer::class)
        val price: BigDecimal,
    )
    ```
    стало
    ```kotlin
    @Serializable
    data class PriceDto(
        @SerialName("price")
        @Serializable(with = KopecksSerializer::class)
        val price: BigDecimal,
    )
    ```
- [x] 4. Запустить `./gradlew :scripts:test --tests '*BankIndexSpec*'` — `BUILD SUCCESSFUL` (оглавление банка не затронуто)
- [x] 5. Проверки языка: не применимы — Markdown
- [x] 6. Коммит — `classes.md`, `kotest-kit.md`

### Задача 5: правило detekt `RequiredSerialName`
- Создать: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/RequiredSerialName.kt` — находит поле и константу `enum` без `@SerialName`
- Создать: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/RequiredSerialNameSpec.kt` — случаи с находкой и без
- Создать: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/RequiredSerialNameSpecData.kt` — код примеров и ожидаемые находки

- [x] 1. Падающий тест:

  `RequiredSerialNameSpecData.kt`
  ```kotlin
  package io.github.nakulov.standards.detekt

  const val UNNAMED_FIELDS_CODE = """
  package sample

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable

  @Serializable
  data class UserDto(
      @SerialName("id")
      val id: Long,
      val name: String,
      @Serializable(with = KopecksSerializer::class)
      val price: Long,
  ) {

      var nickname: String = "none"
  }

  @Serializable
  enum class Role {
      @SerialName("admin")
      ADMIN,
      GUEST,
  }
  """

  const val NAMED_FIELDS_CODE = """
  package sample

  import kotlinx.serialization.SerialName
  import kotlinx.serialization.Serializable
  import kotlinx.serialization.Transient

  @Serializable
  data class UserDto(
      @SerialName("id")
      val id: Long,
      @Transient
      val cache: String = "none",
  ) {

      @SerialName("nickname")
      var nickname: String = "none"

      val title: String
          get() = "user"

      val label: String by lazy { "user" }
  }

  @Serializable
  enum class Role {
      @SerialName("admin")
      ADMIN,
  }
  """

  const val CLASS_SERIALIZER_CODE = """
  package sample

  import kotlinx.serialization.Serializable

  @Serializable(with = PriceSerializer::class)
  data class PriceDto(
      val amount: Long,
  )
  """

  const val NOT_SERIALIZABLE_CODE = """
  package sample

  data class Account(
      val name: String,
  )
  """

  fun makeUnnamedFieldsFindings(): List<String> {
      return listOf(
          "11:9 KT-CLASS-11. «name»: без @SerialName — переименование меняет ключ JSON.",
          "13:9 KT-CLASS-11. «price»: без @SerialName — переименование меняет ключ JSON.",
          "16:9 KT-CLASS-11. «nickname»: без @SerialName — переименование меняет ключ JSON.",
          "23:5 KT-CLASS-11. «GUEST»: без @SerialName — переименование меняет ключ JSON.",
      )
  }
  ```
  (строка 1 кода — пустая после `"""`, как в `SpecDataContentSpecData.kt`; столбец — начало имени.)

  `RequiredSerialNameSpec.kt`
  ```kotlin
  package io.github.nakulov.standards.detekt

  import dev.detekt.api.Config
  import io.github.nakulov.kotestkit.case
  import io.github.nakulov.kotestkit.shouldReturnTest
  import io.github.nakulov.kotestkit.withGivens
  import io.kotest.core.spec.style.BehaviorSpec

  class RequiredSerialNameSpec : BehaviorSpec({
      withGivens(
          nameFn = { case -> "классы: ${case.arg2}" },
          case(
              arg1 = makeUnnamedFieldsFindings(),
              arg2 = "поле, свойство тела, свойство с with и константа enum без @SerialName",
              arg3 = UNNAMED_FIELDS_CODE,
          ),
          case(
              arg1 = emptyList(),
              arg2 = "с @SerialName, @Transient, get(), by lazy",
              arg3 = NAMED_FIELDS_CODE,
          ),
          case(
              arg1 = emptyList(),
              arg2 = "@Serializable(with) на классе",
              arg3 = CLASS_SERIALIZER_CODE,
          ),
          case(
              arg1 = emptyList(),
              arg2 = "без @Serializable",
              arg3 = NOT_SERIALIZABLE_CODE,
          ),
      ) { expected, _, code ->
          shouldReturnTest(expected) {
              RequiredSerialName(Config.empty).findLintLinesInFile(code, filename = "Models.kt")
          }
      }
  })
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :detekt-rules:test --tests '*RequiredSerialNameSpec*'` — падает: `Unresolved reference 'RequiredSerialName'`
- [x] 3. Минимальный код — `RequiredSerialName.kt`:
  ```kotlin
  package io.github.nakulov.standards.detekt

  import dev.detekt.api.Config
  import dev.detekt.api.Entity
  import dev.detekt.api.Finding
  import dev.detekt.api.Rule
  import org.jetbrains.kotlin.psi.KtAnnotated
  import org.jetbrains.kotlin.psi.KtAnnotationEntry
  import org.jetbrains.kotlin.psi.KtClass
  import org.jetbrains.kotlin.psi.KtEnumEntry
  import org.jetbrains.kotlin.psi.KtNamedDeclaration
  import org.jetbrains.kotlin.psi.KtProperty

  private const val RULE_ID = "KT-CLASS-11"
  private const val SERIALIZABLE = "Serializable"
  private const val SERIAL_NAME = "SerialName"
  private const val TRANSIENT = "Transient"

  internal class RequiredSerialName(
      config: Config,
  ) : Rule(
      config,
      description = "$RULE_ID. У поля и константы enum класса с @$SERIALIZABLE — @$SERIAL_NAME.",
  ) {

      override fun visitClass(klass: KtClass) {
          super.visitClass(klass)
          if (!isPlainSerializable(klass)) return
          findSerializedDeclarations(klass)
              .filter { declaration -> findAnnotation(declaration, SERIAL_NAME) == null }
              .forEach { declaration -> reportDeclaration(declaration) }
      }

      // @Serializable(with = …) на классе: формат задаёт свой сериализатор, имена полей ему не нужны.
      private fun isPlainSerializable(klass: KtClass): Boolean {
          val annotation = findAnnotation(klass, SERIALIZABLE) ?: return false
          return annotation.valueArguments
              .isEmpty()
      }

      private fun findSerializedDeclarations(klass: KtClass): List<KtNamedDeclaration> {
          return findCandidates(klass)
              .filter { declaration -> findAnnotation(declaration, TRANSIENT) == null }
      }

      private fun findCandidates(klass: KtClass): List<KtNamedDeclaration> {
          if (klass.isEnum()) {
              return klass.declarations
                  .filterIsInstance<KtEnumEntry>()
          }
          val parameters: List<KtNamedDeclaration> = klass.primaryConstructorParameters
              .filter { parameter -> parameter.hasValOrVar() }
          val properties = klass.getProperties()
              .filter { property -> hasBackingField(property) }
          return parameters + properties
      }

      // Свойство без поля хранения (`val title get() = …`) и делегат (`by lazy { … }`) kotlinx не сериализует.
      private fun hasBackingField(property: KtProperty): Boolean {
          if (property.hasDelegate()) return false
          return property.hasInitializer() || property.getter == null
      }

      private fun findAnnotation(declaration: KtAnnotated, name: String): KtAnnotationEntry? {
          return declaration.annotationEntries
              .firstOrNull { entry -> getShortName(entry) == name }
      }

      private fun getShortName(entry: KtAnnotationEntry): String? {
          return entry.shortName
              ?.asString()
      }

      private fun reportDeclaration(declaration: KtNamedDeclaration) {
          val entity = Entity.atName(declaration)
          val message = "$RULE_ID. «${declaration.name}»: без @$SERIAL_NAME — переименование меняет ключ JSON."
          val finding = Finding(entity, message)
          report(finding)
      }
  }
  ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :detekt-rules:test --tests '*RequiredSerialNameSpec*'` — `BUILD SUCCESSFUL`, 4 случая. Строка или столбец находки разошлись с ожидаемым — сверить счёт строк примера, не менять правило
- [x] 5. Проверки языка: `./gradlew -p gradle-plugin :detekt-rules:check` — `BUILD SUCCESSFUL`
- [x] 6. Коммит — правило, спека, данные вместе

### Задача 6: `RequiredSerialName` включено в набор `standards`
- Изменить: `gradle-plugin/detekt-rules/src/test/kotlin/io/github/nakulov/standards/detekt/StandardsProviderSpecData.kt:15` — имя правила
- Изменить: `gradle-plugin/detekt-rules/src/main/kotlin/io/github/nakulov/standards/detekt/StandardsProvider.kt:19` — регистрация
- Изменить: `gradle-plugin/conventions/src/main/resources/standards/detekt.yml:88` — правило включено

- [x] 1. Падающий тест — `StandardsProviderSpecData.kt`, после `RuleName(value = "OneClassPerFile"),`:
  ```kotlin
          RuleName(value = "RequiredSerialName"),
  ```
- [x] 2. Запустить `./gradlew -p gradle-plugin :detekt-rules:test --tests '*StandardsProviderSpec*'` — падает: в наборе нет `RequiredSerialName`
- [x] 3. Минимальный код:
  - `StandardsProvider.kt`, после `{ config -> OneClassPerFile(config) },`:
    ```kotlin
                    { config -> RequiredSerialName(config) },
    ```
  - `standards/detekt.yml`, после `OneClassPerFile: # KT-NAME-3` и его `active: true`:
    ```yaml
      RequiredSerialName: # KT-CLASS-11
        active: true
    ```
- [x] 4. Запустить `./gradlew -p gradle-plugin :detekt-rules:test --tests '*StandardsProviderSpec*'` — `BUILD SUCCESSFUL`
- [x] 5. Проверки языка: `./gradlew -p gradle-plugin :detekt-rules:check` и `./gradlew check` — оба `BUILD SUCCESSFUL`; находка `RequiredSerialName` в `scripts` — пропущенная в PR 2 модель: исправить в этой задаче по образцу задачи 3, без бейзлайна
- [x] 6. Коммит — три файла вместе

### Приёмка
- [x] Что даёт этот PR — проверено: `./gradlew check` в корне зелёный с `RequiredSerialName`, файлов `detekt-baseline-*.xml` не прибавилось и не выросли (`git diff --stat` по ним пуст)
- [x] Крайние случаи обработаны: `@Transient`, `get() = …`, `by lazy`, `@Serializable(with = …)` на классе и на свойстве, класс без `@Serializable`, константа `enum` — случаи `RequiredSerialNameSpec`
- [x] Полный набор тестов зелёный: `./gradlew -p gradle-plugin check` и `./gradlew check`
- [x] Последний блок — критерии цели из «Обзора»: `MarkersSpec` зелёный; `RequiredSerialNameSpec` зелёный; `./gradlew check` зелёный без бейзлайна; ручная проверка ревью плана — «После завершения»
- [x] Документация: KT-CLASS-11 в `classes.md`, примеры `kotest-kit.md` — задача 4

## Открыто
- нет

## После завершения
- Ручная проверка: запустить агента `plan-reviewer` с «Корнем плагина» на плане `board-core` из коммита `63b59cd` (задача 6 кладёт ожидаемое значение `val` в тело `GraphqlResponseSpec`) — в «Важных» замечание «нарушено KT-TEST-2» со ссылкой на `docs/testing/kotlin/organization.md`.
- DTO ветки `task/226-board-core-pr5` без `@SerialName` упадут на detekt после слияния #285 — учесть в плане #226 (журнал груминга, «Касается других задач»).

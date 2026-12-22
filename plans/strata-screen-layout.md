# Правило раскладки экрана на Strata — в банке знаний

**Цель:** правило раскладки экрана на Strata действует в каждом приложении на Strata через банк знаний, а не лежит в одном репозитории.
**Архитектура:** новый раздел банка `docs/architecture/strata/` со своей строкой оглавления BANK-11. Исключения из `COM-PKG-1` и `COM-PKG-4` названы в самих правилах. Правило о пакетах KMP-модуля уходит в кодстайл Kotlin.
**Стек:** Markdown; проверка оглавления — `BankIndexSpec` (Kotest, модуль `:repo-checks`).

---

## Ограничения
- Не трогать: репозиторий `android-arch` — удаление правила там идёт отдельной задачей Nakulov/android-arch#146.
- Репозиторий публичный: примеры только вымышленные.
- ID правил и строк банка не переиспользуются; номеров задач в текстах банка нет.

## Обзор
- Что реализуется: раздел `docs/architecture/strata/` с правилами `STRATA-SCREEN-1…8`, строка BANK-11, исключения в `COM-PKG-1` и `COM-PKG-4`, правило `KT-NAME-12`, уточнение «Границ» в README.
- Какую проблему решает, что даёт: сейчас правило пришлось бы копировать в каждое приложение на Strata; из банка его доставляет плагин, копия одна.
- Как встраивается: агент находит раздел по строке BANK-11, ревьюер диффа — по BANK-4.
- Критерии цели:
  - `BankIndexSpec` проходит: у раздела `architecture/strata` есть строка в оглавлении;
  - `STRATA-SCREEN-1…8` совпадают по смыслу с SCREEN-1…7 и 9 из `docs/project/screen-layout.md` репозитория android-arch;
  - правило SCREEN-8 (пакет KMP-модуля) есть в кодстайле Kotlin;
  - исключения для экрана на Strata указаны в самих `COM-PKG-1` и `COM-PKG-4`;
  - «Границы» в README говорят, что правила наших библиотек входят в банк.

## Контекст
- Задействованные файлы:
  - `docs/README.md:12` — строка BANK-4; `docs/README.md:18` — последняя строка таблицы, BANK-10
  - `docs/code-style/common/packages.md:7` — `COM-PKG-1`; `docs/code-style/common/packages.md:73` — `COM-PKG-4`
  - `docs/code-style/kotlin/naming.md` — `KT-NAME-1…11`; `KT-NAME-2` — о пакетах
  - `README.md:29` — «Границы»
  - `scripts/repo-checks/src/test/kotlin/io/github/nakulov/standards/repochecks/FindBankIndexErrors.kt:12` — ищет папки `docs/` с `README.md` без ссылки в оглавлении и битые ссылки оглавления
- Паттерны: README раздела — как `docs/code-style/json/README.md`: кто читает, «Файлы», «Формат правила»; правило — ID, «Почему», «Проверка».
- Зависимости: внешних нет. Nakulov/android-arch#146 начинается после слияния этой задачи.

## Структура файлов
Раздел Strata в банке:
- Создать: `docs/architecture/strata/README.md` — вход в раздел: читатели, таблица файлов, формат правил
- Создать: `docs/architecture/strata/screen-layout.md` — правила раскладки экрана `STRATA-SCREEN`
- Изменить: `docs/README.md:12` — BANK-11 в строке BANK-4; `docs/README.md:18` — новая строка BANK-11 после BANK-10

Правила кодстайла:
- Изменить: `docs/code-style/common/packages.md:7`, `:73` — исключения в `COM-PKG-1` и `COM-PKG-4`
- Изменить: `docs/code-style/kotlin/naming.md` — правило `KT-NAME-12` в конце файла

Описание репозитория:
- Изменить: `README.md:29` — «Границы»

## Прогресс
- `[x]` — сразу после завершения; ➕ — новая задача (только с согласия пользователя); ⚠️ — проблема или блокер.
- Отклонение от объёма — обнови план. Всё — не молча: сообщай пользователю.
- План синхронен с фактической работой.

## Обзор решения
- Подходы: из груминга — раздел банка со своей строкой оглавления.
- Решения:
  - раздел `docs/architecture/strata/` — по шаблону `<область>/<язык>/`, доставка через плагин уже есть;
  - нумерация сплошная: SCREEN-1…7 → `STRATA-SCREEN-1…7`, SCREEN-9 → `STRATA-SCREEN-8`;
  - имена API Strata и пример «Каталог товаров» переносятся как есть: по роли агент класс не найдёт, а устаревшее имя видно сразу;
  - правило KMP — `KT-NAME-12` в `naming.md`, рядом с правилом о пакетах `KT-NAME-2`: отдельный файл ради одного правила не нужен;
  - `desktopTest` в правиле KMP назван как пример: имя набора зависит от имени JVM-цели (`jvm("desktop")`);
  - исключение названо и в `COM-PKG-1` (изменено при плане: на груминге — только `COM-PKG-4`): папка `main/` у единственного экрана иначе нарушала бы запрет пакетов «на вырост»;
  - BANK-3 не меняется: груминг добавляет BANK-11 только в BANK-4.
- Как вписывается в систему: BANK-11 велит читать и BANK-10, потому что раздел дополняет `COM-PKG`.
- Обратная совместимость: не нужна — старые ID остаются, новых читателей у существующих строк нет.
- Запасной: нет — подход один, согласован на груминге.
- Отклонено:
  - правило поставляется вместе со Strata — механизма доставки нет;
  - обобщить `COM-PKG-4` — разрешило бы `notes/model/` в любом проекте;
  - правило KMP в разделе Strata — KMP-проект без Strata его не увидит;
  - роли вместо имён API — агент не найдёт класс в приложении;
  - папка `docs/strata/` — выпадает из шаблона `<область>/<язык>/`.

## Технические детали
- `BankIndexSpec` сверяет ссылки только из `docs/README.md`. Ссылки внутри новых файлов проверяет шаг 5 задачи 1 и шаги 2 задач 2 и 4.
- Проверки языка (detekt) не применимы: меняются только файлы Markdown.
- `--rerun` в командах Gradle нужен, чтобы прогон не взялся из кеша: тест читает `docs/`, а не код модуля.

## Состав работ
**Шаги реализации** (в этой кодовой базе):
- PR 1: правило раскладки экрана на Strata доступно всем приложениям через банк знаний
  - [x] Задача 1: раздел Strata со строкой в оглавлении
  - [x] Задача 2: исключения для экрана на Strata в `COM-PKG-1` и `COM-PKG-4`
  - [x] Задача 3: правило о пакете KMP-модуля в кодстайле Kotlin
  - [x] Задача 4: «Границы» в README
  - [ ] Приёмка

**После завершения** (внешнее, без чекбоксов):
- сверка правил с исходником и обновление плагина в android-arch — раздел «После завершения» в конце плана

## PR 1: правило раскладки экрана на Strata доступно всем приложениям через банк знаний
**Объём:** 2 новых файла раздела, `docs/README.md`, `packages.md`, `naming.md`, `README.md`; ≈ 6 файлов

### Задача 1: раздел Strata со строкой в оглавлении
- Создать: `docs/architecture/strata/README.md` — вход в раздел
- Создать: `docs/architecture/strata/screen-layout.md` — правила `STRATA-SCREEN`
- Изменить: `docs/README.md:12`, `docs/README.md:18` — BANK-4 и BANK-11

Тест новый не нужен: раздел без строки ловит готовый `BankIndexSpec`.

- [x] 1. Создать `docs/architecture/strata/README.md`:

````markdown
# Архитектура экрана на Strata

Правила для приложений, экраны которых построены на библиотеке Strata. Читают:
- человек — когда создаёт экран и проводит ревью;
- агент, который пишет план или код, — перед тем как создать или перенести файл экрана;
- агенты ревью — когда в диффе есть файлы экрана.

Раздел дополняет общие правила о пакетах — [COM-PKG](../../code-style/common/packages.md). Отступает от `COM-PKG-1` и `COM-PKG-4`; исключения названы и там, и здесь.

## Файлы

| Префикс ID | Файл | О чём |
|------------|------|-------|
| `STRATA-SCREEN` | [screen-layout.md](screen-layout.md) | раскладка файлов экрана: модули, папка экрана, пакеты, зависимости между ними |

## Формат правила

Как у кодстайла Kotlin — [docs/code-style/kotlin/README.md](../../code-style/kotlin/README.md#формат-правила): ID `STRATA-<РАЗДЕЛ>-<N>`, «Почему», «Проверка». Отличие — пример один на весь файл, в его начале: правила описывают части одной раскладки.

Замечание ревью ссылается на ID: «нарушено STRATA-SCREEN-3».
````

- [x] 2. Создать `docs/architecture/strata/screen-layout.md`:

````markdown
# Раскладка экрана на Strata — STRATA-SCREEN

Формат правил — [README.md](README.md). Дополняет [COM-PKG](../../code-style/common/packages.md): куда класть файлы экрана на `StrataScreen` или `StrataActivity`.

Пример — вымышленный экран «Каталог товаров» с двумя фичами: у `products` все возможные части, у `cart` — минимум.

```text
модуль :catalog-api
catalog/api/
  CatalogContract                : ScreenContract / ResultScreenContract
  model/
    CatalogInput                 параметры открытия
    CatalogResult                : NavigationResult

модуль :catalog
catalog/
  createCatalogScreens()         регистрация экранов модуля
  createCatalogContract()        реализация контракта
  main/                          папка экрана
    CatalogScreen                : StrataScreen (или StrataActivity)
    feature/
      products/
        ProductsFeature          : Feature
        ProductsActor            : Actor
        ProductsPreProcessor     : PreProcessor
        ProductsReducer          : Reducer
        ProductsPostProcessor    : PostProcessor
        handler/
          LoadProductsHandler    : Handler
        model/
          ProductsAction         : Action
          ProductsState
          ProductsEffect
          ProductsNews           : FeatureNews, только для onNews()
        saving/
          ProductsSaver          : Saver
          ProductsSaved
      cart/
        CartFeature
        CartActor
        CartReducer
        model/
          CartAction
          CartState
          CartEffect
    router/
      CatalogRouter              : Router
      CatalogNavigation          : NavigationNews
      CatalogRoute               : Route / ResultRoute
    viewmodel/
      CatalogViewModel           : StrataViewModel
      mapper/
        CatalogViewStateMapper
    view/
      CatalogView                : StrataView
      CatalogActions             : ViewActions
      ProductCard                composable-часть View
      model/
        CatalogViewState         : ViewState
        CatalogEvent             : ViewNews
  filter/                        второй экран модуля, раскладка та же
```

Части, которой у экрана нет, нет и в раскладке: пустые пакеты и файлы не заводятся.

### STRATA-SCREEN-1. Одна продуктовая фича — один модуль
Почему: фичу можно собрать, проверить и заменить отдельно.
Проверка: ревью
- В модуле один или несколько экранов этой фичи.
- Фича-модули не зависят друг от друга: переход между ними — через контракт.
- В корне модуля — только точки входа: `createXScreens()`, `createXContract()`, `ActivityResultContract`.

### STRATA-SCREEN-2. У каждого экрана своя папка, даже если экран один
Исключение из `COM-PKG-1` (пакеты «на вырост» и пакет из одного файла), названо и в нём: пакеты раскладки — `main/`, `handler/`, `mapper/` и другие — заводятся и для одного файла.
Почему: второй экран не требует переносить файлы первого.
Проверка: ревью
- Единственный или главный экран — `main/`, остальные — по роли в фиче: `filter/`, `home/`, `shell/`.
- В корне папки — `Screen` или `Activity`. У контейнера (вкладки, мастер) это `StrataContainerScreen`, а его View — `StrataContainerView`: панель и место вложенного экрана рисует она, отдельной composable-оболочки нет.
- Исключение — Activity, которая собирает экраны всего приложения: она лежит в модуле приложения, а фича, Router, View и ViewModel её экрана — в фича-модуле. Иначе фича-модуль зависел бы от остальных (STRATA-SCREEN-1).
- Экран в шторке или диалоге — такой же экран. Вид показа (`Presentation`) задаёт `createXScreens()`.
- Экраны собственного стека Activity регистрирует `internal createXScreens()` в папке этой Activity: приложение её не вызывает, а в корне модуля она дала бы цикл с `ActivityResultContract`.

### STRATA-SCREEN-3. Фича — в `feature/<имя>/`
Почему: у экрана бывает несколько фич, и части одной меняются вместе.
Проверка: ревью
- `Saver` и `Saved` — у фичи, в `saving/`: в `viewmodel/` они дали бы цикл `feature ↔ viewmodel`.
- Фича отправляет `NavigationNews` экрана из `router/` и `ViewNews` из `view/model/`, их разводит `StrataViewModel`. Своя `XNews : FeatureNews` — только для `onNews()`. News разных получателей — `Feature<…, ScreenNews>`.

### STRATA-SCREEN-4. `router/` — навигация экрана, без `model/`
Почему: файлов мало, и все меняются вместе с переходами.
Проверка: ревью
- `Route` — свой у каждого экрана, общего `Route` на модуль нет.
- Здесь же то, через что Router выходит за пределы стека: интерфейс запуска другой Activity, формат её `Intent`.

### STRATA-SCREEN-5. `Contract`, `Input` и `Result` — в отдельном `api`-модуле
Почему: вызывающий зависит от контракта, а не от экрана.
Проверка: ревью
- Модуль — `:<фича>-api`, пакеты — `api/` для `Contract` и `api/model/` для `Input` и `Result`. Отдельный модуль нужен и тогда, когда у экрана есть только `Result`.
- `Route` в `api` не входит.
- `ActivityResultContract` остаётся в корне фича-модуля: он ссылается на класс Activity.

### STRATA-SCREEN-6. Пакет `model` — только в трёх местах
Исключение из `COM-PKG-4` (имя пакета по зоне, а не по виду файла), названо и в нём.
Почему: зону называет родительский пакет, а `model` отделяет её данные от поведения.
Проверка: ревью
- Разрешён: `feature/<имя>/model/`, `view/model/`, `api/model/`. В корне модуля или экрана — запрещён.

### STRATA-SCREEN-7. Зависимости пакетов экрана — в одну сторону
Почему: правило `COM-PKG-3`, цикл не даёт понять и проверить часть отдельно.
Проверка: ревью

```text
Screen → viewmodel → feature → router → view → view/model
```
Пакет может пропустить соседа, но не зависеть от того, кто левее. Экраны одного модуля тоже не образуют цикл.
- `Route`, в том числе соседнего экрана, до View не доходит. Что View нужно из навигации, читает `Screen` и передаёт готовым значением: номер открытого элемента — функцией `@Composable () -> Int?`.
- `NavigationHolder` до View не доходит: стек Activity View рисует через `StackSlot` из `createView(stack)`.
- Исключение — View оболочки контейнера (`StrataContainerView`): вкладки и активную вкладку она получает маршрутами из `ContainerScope` и по ним подписывает и переключает вкладки.

### STRATA-SCREEN-8. У каждого экрана есть хотя бы одна MVI-фича
Почему: логика и переходы экрана идут одним путём — через фичу, а не мимо неё во ViewModel.
Проверка: ревью
- Фича своя (`features`) или общая от контейнера (`sharedFeatures`): шаг мастера без своих данных работает на фиче оболочки.
- Общая фича лежит у контейнера, в его `feature/<имя>/`. Вложенный экран зависит от контейнера, контейнер от него — нет.
- Экран никуда не переходит — фича всё равно есть, Router — `NoNavigationRouter`.
````

- [x] 3. Запустить `./gradlew :repo-checks:test --tests '*BankIndexSpec*' --rerun` — падает на проверке `BankIndexSpec`: `раздел без строки: architecture/strata`
- [x] 4. Изменить `docs/README.md`.

Строка BANK-4, было:
```markdown
| BANK-4 | проверяешь дифф | BANK-1, BANK-2, BANK-6, BANK-7, BANK-8 — по видам изменённых файлов; BANK-10 — если в диффе есть новые или перенесённые файлы кода |
```
стало:
```markdown
| BANK-4 | проверяешь дифф | BANK-1, BANK-2, BANK-6, BANK-7, BANK-8 — по видам изменённых файлов; BANK-10 — если в диффе есть новые или перенесённые файлы кода; BANK-11 — если в диффе есть файлы экрана на Strata |
```
Новая строка сразу после BANK-10:
```markdown
| BANK-11 | создаёшь или переносишь файл экрана на Strata (сам экран, его фича, `api`-модуль) — в плане или в файлах | BANK-10 и ещё [architecture/strata/README.md](architecture/strata/README.md), затем файлы из его таблицы |
```

- [x] 5. Запустить `./gradlew :repo-checks:test --tests '*BankIndexSpec*' --rerun` — `BUILD SUCCESSFUL`. Запустить `ls docs/architecture/strata/../../code-style/common/packages.md docs/architecture/strata/../../code-style/kotlin/README.md` — оба пути выведены: относительные ссылки раздела верны
- [x] 6. Коммит — «Раздел банка: раскладка экрана на Strata», все три файла вместе. Проверки языка не применимы: только Markdown

### Задача 2: исключения для экрана на Strata в `COM-PKG-1` и `COM-PKG-4`
- Изменить: `docs/code-style/common/packages.md:7`, `:73` — строки исключений

Тест: не применим — текст правила, автоматической проверки ссылок в этом файле нет.

- [x] 1. Изменить `COM-PKG-1`: новый пункт в конце списка, после «Плоский пакет со смешанными зонами — не образец…»:
```markdown
- Исключение — экран на Strata: папка экрана и пакеты раскладки заводятся и для одного экрана или файла ([STRATA-SCREEN-2](../../architecture/strata/screen-layout.md)).
```
Изменить `COM-PKG-4`. Было:
```markdown
Формат имени задаёт язык: для Kotlin — KT-NAME-2.
```
стало:
```markdown
Формат имени задаёт язык: для Kotlin — KT-NAME-2.

Исключение — экран на Strata: `model/` в трёх местах — `feature/<имя>/model/`, `view/model/`, `api/model/` ([STRATA-SCREEN-6](../../architecture/strata/screen-layout.md)).
```
- [x] 2. Запустить `ls docs/code-style/common/../../architecture/strata/screen-layout.md` — путь выведен: ссылка верна
- [x] 3. Коммит — «COM-PKG-1 и COM-PKG-4: исключения для экрана на Strata»

### Задача 3: правило о пакете KMP-модуля в кодстайле Kotlin
- Изменить: `docs/code-style/kotlin/naming.md` — `KT-NAME-12` в конце файла

Тест: не применим — текст правила, проверка — ревью.

- [x] 1. Дописать в конец `docs/code-style/kotlin/naming.md`, через пустую строку после `KT-NAME-11`:

````markdown
### KT-NAME-12. В KMP-модуле пакет один во всех source set'ах
Почему: место файла не зависит от платформы — код и его платформенная часть находятся по одному пакету.
Проверка: ревью
- Общий код лежит в `commonMain`, платформенный — в source set своей платформы (`androidMain`, `desktopMain`), в том же пакете.
- Спека — в пакете своего кода (KT-TEST-1): для `commonMain` и `desktopMain` — в тестах JVM-цели (`desktopTest` при `jvm("desktop")`), для `androidMain` — в `androidHostTest`.

```text
// Разрешено — везде пакет com.example.notes
src/commonMain/kotlin/com/example/notes/NoteFormatter.kt
src/androidMain/kotlin/com/example/notes/NoteSharer.kt
src/desktopTest/kotlin/com/example/notes/NoteFormatterSpec.kt
src/androidHostTest/kotlin/com/example/notes/NoteSharerSpec.kt

// Запрещено — платформа в имени пакета
src/androidMain/kotlin/com/example/notes/android/NoteSharer.kt
```
````

- [x] 2. Запустить `grep -c '^### KT-NAME-' docs/code-style/kotlin/naming.md` — `12`: ID не пропущен и не повторён
- [x] 3. Коммит — «KT-NAME-12: в KMP-модуле пакет один во всех source set'ах»

### Задача 4: «Границы» в README
- Изменить: `README.md:29` — правила наших библиотек входят в банк

Тест: не применим — описание репозитория.

- [x] 1. Изменить раздел «Границы». Было:
```markdown
Особенностей конкретных проектов здесь нет. Они лежат в самих проектах.
```
стало:
```markdown
Особенностей конкретных проектов здесь нет. Они лежат в самих проектах.

Правила наших библиотек, общие для всех проектов на них, сюда входят: например, раскладка экрана на Strata —
[docs/architecture/strata/](docs/architecture/strata/README.md). Проект без такой библиотеки эти правила не читает.
```
- [x] 2. Запустить `ls docs/architecture/strata/README.md` — путь выведен: ссылка верна
- [x] 3. Коммит — «README: правила наших библиотек входят в банк»

### Приёмка
- [ ] Запустить `./gradlew :repo-checks:test --rerun` — `BUILD SUCCESSFUL`
- [ ] Что даёт этот PR — проверено: от строки BANK-11 по ссылкам открываются README раздела и `screen-layout.md`
- [ ] Крайние случаи обработаны: в `screen-layout.md` нет ссылок на старые ID `SCREEN-N` без префикса `STRATA-`, правила о KMP в нём нет
- [ ] Критерии цели из «Обзора» — по пунктам; сверку с исходником android-arch делает пользователь («После завершения»)

## Открыто
Нет.

## После завершения
- Ручная проверка смысла: сравнить `docs/architecture/strata/screen-layout.md` с `docs/project/screen-layout.md` репозитория android-arch. Ожидаемые отличия: ID, вводная строка со ссылками, исключения из `COM-PKG` в правилах 2 и 6, нет SCREEN-8, SCREEN-9 стало `STRATA-SCREEN-8`.
- После слияния: обновить плагин в android-arch и продолжить Nakulov/android-arch#146.

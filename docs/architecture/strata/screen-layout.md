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

Фича (своя или общая от контейнера), ViewModel, Router и View есть у каждого экрана, даже если внутри них пусто (STRATA-SCREEN-8). Остальные части — `handler/`, `mapper/`, `saving/`, `PreProcessor` и другие — заводятся, только когда нужны: пустых пакетов и файлов для них нет.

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
- Чужая Activity открывается маршрутом. Её `Route : ResultRoute` и результат `: NavigationResult` лежат в `router/` экрана, который её открывает. `ActivityResultContract` для маршрута лежит в модуле, который собирает экраны, и регистрируется там же: `activity<R, O>(contract)`.
- Формат `Intent` лежит в `router/` самой Activity: через него её Router отдаёт результат.

### STRATA-SCREEN-5. `Contract`, `Input` и `Result` — в отдельном `api`-модуле
Почему: вызывающий зависит от контракта, а не от экрана.
Проверка: ревью
- Модуль — `:<фича>-api`, пакеты — `api/` для `Contract` и `api/model/` для `Input` и `Result`. Отдельный модуль нужен и тогда, когда у экрана есть только `Result`.
- `Route` в `api` не входит.
- `ActivityResultContract` остаётся в корне фича-модуля: он ссылается на класс Activity.
- Исключение — результат чужой Activity: он лежит рядом с её маршрутом (STRATA-SCREEN-4). Это тип открывающего экрана, снаружи его не используют.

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
- ViewModel, Router и View тоже есть у каждого экрана, даже если внутри них пусто.
- Экран никуда не переходит — фича всё равно есть, Router — `NoNavigationRouter`.
- Экрану нечего делать — фича всё равно есть, пустая. Пример: Activity, которая только открывает первый экран. Логику ради фичи не придумывай, фичу ради краткости не убирай.

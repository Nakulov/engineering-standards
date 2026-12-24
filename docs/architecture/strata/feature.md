# Код фичи на Strata — STRATA-FEATURE

Формат правил — [README.md](README.md). Соглашения ядра Strata, которые не проверяет компилятор: что писать внутри фичи. Куда класть её файлы — [STRATA-SCREEN](screen-layout.md).

### STRATA-FEATURE-1. Наследник `Feature` только передаёт части в конструктор
Почему: логика живёт в `Actor`, `Reducer` и процессорах, там её проверяют отдельно; в наследнике ответственности смешались бы.
Проверка: detekt `FeatureOnlyPassesParts` (набор `strata`, артефакт `strata-detekt`); не подключён — ревью

```kotlin
// Запрещено
class ProductsFeature(
    private val actor: ProductsActor,
) : Feature<ProductsAction, ProductsState, ProductsEffect, ProductsNews>(
    initialState = ProductsState(),
    actor = actor,
    reducer = ProductsReducer,
) {

    init {
        accept(ProductsAction.Load)
    }
}

// Разрешено
class ProductsFeature(
    actor: ProductsActor,
) : Feature<ProductsAction, ProductsState, ProductsEffect, ProductsNews>(
    initialState = ProductsState(),
    actor = actor,
    reducer = ProductsReducer,
)
```
- Запрещено любое тело: поле, метод, `init`, вложенный класс, `companion object`. `val` и `var` в конструкторе — тоже.
- Приватные функции и константы рядом с классом разрешены.

### STRATA-FEATURE-2. У каждого действия ровно один маркер: `Wish` или `Internal`
Почему: действие без маркера нельзя отправить, а действие с двумя падает только при отправке — компилятор пропускает оба.
Проверка: detekt `SingleActionMarker` (набор `strata`, артефакт `strata-detekt`); не подключён — ревью

```kotlin
// Запрещено
sealed interface ProductsAction : Action {

    data object Load : ProductsAction, Wish, Internal

    data object Retry : ProductsAction
}

// Разрешено
sealed interface ProductsAction : Action {

    data object Load : ProductsAction, Wish

    data object Retry : ProductsAction, Internal
}
```
- `Wish` — действие приходит снаружи: от View или другого владельца. `Internal` — фича отправляет его себе сама, из процессора.
- Маркер можно получить через родителя: `sealed interface ProductsWish : ProductsAction, Wish`. У самих `interface`, `sealed` и `abstract` его может не быть.

### STRATA-FEATURE-3. Навигация — из `PreProcessor`, остальные реакции — из `PostProcessor`
Почему: Effect может и менять состояние, и вести на другой экран. Из `PostProcessor` новость уходит после записи состояния, и уходящий экран может успеть перерисоваться — видно мелькание.
Проверка: ревью

```kotlin
// Запрещено
postProcessor = { _, effect ->
    when (effect) {
        is ProductEffect.Closed -> listOf(Reaction.Out(news = ProductNavigation.Closed))
    }
}

// Разрешено
preProcessor = { _, effect ->
    when (effect) {
        is ProductEffect.Closed -> listOf(Reaction.Out(news = ProductNavigation.Closed))
    }
}
```
- `PreProcessor` — навигация (открыть, закрыть, вернуться) и реакции, которым нужно прежнее состояние.
- `PostProcessor` — события View (Snackbar), новости другим фичам, следующее действие (`Reaction.Next`) и реакции, которым нужно новое состояние.
- Навигации нужно новое состояние — остаётся `PostProcessor`.

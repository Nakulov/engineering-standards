# Классы, объекты, интерфейсы, константы — KT-CLASS

Формат правил и префиксы — [README.md](README.md).

### KT-CLASS-1. Приватная константа — на верхнем уровне файла, над классом
Почему: константа нужна только этому файлу — `companion object` ради неё не заводится, и она видна сразу при открытии файла.
Проверка: ревью
```kotlin
// Разрешено — файл AccountParser.kt
private const val ACCOUNT_ID = "id"

class AccountParser

// Запрещено
class AccountParser {

    private companion object {

        const val ACCOUNT_ID = "id"
    }
}
```

### KT-CLASS-2. Публичная константа — в `companion object`
Почему: константа читается через имя класса (`AccountParser.ACCOUNT_ID`) — видно, к чему она относится.
Проверка: ревью
```kotlin
// Разрешено
class AccountParser {

    companion object {

        const val ACCOUNT_ID = "id"
    }
}

// Запрещено — файл AccountParser.kt
const val ACCOUNT_ID = "id"

class AccountParser
```

### KT-CLASS-3. Значение, которое встречается больше одного раза, — в константу
Почему: одно значение в двух местах расходится при первой же правке одного из них.
Проверка: detekt `MagicNumber` (числа) + ревью
Для пустой строки константа не нужна: `""` и так однозначна.
Число строже: `MagicNumber` ловит и одиночное. Без константы проходят только -1, 0, 1, 2 и число в именованном аргументе (`number = 13`); число внутри `listOf(…)` или `byteArrayOf(…)` к именованному аргументу не относится.

```kotlin
// Разрешено
private const val ACCOUNT_ID = "id"

fun parse(json: JsonObject): String {
    return json.getString(ACCOUNT_ID)
}

fun write(json: JsonObject, id: String) {
    json.put(ACCOUNT_ID, id)
}

// Запрещено
fun parse(json: JsonObject): String {
    return json.getString("id")
}

fun write(json: JsonObject, id: String) {
    json.put("id", id)
}

private const val EMPTY = ""
```

### KT-CLASS-4. `companion object` — первым в теле класса
Почему: константы и фабрики класса видны сразу при открытии файла.
Проверка: ревью (detekt `ClassOrdering` не подходит — ставит `companion object` в конец)
Объявление класса, пустая строка (KT-FMT-3), `companion object`.

```kotlin
// Разрешено
class AccountParser {

    companion object {

        const val ACCOUNT_ID = "id"
    }

    val format: String = "json"
}

// Запрещено
class AccountParser {

    val format: String = "json"

    companion object {

        const val ACCOUNT_ID = "id"
    }
}
```

### KT-CLASS-5. Порядок тела класса
Почему: класс читается сверху вниз одинаково в любом файле — нужное находится без поиска.
Проверка: ревью
0. `companion object` (KT-CLASS-4).
1. Неизменяемые публичные свойства (`val`).
2. Изменяемые публичные свойства (`var`).
3. Неизменяемые приватные свойства.
4. Изменяемые приватные свойства.
5. Блоки `init`.
6. Абстрактные функции.
7. Функции `override`.
8. Публичные функции.
9. Приватные функции.

Вложенных классов в теле нет — KT-CLASS-9.

`internal` и `protected` идут вместе с публичными. Внутри одной группы функция стоит ближе к месту первого использования.

```kotlin
// Разрешено
interface Bar {

    fun barFun()
}

abstract class Foo : Bar {

    companion object {

        const val DEFAULT_ID = "default"
    }

    val globalId: String = DEFAULT_ID
    val globalAccountId: String = DEFAULT_ID

    var globalMutableId: String = DEFAULT_ID
    var globalMutableAccountId: String = DEFAULT_ID

    private val internalId: String = DEFAULT_ID
    private val internalAccountId: String = DEFAULT_ID

    private var internalMutableId: String = DEFAULT_ID
    private var internalMutableAccountId: String = DEFAULT_ID

    init {
        // …
    }

    abstract fun fooAbstractFun1()

    abstract fun fooAbstractFun2()

    override fun barFun() {
        // …
    }

    fun globalFooFun1() {
        // …
    }

    fun globalFooFun2() {
        internalFooFun1()
        internalFooFun2()
    }

    private fun internalFooFun1() {
        // …
    }

    private fun internalFooFun2() {
        // …
    }
}
```

### KT-CLASS-6. Класс только для своего модуля — `internal`
Почему: что не нужно снаружи, не становится API модуля и меняется без оглядки на других.
Проверка: ревью
```kotlin
// Разрешено
internal class Foo

// Запрещено — Foo используется только внутри модуля
class Foo
```

### KT-CLASS-7. Nullable-поле data-класса — в конце и со значением `= null`
Почему: обязательные поля идут первыми, а при создании необязательные можно не перечислять.
Проверка: ревью
```kotlin
// Разрешено
data class Foo(
    val property1: String,
    val property2: String,
    val property3: String? = null,
)

// Запрещено
data class Foo(
    val property3: String?,
    val property1: String,
    val property2: String,
)
```

### KT-CLASS-8. Data-класс создаётся с именами всех аргументов
Почему: при перестановке полей одного типа вызов по позициям молча меняет значения местами.
Проверка: ревью
Правило строже KT-FUN-5 («больше трёх аргументов — все с именами»): для data-класса имена нужны всегда.

```kotlin
// Разрешено
val foo = Foo(
    property1 = "value1",
    property2 = "value2",
    property3 = "value3",
)

val foo = Foo(
    property1 = "value1",
    property2 = "value2",
)

// Запрещено
val foo = Foo("value1", "value2")
```

### KT-CLASS-9. Вложенные классы запрещены
Почему: вложенный класс — вторая декларация в файле, его не найти по имени файла (KT-NAME-3).
Проверка: ревью

Исключения: `companion object` (KT-CLASS-4) и наследники `sealed`-класса или интерфейса (KT-NAME-3).

```kotlin
// Запрещено
class Account {

    class Address
}

// Разрешено — файл Address.kt
class Address

// Разрешено — наследники sealed внутри него
sealed interface DrawingState {

    data object Idle : DrawingState
}
```

### KT-CLASS-10. Класс — не больше 250 строк
Почему: осознанное ограничение ради чистоты и читаемости — длинный класс обычно совмещает несколько ответственностей, его трудно понять целиком.
Проверка: detekt `LargeClass`

Класс больше — признак нескольких ответственностей: делите по ним, а не по строкам.

### KT-CLASS-11. Поле и константа `enum` сериализуемого класса — с `@SerialName`
Почему: без аннотации ключ JSON — имя свойства в Kotlin, и переименование свойства молча меняет формат обмена; тесты формата (KT-KIT-10) ловят это, только если у модели есть образец.
Проверка: detekt `RequiredSerialName` (своё правило)

Правило — по аннотации `@Serializable`, а не по суффиксу (KT-NAME-4): `Response`, `Request`, `Dto` и модели без суффикса. `@SerialName` нужна параметру основного конструктора, свойству тела с полем хранения, свойству со своим сериализатором `@Serializable(with = …)` и константе `enum`. Не нужна свойству с `@Transient`, свойству без поля хранения (`get() = …`, делегат `by …`), абстрактному свойству (`abstract val` в `sealed class`, свойство `interface`: `@SerialName` ставится у переопределения) и классу со своим сериализатором `@Serializable(with = …)` на классе. Ключ пишется, даже если совпадает с именем свойства.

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

### KT-CLASS-12. Сериализатор — `serializer<T>()`, не сгенерированный `X.serializer()`
Почему: `X.serializer()` создаёт плагин компилятора kotlinx.serialization, а анализ detekt идёт без него: вызов не разрешается, и на этой строке и дальше по цепочке молча не работают правила, которым нужны типы (`NamedArguments`, `NamedLiteralArgument`). `serializer<T>()` — функция библиотеки: анализ её видит, а при сборке плагин компилятора подставляет тот же сгенерированный сериализатор, без рефлексии.
Проверка: detekt `ReifiedSerializer` (своё правило)

Обёртки сворачиваются в тип: `ListSerializer(X.serializer())` → `serializer<List<X>>()`. Правило — и для сериализаторов библиотеки: `serializer<JsonElement>()`, `serializer<String>()`. Исключение — полиморфный корень, которому `serializer<T>()` не даёт нужного правила (`@Contextual`, `@file:UseSerializers`): объект-сериализатор передаётся явно (KT-KIT-12), правило его не ловит.

```kotlin
// Разрешено
private val ITEM_PAGES = serializer<List<GraphqlResponse<IssueItemsDto>>>()
val user = json.decodeFromString(serializer<UserDto>(), text)

// Запрещено — анализ detekt не разрешает сгенерированный метод
private val ITEM_PAGES = ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))
val user = json.decodeFromString(UserDto.serializer(), text)
```

### KT-CLASS-13. Класс, объект, интерфейс и файл — не больше 20 функций
Почему: осознанное ограничение ради чистоты и читаемости — функций больше обычно у класса с несколькими ответственностями; 20 не дробит классы с мелкими функциями, а длину класса держит KT-CLASS-10. Файл ограничен тоже: функции верхнего уровня под KT-CLASS-10 не попадают.
Проверка: detekt `TooManyFunctions`; тесты не проверяются — в файле данных спеки функция `make…` на каждый контекст (KT-TEST-4)

Функций больше — делите по ответственностям, как в KT-CLASS-10, а не по счёту. Enum не входит: его порог — по умолчанию detekt, 11 функций.

```kotlin
// Запрещено — 21 функция: чтение, запись и отчёт в одном классе
class Orders(
    private val storage: Storage,
) {

    fun find(id: String): Order { /* … */ }
    fun findAll(): List<Order> { /* … */ }
    // … ещё 8 функций чтения
    fun save(order: Order) { /* … */ }
    // … ещё 8 функций записи
    fun report(): Report { /* … */ }
    fun reportCsv(): String { /* … */ }
}

// Разрешено — по классу на ответственность
class OrderReader(
    private val storage: Storage,
) {

    fun find(id: String): Order { /* … */ }
    // …
}

class OrderWriter(
    private val storage: Storage,
) {

    fun save(order: Order) { /* … */ }
    // …
}

class OrderReport(
    private val reader: OrderReader,
) {

    fun report(): Report { /* … */ }
    // …
}
```

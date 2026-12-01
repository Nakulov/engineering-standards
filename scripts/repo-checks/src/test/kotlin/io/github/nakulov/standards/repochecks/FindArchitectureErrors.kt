package io.github.nakulov.standards.repochecks

private const val ARCHITECTURE = "scripts/ARCHITECTURE.md"
private const val SETTINGS_FILE = "modules.settings.gradle.kts"

// Строка таблицы модулей `| `:модуль` | назначение | модули | библиотеки |`: группа 1 — имя модуля, 2 и 3 — ячейки
// зависимостей.
private const val ROW_PATTERN = "^\\| `:([a-z-]+)` \\|[^|]*\\|([^|]*)\\|([^|]*)\\|$"

// Код в обратных кавычках ячейки: группа 1 — `:модуль` или `libs.<имя>`.
private const val CODE_PATTERN = "`([^`]+)`"

// include("модуль") или includeModule(name = "модуль") в modules.settings.gradle.kts: группа 1 — имя модуля.
// include(name) в теле includeModule — без кавычек и не совпадает.
private const val INCLUDE_PATTERN = "include(?:Module)?\\((?:name = )?\"([a-z-]+)\"\\)"

// Зависимость implementation, api или ksp: группа 1 — имя модуля из projects.<имя>, группа 2 — `libs.<имя>`.
// testImplementation — другое слово (заглавная I) и не совпадает.
private const val DEPENDENCY_PATTERN =
    "\\b(?:implementation|api|ksp)\\((?:projects\\.([a-zA-Z]+)|(libs\\.[a-z.]+))\\)"

// Заглавная буква в имени модуля из projects.<имя>: Gradle пишет repo-checks как repoChecks.
private const val CAPITAL_PATTERN = "[A-Z]"

// Ошибки таблицы модулей scripts/ARCHITECTURE.md против сборки: модуль только в modules.settings.gradle.kts или
// только в таблице; зависимость модуля только в его build.gradle.kts ([builds]: путь модуля → текст сборки) или
// только в таблице. Порядок: модули без строки — по modules.settings.gradle.kts, строки без модуля — по таблице,
// затем зависимости модулей по modules.settings.gradle.kts — сначала из сборки, потом из таблицы.
fun findArchitectureErrors(
    architecture: String,
    settings: String,
    builds: Map<String, String>,
): List<String> {
    val table = parseModuleTable(architecture)
    val modules = Regex(pattern = INCLUDE_PATTERN).findAll(input = settings)
        .map { match -> ":${match.groupValues[1]}" }
        .toList()
    val modulesWithoutRow = modules.filterNot { module -> module in table }
        .map { module -> "модуль $module есть в $SETTINGS_FILE, нет в $ARCHITECTURE" }
    val rowsWithoutModule = table.keys
        .filterNot { module -> module in modules }
        .map { module -> "модуль $module есть в $ARCHITECTURE, нет в $SETTINGS_FILE" }
    val dependencyErrors = modules.filter { module -> module in table }
        .flatMap { module ->
            findDependencyErrors(
                module = module,
                documented = table.getValue(module),
                build = builds[module].orEmpty(),
            )
        }
    return modulesWithoutRow + rowsWithoutModule + dependencyErrors
}

// Таблица модулей: путь модуля → коды ячеек «Модули» и «Библиотеки».
private fun parseModuleTable(architecture: String): Map<String, List<String>> {
    return Regex(pattern = ROW_PATTERN, option = RegexOption.MULTILINE).findAll(input = architecture)
        .associate { match ->
            val (name, modulesCell, librariesCell) = match.destructured
            ":$name" to findCodes(modulesCell + librariesCell)
        }
}

private fun findCodes(cells: String): List<String> {
    return Regex(pattern = CODE_PATTERN).findAll(input = cells)
        .map { match -> match.groupValues[1] }
        .toList()
}

private fun findDependencyErrors(
    module: String,
    documented: List<String>,
    build: String,
): List<String> {
    val built = Regex(pattern = DEPENDENCY_PATTERN).findAll(input = build)
        .map { match ->
            val accessor = match.groupValues[1]
            if (accessor.isEmpty()) {
                match.groupValues[2]
            } else {
                toModulePath(accessor)
            }
        }
        .distinct()
        .toList()
    val undocumented = built.filterNot { dependency -> dependency in documented }
        .map { dependency -> "$module зависит от $dependency в сборке, нет в $ARCHITECTURE" }
    val unbuilt = documented.filterNot { dependency -> dependency in built }
        .map { dependency -> "$module зависит от $dependency в $ARCHITECTURE, нет в сборке" }
    return undocumented + unbuilt
}

// Путь модуля из имени в projects.<имя>: repoChecks → :repo-checks (KT-NAME-1).
private fun toModulePath(accessor: String): String {
    val name = Regex(pattern = CAPITAL_PATTERN).replace(input = accessor) { capital ->
        "-${capital.value.lowercase()}"
    }
    return ":$name"
}

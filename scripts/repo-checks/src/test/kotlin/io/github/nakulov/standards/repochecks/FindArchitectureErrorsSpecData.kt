package io.github.nakulov.standards.repochecks

const val MODULE_TABLE = "| Модуль | Назначение | Модули | Библиотеки |\n" +
    "|--------|------------|--------|------------|\n" +
    "| `:adapters` | внешний мир | — | — |\n" +
    "| `:core` | ядро | — | — |\n" +
    "| `:app` | команды | `:core` | `libs.dagger`, `libs.dagger.compiler` |\n"
const val MODULE_TABLE_WITHOUT_CORE = "| Модуль | Назначение | Модули | Библиотеки |\n" +
    "|--------|------------|--------|------------|\n" +
    "| `:adapters` | внешний мир | — | — |\n" +
    "| `:app` | команды | `:core` | `libs.dagger`, `libs.dagger.compiler` |\n"
const val SETTINGS = "include(\"adapters\")\nincludeModule(name = \"core\")\nincludeModule(name = \"app\")\n"
const val SETTINGS_WITHOUT_APP = "include(\"adapters\")\nincludeModule(name = \"core\")\n"
const val ADAPTERS_BUILD = "plugins {\n    alias(libs.plugins.standards.kotlin)\n}\n"
const val CORE_BUILD = "dependencies {\n    testImplementation(libs.kotestkit)\n}\n"
const val APP_BUILD = "dependencies {\n" +
    "    implementation(projects.core)\n" +
    "    implementation(libs.dagger)\n" +
    "    ksp(libs.dagger.compiler)\n" +
    "}\n"
const val APP_BUILD_WITH_REPO_CHECKS = "dependencies {\n" +
    "    implementation(projects.core)\n" +
    "    implementation(projects.repoChecks)\n" +
    "    implementation(libs.dagger)\n" +
    "    ksp(libs.dagger.compiler)\n" +
    "}\n"
const val APP_BUILD_WITHOUT_DAGGER_COMPILER = "dependencies {\n" +
    "    implementation(projects.core)\n" +
    "    implementation(libs.dagger)\n" +
    "}\n"
const val CORE_WITHOUT_ROW_ERROR = "модуль :core есть в modules.settings.gradle.kts, нет в scripts/ARCHITECTURE.md"
const val APP_WITHOUT_INCLUDE_ERROR = "модуль :app есть в scripts/ARCHITECTURE.md, нет в modules.settings.gradle.kts"
const val UNDOCUMENTED_REPO_CHECKS_ERROR = ":app зависит от :repo-checks в сборке, нет в scripts/ARCHITECTURE.md"
const val UNBUILT_CORE_ERROR = ":app зависит от :core в scripts/ARCHITECTURE.md, нет в сборке"
const val UNBUILT_DAGGER_ERROR = ":app зависит от libs.dagger в scripts/ARCHITECTURE.md, нет в сборке"
const val UNBUILT_DAGGER_COMPILER_ERROR = ":app зависит от libs.dagger.compiler в scripts/ARCHITECTURE.md, " +
    "нет в сборке"

fun makeBuilds(): Map<String, String> {
    return mapOf(
        ":adapters" to ADAPTERS_BUILD,
        ":core" to CORE_BUILD,
        ":app" to APP_BUILD,
    )
}

fun makeBuildsWithRepoChecks(): Map<String, String> {
    return mapOf(
        ":adapters" to ADAPTERS_BUILD,
        ":core" to CORE_BUILD,
        ":app" to APP_BUILD_WITH_REPO_CHECKS,
    )
}

fun makeBuildsWithoutDaggerCompiler(): Map<String, String> {
    return mapOf(
        ":adapters" to ADAPTERS_BUILD,
        ":core" to CORE_BUILD,
        ":app" to APP_BUILD_WITHOUT_DAGGER_COMPILER,
    )
}

fun makeBuildsWithoutApp(): Map<String, String> {
    return mapOf(":adapters" to ADAPTERS_BUILD, ":core" to CORE_BUILD)
}

fun makeCoreWithoutRowErrors(): List<String> {
    return listOf(CORE_WITHOUT_ROW_ERROR)
}

fun makeAppWithoutIncludeErrors(): List<String> {
    return listOf(APP_WITHOUT_INCLUDE_ERROR)
}

fun makeUndocumentedRepoChecksErrors(): List<String> {
    return listOf(UNDOCUMENTED_REPO_CHECKS_ERROR)
}

fun makeUnbuiltDaggerCompilerErrors(): List<String> {
    return listOf(UNBUILT_DAGGER_COMPILER_ERROR)
}

fun makeAppWithoutBuildErrors(): List<String> {
    return listOf(
        UNBUILT_CORE_ERROR,
        UNBUILT_DAGGER_ERROR,
        UNBUILT_DAGGER_COMPILER_ERROR,
    )
}

fun makeModuleErrors(): List<String> {
    return listOf(CORE_WITHOUT_ROW_ERROR, APP_WITHOUT_INCLUDE_ERROR)
}

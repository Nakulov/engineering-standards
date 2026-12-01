package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class FindArchitectureErrorsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "сборки: ${case.arg4.keys}" },
        case(
            arg1 = "таблица совпадает со сборкой, testImplementation не сверяется",
            arg2 = MODULE_TABLE,
            arg3 = SETTINGS,
            arg4 = makeBuilds(),
            arg5 = emptyList<String>(),
        ),
        case(
            arg1 = "модуль сборки без строки таблицы",
            arg2 = MODULE_TABLE_WITHOUT_CORE,
            arg3 = SETTINGS,
            arg4 = makeBuilds(),
            arg5 = makeCoreWithoutRowErrors(),
        ),
        case(
            arg1 = "строка таблицы без модуля сборки",
            arg2 = MODULE_TABLE,
            arg3 = SETTINGS_WITHOUT_APP,
            arg4 = makeBuilds(),
            arg5 = makeAppWithoutIncludeErrors(),
        ),
        case(
            arg1 = "зависимость сборки без таблицы, projects.repoChecks — модуль :repo-checks",
            arg2 = MODULE_TABLE,
            arg3 = SETTINGS,
            arg4 = makeBuildsWithRepoChecks(),
            arg5 = makeUndocumentedRepoChecksErrors(),
        ),
        case(
            arg1 = "библиотека ksp из таблицы без сборки",
            arg2 = MODULE_TABLE,
            arg3 = SETTINGS,
            arg4 = makeBuildsWithoutDaggerCompiler(),
            arg5 = makeUnbuiltDaggerCompilerErrors(),
        ),
        case(
            arg1 = "нет файла сборки модуля — все зависимости таблицы без сборки",
            arg2 = MODULE_TABLE,
            arg3 = SETTINGS,
            arg4 = makeBuildsWithoutApp(),
            arg5 = makeAppWithoutBuildErrors(),
        ),
        case(
            arg1 = "модуль без строки и строка без модуля — сначала по settings",
            arg2 = MODULE_TABLE_WITHOUT_CORE,
            arg3 = SETTINGS_WITHOUT_APP,
            arg4 = makeBuilds(),
            arg5 = makeModuleErrors(),
        ),
    ) { name, architecture, settings, builds, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            findArchitectureErrors(
                architecture = architecture,
                settings = settings,
                builds = builds,
            )
        }
    }

    // Вне стандарта: тест проверяет не функцию, а файлы репозитория — scripts/ARCHITECTURE.md против
    // modules.settings.gradle.kts и build.gradle.kts модулей: новый модуль или зависимость без строки иначе молча
    // расходятся с документом.
    shouldReturnTest(
        emptyList<String>(),
        options = TestOptions(name = "таблица модулей репозитория совпадает со сборкой"),
    ) {
        findRepoArchitectureErrors()
    }
})

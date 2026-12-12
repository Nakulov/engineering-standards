package io.github.nakulov.standards.gradle

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.io.File

private const val FIXTURES = "standards.fixtures"
private const val CHECK = "check"
private const val CHECK_PATH = ":check"
private const val RERUN_TASKS = "--rerun-tasks"

// Исключение KT-TEST-6: вывод Gradle — сотни строк с абсолютным путём образца; тест сравнивает только строки
// с [mark] без пути. Образцы задач 9 и 10 используют её же: находка detekt, ошибка конфигурации, порог Kover.
internal fun findFailedCheckLines(fixture: String, mark: String): List<String> {
    val project = File(System.getProperty(FIXTURES), fixture)
    val result = checkRunner(project).buildAndFail()
    return result.output
        .lines()
        .filter { line -> mark in line }
        .map { line -> line.replace(project.absolutePath, newValue = "") }
}

// Чистый образец: build() роняет тест с выводом Gradle, если check упал.
internal fun findCheckOutcome(fixture: String): TaskOutcome? {
    val project = File(System.getProperty(FIXTURES), fixture)
    return checkRunner(project).build().task(CHECK_PATH)?.outcome
}

// Исключение KT-TEST-6: исходы задач — в результате прогона TestKit; тест сравнивает исходы нужных задач списком,
// null — задачи нет в графе check.
internal fun findCheckOutcomes(fixture: String, paths: List<String>): List<TaskOutcome?> {
    val project = File(System.getProperty(FIXTURES), fixture)
    val result = checkRunner(project).build()
    return paths.map { path -> result.task(path)?.outcome }
}

// --rerun-tasks: TestKit собирает образец на месте, build/ остаётся от прошлого прогона — без флага задачи
// образца UP_TO_DATE и исходы SUCCESS в тестах не сходятся.
private fun checkRunner(project: File): GradleRunner {
    return GradleRunner.create()
        .withProjectDir(project)
        .withPluginClasspath()
        .withArguments(CHECK, RERUN_TASKS)
}

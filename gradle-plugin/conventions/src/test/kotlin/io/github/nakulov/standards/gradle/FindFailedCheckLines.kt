package io.github.nakulov.standards.gradle

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.io.File
import kotlin.io.path.createTempDirectory

private const val BASELINE_PREFIX = "detekt-baseline"
private const val FIXTURES = "standards.fixtures"
private const val CHECK = "check"
private const val CHECK_PATH = ":check"
private const val RERUN_TASKS = "--rerun-tasks"

// Исключение KT-TEST-6: вывод Gradle — сотни строк с абсолютным путём образца; тест сравнивает только строки
// с [mark] без пути. Образцы задач 9 и 10 используют её же: находка detekt, ошибка конфигурации, порог Kover.
internal fun findFailedCheckLines(fixture: String, mark: String): List<String> {
    val project = File(System.getProperty(FIXTURES), fixture)
    val result = createRunner(project, CHECK).buildAndFail()
    return result.output
        .lines()
        .filter { line -> mark in line }
        .map { line -> line.replace(project.absolutePath, newValue = "") }
}

// Чистый образец: build() роняет тест с выводом Gradle, если check упал.
internal fun findCheckOutcome(fixture: String): TaskOutcome? {
    val project = File(System.getProperty(FIXTURES), fixture)
    return createRunner(project, CHECK).build().task(CHECK_PATH)?.outcome
}

// Исключение KT-TEST-6: исходы задач — в результате прогона TestKit; тест сравнивает исходы нужных задач списком,
// null — задачи нет в графе check.
internal fun findCheckOutcomes(fixture: String, paths: List<String>): List<TaskOutcome?> {
    val project = File(System.getProperty(FIXTURES), fixture)
    val result = createRunner(project, CHECK).build()
    return paths.map { path -> result.task(path)?.outcome }
}

// Исключение KT-TEST-6: задача пишет бейзлайн в папку проекта — образец копируется во временную папку, чтобы
// не менять исходники теста; бейзлайны образца в копии удаляются, и тест сравнивает имена созданных задачей файлов.
internal fun findCreatedBaselines(fixture: String, task: String): List<String> {
    val project = createTempDirectory(prefix = fixture).toFile()
    File(System.getProperty(FIXTURES), fixture).copyRecursively(target = project)
    project.listFiles()
        .orEmpty()
        .filter { file -> file.name.startsWith(BASELINE_PREFIX) }
        .forEach { file -> file.delete() }
    try {
        createRunner(project, task).build()
        return project.listFiles()
            .orEmpty()
            .map { file -> file.name }
            .filter { name -> name.startsWith(BASELINE_PREFIX) }
            .sorted()
    } finally {
        project.deleteRecursively()
    }
}

// --rerun-tasks: TestKit собирает образец на месте, build/ остаётся от прошлого прогона — без флага задачи
// образца UP_TO_DATE и исходы SUCCESS в тестах не сходятся.
private fun createRunner(project: File, task: String): GradleRunner {
    return GradleRunner.create()
        .withProjectDir(project)
        .withPluginClasspath()
        .withArguments(task, RERUN_TASKS)
}

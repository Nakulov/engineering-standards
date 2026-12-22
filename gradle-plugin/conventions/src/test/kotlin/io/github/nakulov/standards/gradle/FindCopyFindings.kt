package io.github.nakulov.standards.gradle

private const val FINDING_MARK = ".kt:"

// Исключение KT-TEST-6: находки detekt — строки «.kt:» вывода Gradle на копии образца (copyFixture), без её пути;
// копия удаляется и после упавшего прогона.
internal fun findCopyFindings(fixture: String, task: String): List<String> {
    val project = copyFixture(fixture)
    try {
        return createRunner(project, task).buildAndFail()
            .output
            .lines()
            .filter { line -> FINDING_MARK in line }
            .map { line -> line.replace(project.path, newValue = "") }
    } finally {
        project.deleteRecursively()
    }
}

package io.github.nakulov.standards.gradle

import org.gradle.testkit.runner.TaskOutcome

// Исключение KT-TEST-6: исход одной задачи — в результате прогона TestKit на копии образца (copyFixture);
// копия удаляется и после упавшего прогона.
internal fun findCopyTaskOutcome(fixture: String, task: String): TaskOutcome? {
    val project = copyFixture(fixture)
    try {
        return createRunner(project, task).build()
            .task(":$task")
            ?.outcome
    } finally {
        project.deleteRecursively()
    }
}

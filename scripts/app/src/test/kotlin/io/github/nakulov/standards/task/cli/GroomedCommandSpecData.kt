package io.github.nakulov.standards.task.cli

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status
import java.nio.file.Path

const val COMMAND_DIRECTORY = "/work"
const val GROOMED_COMMAND_ISSUE = 205
const val GROOMED_COMMAND_NOTE = "#205 уже в «Groomed»"

// Папка -C команд groomed и plan: путь Jimfs — команда только передаёт его в граф и разрешает от него пути.
fun makeCommandDirectory(): Path {
    return Jimfs.newFileSystem(Configuration.unix())
        .getPath(COMMAND_DIRECTORY)
}

fun makeGroomedArgs(): List<String> {
    return listOf(element = "205")
}

fun makeNoGroomedArgs(): List<String> {
    return emptyList()
}

fun makeWordGroomedArgs(): List<String> {
    return listOf(element = "abc")
}

fun makeExtraGroomedArgs(): List<String> {
    return listOf("205", "206")
}

// Задача уже в Groomed: решение — заметка без действий, исполнитель не нужен.
fun makeGroomedCommandTask(): TaskFacts {
    return TaskFacts(
        number = GROOMED_COMMAND_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

package io.github.nakulov.standards.setup

import java.io.File
import java.nio.file.Files

// Общие данные спек старых шагов setup и проверок плагина: режимы, папку проекта и строку сбоя берут их спеки
// (LabelsSpec, PluginSettingsSpec, FindRuffOutput и другие); своей спеки у Setup больше нет.
fun makeCheckMode(): Setup.Mode {
    return Setup.Mode(apply = false, confirmed = false)
}

fun makeApplyMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = false)
}

fun makeConfirmedMode(): Setup.Mode {
    return Setup.Mode(apply = true, confirmed = true)
}

fun makeCrashMessage(): String {
    return "сбой скрипта: java.lang.IllegalStateException: нет ответа — подробности: TASK_DEBUG=1"
}

/** Пустая папка проекта в `build/` модуля. */
fun makeProjectRoot(): File {
    val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "setup")
    base.mkdirs()
    return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ "project")
        .toFile()
}

package io.github.nakulov.standards.setup

// Общие данные спек старых шагов setup: режимы и строку сбоя берут их спеки (PythonConfigSpec, StandardCopiesSpec и
// другие); своей спеки у Setup больше нет.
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

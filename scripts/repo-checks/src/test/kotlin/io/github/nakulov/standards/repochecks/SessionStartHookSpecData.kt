package io.github.nakulov.standards.repochecks

import java.io.File
import java.nio.file.Files

// Пустая папка в кеше тестов модуля.
fun makeTempDir(prefix: String): File {
    val base = RepoRoot.cache
        .resolve(/* other = */ "plugin")
        .toFile()
    base.mkdirs()
    return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ prefix)
        .toFile()
}

// Копия hooks/session-start в новой папке плагина и правила — имя файла → текст; пусто — без папки rules/.
fun makeHookPlugin(rules: Map<String, String>): File {
    val plugin = makeTempDir(prefix = "plugin")
    val hook = File(plugin, /* child = */ "hooks/session-start")
    RepoRoot.path
        .resolve(/* other = */ "hooks/session-start")
        .toFile()
        .copyTo(target = hook)
    hook.setExecutable(/* executable = */ true)
    rules.forEach { (name, text) ->
        val rule = File(plugin, /* child = */ "rules/$name")
        rule.parentFile
            .mkdirs()
        rule.writeText(text)
    }
    return plugin
}

// Домашняя папка с заглушкой установленного task: печатает аргументы и выходит с кодом [code].
fun makeInstalledHome(code: Int): File {
    val home = makeTempDir(prefix = "home")
    val task = File(home, /* child = */ ".local/share/engineering-standards/task/bin/task")
    task.parentFile
        .mkdirs()
    task.writeText(text = "#!/bin/sh\necho \"task \$*\"\nexit $code\n")
    task.setExecutable(/* executable = */ true)
    return home
}

fun makeRootLine(plugin: File): String {
    return "Корень плагина: `${plugin.path}`\n"
}

fun makeUpdatedRun(plugin: File): HookRun {
    return HookRun(
        code = 0,
        out = makeRootLine(plugin) + "Правило А\n\nПравило Б\n\n",
        err = "task update\n",
    )
}

fun makeUpdateFailedRun(plugin: File): HookRun {
    val err = "task update\nengineering-standards: task не обновлён — подробности выше\n"
    return HookRun(
        code = 0,
        out = makeRootLine(plugin) + "Правило А\n\nПравило Б\n\n",
        err = err,
    )
}

fun makeNotInstalledRun(plugin: File): HookRun {
    val hint = "`task` не установлен — ./gradlew -p ${plugin.path} :app:installDist, затем " +
        "~/.local/share/engineering-standards/task/bin/task setup\n"
    return HookRun(
        code = 0,
        out = hint + makeRootLine(plugin),
        err = "",
    )
}

// Запуск хука с домашней папкой [home]: установленный task хук ищет в ней.
fun makeHookRun(plugin: File, home: File): HookRun {
    val builder = ProcessBuilder(File(plugin, /* child = */ "hooks/session-start").path)
        .directory(home)
    builder.environment()["HOME"] = home.path
    val process = builder.start()
    process.outputStream
        .close()
    val out = process.inputStream
        .bufferedReader()
        .readText()
    val err = process.errorStream
        .bufferedReader()
        .readText()
    return HookRun(
        code = process.waitFor(),
        out = out,
        err = err,
    )
}

package io.github.nakulov.standards.task.cli

import java.io.File

/**
 * Корень шаблонов плагина: [environment] (`TASK_PLUGIN_ROOT` старого запускателя `scripts/task`), иначе папка
 * установки — [jar] программы лежит в её `lib/`, шаблоны — в её `templates/`.
 */
fun findPluginRoot(environment: String?, jar: String): String {
    if (environment != null) {
        return environment
    }
    return File(jar).parentFile
        .parent
}

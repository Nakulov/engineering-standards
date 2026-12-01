package io.github.nakulov.standards.task.cli

import java.io.File

/**
 * Корень шаблонов плагина — папка установки task: [jar] программы лежит в её `lib/`, шаблоны — в её `templates/`.
 */
fun findPluginRoot(jar: String): String {
    return File(jar).parentFile
        .parent
}

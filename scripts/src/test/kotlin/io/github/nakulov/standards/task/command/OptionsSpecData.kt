package io.github.nakulov.standards.task.command

import java.io.File

const val BODY_RESOURCE = "pr/body.md"

/** Путь к образцу текста PR из `src/test/resources`. */
fun makeBodyPath(): String {
    return File(checkNotNull(Thread.currentThread().contextClassLoader.getResource(BODY_RESOURCE)).toURI()).path
}

fun makeBodyText(): String {
    return File(makeBodyPath()).readText()
}

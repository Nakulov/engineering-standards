package io.github.nakulov.standards.repochecks

import java.io.File

// Исключение KT-TEST-6: проверки плагина FindRuffOutput и FindPytestFailure запускают настоящие ruff и pytest — им
// нужен проект на диске, подменить его интерфейсом нельзя.
fun writeProjectFile(
    root: File,
    path: String,
    text: String,
) {
    val file = File(root, path)
    file.parentFile
        .mkdirs()
    file.writeText(text)
}

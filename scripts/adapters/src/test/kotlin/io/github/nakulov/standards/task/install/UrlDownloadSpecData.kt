package io.github.nakulov.standards.task.install

const val DOWNLOAD_TOKEN = "ghp_test"
const val MISSING_URL = "file:/nonexistent/engineering-standards/missing.zip"
const val NO_ACCESS_MESSAGE =
    "нет ответа или доступа к GitHub Packages — проверьте сеть; доступ: gh auth refresh -s read:packages"

// Образец — ресурс тестов: файл есть на диске до запуска, тест его не создаёт.
fun makeSampleUrl(): String {
    return UrlDownload::class.java
        .getResource(/* name = */ "/download/sample.txt")
        .toString()
}

// Содержимое download/sample.txt — «sample» и перевод строки.
fun makeSampleBytes(): ByteArray {
    return "sample\n".toByteArray()
}

// Текст по адресу jar: — не архив: чтение падает ZipException — сбой, а не «нет файла».
fun makeBrokenArchiveUrl(): String {
    return "jar:${makeSampleUrl()}!/entry"
}

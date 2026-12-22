package io.github.nakulov.standards.gradle

import java.io.File
import kotlin.io.path.createTempDirectory

// Исключение KT-TEST-6: образец копируется во временную папку — прогон не меняет исходники теста, а путь образца
// в репозитории (src/test/fixtures) сам подходит под маску тестов.
// canonicalFile: в macOS временная папка — ссылка, а в находках detekt — настоящий путь.
internal fun copyFixture(fixture: String): File {
    val project = createTempDirectory(prefix = fixture).toFile()
        .canonicalFile
    File(System.getProperty(FIXTURES), fixture).copyRecursively(target = project)
    return project
}

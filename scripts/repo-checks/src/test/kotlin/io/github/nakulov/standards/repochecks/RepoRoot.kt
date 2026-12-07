package io.github.nakulov.standards.repochecks

import java.nio.file.Path
import kotlin.io.path.Path

// Вне стандарта: корень репозитория и папка временных файлов — из свойств теста task.repoRoot и task.cache
// (scripts/repo-checks/build.gradle.kts); единственное место модуля с System, спеки читают файлы от него.
object RepoRoot {

    val path: Path = Path(System.getProperty(/* key = */ "task.repoRoot"))
    val cache: Path = Path(System.getProperty(/* key = */ "task.cache"))
}

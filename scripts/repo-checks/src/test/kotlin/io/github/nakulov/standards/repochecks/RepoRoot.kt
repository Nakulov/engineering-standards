package io.github.nakulov.standards.repochecks

import java.nio.file.Path
import kotlin.io.path.Path

// Вне стандарта: корень репозитория — из свойства теста task.repoRoot (scripts/repo-checks/build.gradle.kts);
// единственное место модуля с System, спеки читают файлы от него через Path.
object RepoRoot {

    val path: Path = Path(System.getProperty(/* key = */ "task.repoRoot"))
}

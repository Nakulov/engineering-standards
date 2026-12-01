package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StandardRepositorySpec : BehaviorSpec({
    val fileSystem = makeRepositoriesFileSystem()

    withGivens(
        nameFn = { case -> "репозиторий стандарта для папки ${case.arg1}" },
        case(arg1 = STANDARD_ROOT, arg2 = fileSystem.getPath(STANDARD_ROOT)),
        case(arg1 = "$STANDARD_ROOT/scripts/src", arg2 = fileSystem.getPath(STANDARD_ROOT)),
        case(arg1 = OTHER_PLUGIN_ROOT, arg2 = null),
        case(arg1 = PLAIN_PROJECT, arg2 = null),
    ) { directory, expected ->
        shouldReturnTest(expected) {
            findStandardRepository(fileSystem.getPath(directory))
        }
    }
})

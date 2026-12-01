package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import kotlin.io.path.readSymbolicLink
import kotlin.io.path.readText

class TaskLinkSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeLinkFileSystem()

    withGivens(
        nameFn = { case -> "ссылка task: ${case.arg1}" },
        case(
            arg1 = "task не установлен",
            arg2 = { makeNotInstalledHome(fileSystem) },
            arg3 = makeApplyMode(),
            arg4 = makeLinkFinding(Finding.Status.NOTE, NOT_INSTALLED_TEXT),
        ),
        case(
            arg1 = "ссылки нет, setup",
            arg2 = { makeInstalledHome(fileSystem) },
            arg3 = makeApplyMode(),
            arg4 = makeLinkFinding(Finding.Status.FIXED, LINK_ADDED_TEXT),
        ),
        case(
            arg1 = "ссылки нет, --check",
            arg2 = { makeInstalledHome(fileSystem) },
            arg3 = makeCheckMode(),
            arg4 = makeLinkFinding(Finding.Status.NOTE, NO_LINK_TEXT),
        ),
        case(
            arg1 = "ссылка на установку",
            arg2 = { makeLinkedHome(fileSystem) },
            arg3 = makeCheckMode(),
            arg4 = makeLinkFinding(Finding.Status.OK, LINKED_TEXT),
        ),
        case(
            arg1 = "обёртка прошлой версии, --check",
            arg2 = { makeOldWrapperHome(fileSystem) },
            arg3 = makeCheckMode(),
            arg4 = makeLinkFinding(Finding.Status.DEVIATION, OLD_WRAPPER_TEXT),
        ),
        case(
            arg1 = "обёртка прошлой версии, setup",
            arg2 = { makeOldWrapperHome(fileSystem) },
            arg3 = makeApplyMode(),
            arg4 = makeLinkFinding(Finding.Status.FIXED, WRAPPER_REPLACED_TEXT),
        ),
        case(
            arg1 = "чужой task",
            arg2 = { makeForeignTaskHome(fileSystem) },
            arg3 = makeApplyMode(),
            arg4 = makeLinkFinding(Finding.Status.NOTE, FOREIGN_TEXT),
        ),
        case(
            arg1 = "чужая ссылка",
            arg2 = { makeForeignLinkHome(fileSystem) },
            arg3 = makeApplyMode(),
            arg4 = makeLinkFinding(Finding.Status.NOTE, FOREIGN_TEXT),
        ),
    ) { name, homeSupplier, mode, expected ->
        shouldReturnTest(listOf(expected), options = TestOptions(name)) {
            TaskLink(homeSupplier(), PATH_WITH_BIN).run(mode)
        }
    }

    withGivens(
        nameFn = { case -> "ссылка ведёт в установку: ${case.arg1}" },
        case(arg1 = "ссылки не было", arg2 = { makeInstalledHome(fileSystem) }),
        case(arg1 = "была обёртка", arg2 = { makeOldWrapperHome(fileSystem) }),
    ) { name, homeSupplier ->
        shouldReturnTest(makeProgramPath(fileSystem), options = TestOptions(name)) {
            TaskLink(homeSupplier(), PATH_WITH_BIN).run(makeApplyMode())
            fileSystem.getPath(LINK_PATH)
                .readSymbolicLink()
        }
    }

    shouldReturnTest(FOREIGN_TASK, options = TestOptions(name = "чужой task не тронут")) {
        TaskLink(makeForeignTaskHome(fileSystem), PATH_WITH_BIN).run(makeApplyMode())
        fileSystem.getPath(LINK_PATH)
            .readText()
    }

    shouldReturnTest(
        listOf(makeLinkFinding(Finding.Status.OK, LINKED_TEXT), makePathNote()),
        options = TestOptions(name = "~/.local/bin нет в PATH — заметка"),
    ) {
        TaskLink(makeLinkedHome(fileSystem), PATH_WITHOUT_BIN).run(makeCheckMode())
    }

    shouldThrowWithMessageTest<TaskError.Failure>(NOT_WRITTEN_MESSAGE) {
        TaskLink(makeFileBinHome(fileSystem), PATH_WITH_BIN).run(makeApplyMode())
    }
})

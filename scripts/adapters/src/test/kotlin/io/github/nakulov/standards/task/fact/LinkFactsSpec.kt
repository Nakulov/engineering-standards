package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.setup.LinkState
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec

class LinkFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeFactsFileSystem()
    val links = LinkFacts(
        launch = makeLinkLaunch(fileSystem, path = LINK_FACTS_PATH),
        program = makeLinkProgramPath(fileSystem),
    )

    shouldReturnTest(expected = makeNotInstalledTaskLinkFacts()) {
        links.getTaskLink()
    }

    given(name = "task установлен, ссылки нет") {
        makeInstalledProgram(fileSystem)
        shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.MISSING)) {
            links.getTaskLink()
        }
    }

    given(name = "ссылка на установленный task") {
        makeProgramLink(fileSystem)
        shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.TO_PROGRAM)) {
            links.getTaskLink()
        }
    }

    given(name = "обёртка прошлой версии") {
        makeOldWrapper(fileSystem)
        shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.OLD_WRAPPER)) {
            links.getTaskLink()
        }
    }

    given(name = "чужой task — файл без метки") {
        makeForeignTask(fileSystem)
        shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.FOREIGN)) {
            links.getTaskLink()
        }
    }

    given(name = "чужая ссылка") {
        makeForeignLink(fileSystem)
        shouldReturnTest(expected = makeInstalledTaskLinkFacts(LinkState.FOREIGN)) {
            links.getTaskLink()
        }
    }

    withGivens(
        nameFn = { case -> "PATH: ${case.arg1}" },
        case(arg1 = LINK_FACTS_NO_BIN_PATH, arg2 = makeNoBinTaskLinkFacts()),
        case(arg1 = LINK_FACTS_SLASH_PATH, arg2 = makeInstalledTaskLinkFacts(LinkState.MISSING)),
    ) { path, expected ->
        makeInstalledProgram(fileSystem)
        val pathLinks = LinkFacts(
            launch = makeLinkLaunch(fileSystem, path),
            program = makeLinkProgramPath(fileSystem),
        )
        shouldReturnTest(expected) {
            pathLinks.getTaskLink()
        }
    }
})

package io.github.nakulov.standards.task.release

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReleaseFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "выпуск 1.2.0: ${case.arg1}" },
        case(
            arg1 = "после v1.1.0",
            arg2 = makeReadyFacts(),
            arg3 = makeReleaseTagProceed(),
        ),
        case(
            arg1 = "первый выпуск",
            arg2 = makeFirstReleaseFacts(),
            arg3 = makeReleaseTagProceed(),
        ),
        case(
            arg1 = "нет файла заметок",
            arg2 = makeNoNotesFacts(),
            arg3 = makeNoNotesRefusal(),
        ),
        case(
            arg1 = "нет раздела",
            arg2 = makeNoSectionFacts(),
            arg3 = makeNoSectionRefusal(),
        ),
        case(
            arg1 = "прошлый выпуск v1.2.0",
            arg2 = makeSameVersionFacts(),
            arg3 = makeSameVersionRefusal(),
        ),
        case(
            arg1 = "тег не по формату",
            arg2 = makeBadTagFacts(),
            arg3 = makeBadTagReleaseRefusal(),
        ),
        case(
            arg1 = "изменений нет",
            arg2 = makeNothingNewFacts(),
            arg3 = makeNothingNewReleaseRefusal(),
        ),
        case(
            arg1 = "check упал",
            arg2 = makeFailedCheckFacts(),
            arg3 = makeFailedCheckRefusal(),
        ),
        case(
            arg1 = "нет release.yml",
            arg2 = makeNoWorkflowFacts(),
            arg3 = makeNoWorkflowRefusal(),
        ),
        case(
            arg1 = "нет release.yml и заметок",
            arg2 = makeNoWorkflowNoNotesFacts(),
            arg3 = makeNoWorkflowRefusal(),
        ),
    ) { _, facts, expected ->
        shouldReturnTest(expected) {
            facts.decideRelease(makeReleaseRequest())
        }
    }

    withGivens(
        nameFn = { case -> "номер: ${case.arg1.version}" },
        case(arg1 = makeShortVersionRequest(), arg2 = makeShortVersionRefusal()),
        case(arg1 = makeDevVersionRequest(), arg2 = makeDevVersionRefusal()),
    ) { request, expected ->
        shouldReturnTest(expected) {
            makeReadyFacts().decideRelease(request)
        }
    }

    withGivens(
        nameFn = { case -> "первый выпуск: ${case.arg1.version}" },
        case(arg1 = makeFirstMajorRequest(), arg2 = makeFirstMajorProceed()),
        case(arg1 = makeFirstPatchRequest(), arg2 = makeFirstPatchProceed()),
        case(arg1 = makeZeroVersionRequest(), arg2 = makeZeroVersionRefusal()),
    ) { request, expected ->
        shouldReturnTest(expected) {
            makeFirstReleaseFacts().decideRelease(request)
        }
    }
})

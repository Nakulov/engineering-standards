package io.github.nakulov.standards.task.release

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReleaseVersionSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "разбор: ${case.arg1}" },
        case(arg1 = "1.2.3", arg2 = makeReleaseVersion()),
        case(arg1 = "1.2.4-dev.312", arg2 = makeDevVersion()),
        case(arg1 = "0.0.0-SNAPSHOT", arg2 = ReleaseVersion.OLDEST),
        case(arg1 = "1.2", arg2 = null),
        case(arg1 = "1.2.3-rc.1", arg2 = null),
        case(arg1 = "v1.2.3", arg2 = null),
    ) { text, expected ->
        shouldReturnTest(expected) {
            parseReleaseVersion(text)
        }
    }

    withGivens(
        nameFn = { case -> "тег: ${case.arg1}" },
        case(arg1 = "v1.2.3", arg2 = makeReleaseVersion()),
        case(arg1 = "1.2.3", arg2 = null),
    ) { tag, expected ->
        shouldReturnTest(expected) {
            parseReleaseTag(tag)
        }
    }

    withGivens(
        nameFn = { case -> "${case.arg1} младше ${case.arg2}" },
        case(arg1 = makeLegacyVersion(), arg2 = makeFirstDevVersion()),
        case(arg1 = makeFirstDevVersion(), arg2 = makeFirstReleaseVersion()),
        case(arg1 = makeNinthDevVersion(), arg2 = makeTenthDevVersion()),
        case(arg1 = makeFirstReleaseVersion(), arg2 = makeNinthDevVersion()),
        case(arg1 = makeReleaseVersion(), arg2 = makeMinorTenVersion()),
        case(arg1 = ReleaseVersion.OLDEST, arg2 = makeLegacyVersion()),
        case(arg1 = ReleaseVersion.OLDEST, arg2 = ReleaseVersion.NONE),
    ) { older, newer ->
        shouldReturnTest(expected = true) {
            older < newer
        }
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "равная не младше")) {
        makeReleaseVersion() < makeReleaseVersion()
    }

    withGivens(
        nameFn = { case -> "строка: ${case.arg2}" },
        case(arg1 = makeReleaseVersion(), arg2 = "1.2.3"),
        case(arg1 = makeDevVersion(), arg2 = "1.2.4-dev.312"),
    ) { version, expected ->
        shouldReturnTest(expected) {
            version.toString()
        }
    }

    shouldReturnTest(expected = "v1.2.3", options = TestOptions(name = "тег выпуска")) {
        makeReleaseVersion().toTag()
    }

    shouldReturnTest(expected = makeNextPatchVersion(), options = TestOptions(name = "следующий patch")) {
        makeReleaseVersion().nextPatch()
    }

    shouldReturnTest(expected = makeNextMinorVersion(), options = TestOptions(name = "следующий minor")) {
        makeReleaseVersion().nextMinor()
    }

    shouldReturnTest(expected = makeNextMajorVersion(), options = TestOptions(name = "следующий major")) {
        makeReleaseVersion().nextMajor()
    }
})

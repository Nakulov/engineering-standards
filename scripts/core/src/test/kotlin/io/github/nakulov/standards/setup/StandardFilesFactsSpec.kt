package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class StandardFilesFactsSpec : BehaviorSpec({
    shouldReturnTest(makeFilesResult(), options = TestOptions(name = "копии нет, шаблоны вне стандарта")) {
        makeFilesFacts().decideStandardFiles()
    }

    shouldReturnTest(makeEmptyFilesResult(), options = TestOptions(name = "копии совпадают — пусто")) {
        makeMatchingFilesFacts().decideStandardFiles()
    }
})

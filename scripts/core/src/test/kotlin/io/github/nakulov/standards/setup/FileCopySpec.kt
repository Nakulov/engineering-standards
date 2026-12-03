package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class FileCopySpec : BehaviorSpec({
    shouldReturnTest(makeMixedWrites(), options = TestOptions(name = "нет, отличается, совпадает — две записи")) {
        makeMixedCopies().toWrites()
    }
})

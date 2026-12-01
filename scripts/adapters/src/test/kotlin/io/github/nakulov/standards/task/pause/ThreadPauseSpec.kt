package io.github.nakulov.standards.task.pause

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import kotlin.time.TimeSource

class ThreadPauseSpec : BehaviorSpec({
    given(name = "пауза потоком") {
        `when` {
            val mark = TimeSource.Monotonic.markNow()
            ThreadPause().sleep(millis = PAUSE_MILLIS)
            val elapsed = mark.elapsedNow()
            then {
                elapsed shouldBeGreaterThanOrEqualTo makePauseDuration()
            }
        }
    }
})

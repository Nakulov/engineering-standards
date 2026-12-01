package io.github.nakulov.standards.task.pause

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

const val PAUSE_MILLIS = 50L

fun makePauseDuration(): Duration {
    return PAUSE_MILLIS.milliseconds
}

package io.github.nakulov.standards.fact

import io.github.nakulov.standards.lifecycle.Status

/**
 * Задача [number]: открыта ли, эпик ли, исследование ли, номера открытых блокеров и статус на доске.
 */
data class TaskFacts(
    val number: Int,
    val isOpen: Boolean,
    val isEpic: Boolean,
    val isResearch: Boolean,
    val openBlockers: List<Int>,
    val status: Status,
)

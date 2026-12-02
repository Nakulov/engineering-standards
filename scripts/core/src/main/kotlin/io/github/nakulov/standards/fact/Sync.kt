package io.github.nakulov.standards.fact

/**
 * Положение локальной ветки относительно origin: [SAME] — один коммит, [AHEAD] — у локальной есть свои коммиты,
 * [BEHIND] — у origin есть свои, [DIVERGED] — свои у обеих.
 */
enum class Sync {
    SAME,
    AHEAD,
    BEHIND,
    DIVERGED,
}

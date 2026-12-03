package io.github.nakulov.standards.setup

/**
 * Что стоит на месте ссылки `~/.local/bin/task`: [MISSING] — ничего, [TO_PROGRAM] — ссылка на установленный task,
 * [OLD_WRAPPER] — обёртка bash прошлых версий `setup` (с меткой), [FOREIGN] — чужая программа или ссылка мимо
 * установки.
 */
enum class LinkState {
    MISSING,
    TO_PROGRAM,
    OLD_WRAPPER,
    FOREIGN,
}

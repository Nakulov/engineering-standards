package io.github.nakulov.standards.repochecks

/** Источник и копия, у которых блоки [prefix] — копии 1 в 1: [prefix] — имя блока или его часть до `:`. */
data class MarkerCopies(
    val source: String,
    val copy: String,
    val prefix: String,
)

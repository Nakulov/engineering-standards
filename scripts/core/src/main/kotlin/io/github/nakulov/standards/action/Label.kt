package io.github.nakulov.standards.action

/** Метка репозитория GitHub: [color] — шесть цифр hex без `#`, как их отдаёт и принимает GitHub. */
data class Label(
    val name: String,
    val color: String,
    val description: String,
)

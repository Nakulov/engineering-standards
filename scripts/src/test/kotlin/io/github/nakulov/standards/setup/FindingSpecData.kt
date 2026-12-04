package io.github.nakulov.standards.setup

const val FINDING_AREA = "доска"
const val FINDING_TEXT = "нужна доска"

fun makeFinding(status: Finding.Status): Finding {
    return Finding(status = status, area = FINDING_AREA, text = FINDING_TEXT)
}

package io.github.nakulov.standards.repochecks

/** Имена блоков всех источников по алфавиту, без повторов — пустой источник не даёт ложно-зелёного сравнения. */
fun findSourceMarkers(copies: List<MarkerCopies>): List<String> {
    return copies.flatMap { pair -> readMarkerBlocks(path = pair.source, prefix = pair.prefix).keys }
        .distinct()
        .sorted()
}

package io.github.nakulov.standards.repochecks

/** Имена блоков, чей текст в источнике и копии расходится или есть только в одном файле. */
fun findMarkerMismatches(copies: List<MarkerCopies>): List<String> {
    return copies.flatMap { pair ->
        val source = readMarkerBlocks(path = pair.source, prefix = pair.prefix)
        val copy = readMarkerBlocks(path = pair.copy, prefix = pair.prefix)
        (source.keys + copy.keys).sorted()
            .filter { name -> source[name] != copy[name] }
    }
}

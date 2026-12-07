package io.github.nakulov.standards.repochecks

import java.io.File

// Вне стандарта: функция читает и разбирает файлы репозитория прямо в тесте, без интерфейса —
// проверяются файлы, а не код.
// Разделы банка — папки `docs/` со своим `README.md`, кроме самого `docs/`; пути от `docs/`, по алфавиту.
fun findBankSections(): List<String> {
    val docs = RepoRoot.path
        .resolve(/* other = */ "docs")
        .toFile()
    return docs.walkTopDown()
        .filter { dir -> dir != docs && File(dir, /* child = */ "README.md").isFile }
        .map { dir ->
            dir.relativeTo(docs)
                .path
        }
        .sorted()
        .toList()
}

package io.github.nakulov.standards.task.git

import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.release.ReleaseCommit
import jakarta.inject.Inject

private const val ORIGIN = "origin"
private const val RELEASE_TAGS = "v[0-9]*"
private const val LOG_FORMAT = "--format=%x1e%s"

// Начало записи git log: git пишет его по %x1e, в заголовке коммита его не бывает.
private const val RECORD = '\u001e'

/** Теги выпуска и история после них: прошлый выпуск, последний коммит, коммиты с файлами. */
class GitTags
@Inject constructor(
    private val command: GitCommand,
) {

    /** Свежие теги и ветки `origin`: выпуск считается по `origin`, а не по локальным ссылкам. */
    fun fetch() {
        command.read(
            args = listOf(
                "fetch",
                "--quiet",
                "--tags",
                ORIGIN,
            ),
        )
    }

    /** Наибольший по номеру тег выпуска `v*` в истории [ref]; тегов нет — `null`. */
    fun findLastTag(ref: String): String? {
        val args = listOf(
            "tag",
            "--list",
            "--merged",
            ref,
            "--sort=-v:refname",
            RELEASE_TAGS,
        )
        return command.readLines(args)
            .firstOrNull()
    }

    /** Коммит, на который указывает [ref]. */
    fun resolveCommit(ref: String): String {
        return command.read(
            args = listOf(
                "rev-parse",
                "--verify",
                "$ref^{commit}",
            ),
        )
    }

    /** Коммиты [ref] после [tag] — от новых к старым — с изменёнными файлами; [tag] `null` — вся история [ref]. */
    fun findCommitsSince(tag: String?, ref: String): List<ReleaseCommit> {
        val range = if (tag == null) ref else "$tag..$ref"
        val args = listOf(
            "log",
            LOG_FORMAT,
            "--name-only",
            range,
        )
        return command.read(args)
            .split(RECORD)
            .filter { record -> record.isNotBlank() }
            .map { record -> toCommit(record) }
    }

    /** Есть ли [path] в дереве [commit]: `git ls-tree` печатает путь, если файл есть, и ничего, если нет. */
    fun hasFile(commit: String, path: String): Boolean {
        val args = listOf(
            "ls-tree",
            "--name-only",
            commit,
            "--",
            path,
        )
        return command.readLines(args)
            .isNotEmpty()
    }

    /**
     * Аннотированный тег [tag] на [commit] с текстом [notesFile] — в `origin`. Текст как есть (`--cleanup=verbatim`):
     * по умолчанию git вырезает строки с `#`, а это заголовки разделов заметок. Не отправился — локальный тег
     * удаляется: иначе повтор команды увидит его прошлым выпуском.
     */
    fun pushReleaseTag(
        tag: String,
        commit: String,
        notesFile: String,
    ) {
        val annotate = listOf(
            "tag",
            "--annotate",
            "--cleanup=verbatim",
            "--file",
            notesFile,
            tag,
            commit,
        )
        command.read(annotate)
        try {
            command.read(
                args = listOf(
                    "push",
                    "--quiet",
                    ORIGIN,
                    "refs/tags/$tag",
                ),
            )
        } catch (error: TaskError.Failure) {
            command.read(
                args = listOf(
                    "tag",
                    "--delete",
                    tag,
                ),
            )
            throw error
        }
    }

    private fun toCommit(record: String): ReleaseCommit {
        val lines = record.lines()
            .filter { line -> line.isNotBlank() }
        return ReleaseCommit(subject = lines.first(), paths = lines.drop(n = 1))
    }
}

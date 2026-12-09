package io.github.nakulov.standards.action

/**
 * Действия области локального git: коммит, отправка в `origin`, план в ветку задачи и из неё.
 * Выполняет `GitActionHandler` в `:adapters`.
 */
sealed interface GitAction : Action {

    /** Первый коммит пустого репозитория — в ветку [branch], только [paths]. */
    data class CommitFirst(
        val branch: String,
        val message: String,
        val paths: List<String>,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "репозиторий пустой — первый коммит в $branch: ${paths.joinToString()}"
        }

        override fun report(): String {
            return "первый коммит в $branch: ${paths.joinToString()}"
        }
    }

    /** Отправить ветку [branch] в `origin`. */
    data class PushBranch(
        val branch: String,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "$branch не отправлена в origin"
        }

        override fun report(): String {
            return "$branch отправлена в origin"
        }
    }

    /** Коммит только [paths] — пути от корня репозитория — с сообщением из [messageFile]; [title] — для строк. */
    data class CommitPaths(
        val title: String,
        val paths: List<String>,
        val messageFile: String,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "закоммитить «$title»: ${paths.joinToString()}"
        }

        override fun report(): String {
            return "коммит: $title"
        }
    }

    /**
     * Сохранить план [planPath] — путь от корня проекта — в ветку [branch] в `origin` коммитом [message] во временной
     * копии [slug] от [base]: рабочая папка и ветка пользователя не трогаются. План не изменился — коммита нет.
     * [isMovingLocal] — локальная ветка есть и переводится на результат.
     */
    data class SavePlan(
        val branch: String,
        val slug: String,
        val planPath: String,
        val base: String,
        val message: String,
        val isMovingLocal: Boolean,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "сохранить $planPath в $branch"
        }

        override fun report(): String {
            return "$planPath → $branch"
        }
    }

    /**
     * Убрать планы [paths] — пути от корня репозитория — из ветки коммитом [message]: перед удалением каждый
     * копируется в [doneFolder] основной папки (`plans/done/` в `.gitignore` — копия остаётся у пользователя). Иначе
     * план попадёт в `dev`.
     */
    data class ArchivePlans(
        val paths: List<String>,
        val doneFolder: String,
        val message: String,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "убрать из ветки ${paths.joinToString()}, копия — $doneFolder"
        }

        override fun report(): String {
            return "план убран из ветки, копия — $doneFolder"
        }
    }

    /**
     * Тег выпуска [tag] на коммит [commit] — аннотированный, текст — заметки из [notesFile] как есть — и отправка в
     * `origin`: тег запускает workflow выпуска.
     */
    data class PushReleaseTag(
        val tag: String,
        val commit: String,
        val notesFile: String,
    ) : GitAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "поставить тег $tag на $commit и отправить в origin"
        }

        override fun report(): String {
            return "тег $tag отправлен — публикацию и Release делает workflow «Выпуск»"
        }
    }
}

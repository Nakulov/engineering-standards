package io.github.nakulov.standards.action

/**
 * Действия области локального git: коммит, отправка в `origin` и план в ветку задачи.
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
}

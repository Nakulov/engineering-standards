package io.github.nakulov.standards.action

/** Действия области локального git: коммит и отправка в `origin`. Выполняет `GitActionHandler` в `:adapters`. */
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
}

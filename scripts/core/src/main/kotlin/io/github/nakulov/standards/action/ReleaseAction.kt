package io.github.nakulov.standards.action

/** Действия области релизов task: обновление установленной копии. */
sealed interface ReleaseAction : Action {

    /** Скачать архив версии [version] из GitHub Packages и поставить вместо прежней [previous]; `null` — не была. */
    data class InstallRelease(
        val version: String,
        val previous: String?,
    ) : ReleaseAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "поставить task $version"
        }

        override fun report(): String {
            return "task обновлён: ${previous ?: "не установлен"} → $version"
        }
    }
}

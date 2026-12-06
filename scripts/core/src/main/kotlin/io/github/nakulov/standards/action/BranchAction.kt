package io.github.nakulov.standards.action

/**
 * Действия области ветки задачи в локальном git: создать, переключить, влить, перемотать, открыть в копии,
 * записать базу, уйти с ветки, удалить ветку и копию.
 * Выполняет `BranchActionHandler` в `:adapters`.
 */
sealed interface BranchAction : Action {

    companion object {

        /** `dev` на `origin`: база ухода с ветки задачи после слияния её PR и сравнения ветки задачи с `dev`. */
        const val DEV_BASE = "origin/dev"
    }

    /** Новая ветка [branch] от [base] без отслеживания — здесь или, с [copy], сразу в копии [copy]. */
    data class CreateBranch(
        val branch: String,
        val base: String,
        val copy: String? = null,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return if (copy == null) "создать $branch от $base" else "создать $branch от $base в копии $copy"
        }

        override fun report(): String {
            return if (copy == null) "ветка $branch от $base" else "ветка $branch от $base — копия $copy"
        }
    }

    /** Переключиться на существующую ветку [branch]; есть только в `origin` — локальная с отслеживанием. */
    data class SwitchBranch(
        val branch: String,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "переключиться на $branch"
        }

        override fun report(): String {
            return "переключился на $branch"
        }
    }

    /**
     * Влить [ref] в текущую ветку [branch]. Конфликт слияния — отказ обработчика; незавершённое слияние остаётся
     * пользователю.
     */
    data class MergeInto(
        val branch: String,
        val ref: String,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "влить $ref в $branch"
        }

        override fun report(): String {
            return "$ref влита в $branch"
        }
    }

    /** Перемотать отставшую ветку [branch] до `origin` — здесь или в копии [copy], где она открыта. */
    data class FastForward(
        val branch: String,
        val copy: String? = null,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "перемотать $branch до origin/$branch${findPlace()}"
        }

        override fun report(): String {
            return "$branch перемотана до origin/$branch${findPlace()}"
        }

        private fun findPlace(): String {
            return if (copy == null) "" else " в копии $copy"
        }
    }

    /** Открыть существующую ветку [branch] в новой копии [copy]. */
    data class AddCopy(
        val copy: String,
        val branch: String,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "открыть $branch в копии $copy"
        }

        override fun report(): String {
            return "ветка $branch — копия $copy"
        }
    }

    /** Свою копию [copy] без ветки — копию long-ветки после `task done` ветки блока — на ветку [branch]. */
    data class SwitchCopy(
        val copy: String,
        val branch: String,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "переключить копию $copy на $branch"
        }

        override fun report(): String {
            return "копия $copy переключена на $branch"
        }
    }

    /** Записать базу ветки [branch] — long-ветку [base], от которой она начата: PR ветки пойдёт в неё. */
    data class SetBase(
        val branch: String,
        val base: String,
    ) : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "записать базу $branch: $base"
        }

        override fun report(): String {
            return "база $branch — $base: PR пойдёт в неё"
        }
    }

    /** `dev` основной папки — до свежего `origin/dev`, только перемоткой. */
    data object UpdateDev : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "обновить dev до $DEV_BASE"
        }

        override fun report(): String {
            return "dev обновлён до $DEV_BASE"
        }
    }

    /** Копию — со своей ветки на свежий `origin/dev`: `dev` открыт в основной папке и не трогается. */
    data object DetachCopy : BranchAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "отсоединить копию на $DEV_BASE"
        }

        override fun report(): String {
            return "worktree отсоединён на $DEV_BASE, dev не тронут"
        }
    }

    /** Удалить локальную ветку [branch] — после слияния её PR; всегда удаляющее. */
    data class DeleteBranch(
        val branch: String,
    ) : BranchAction {

        override val isDestructive: Boolean = true

        override fun describe(): String {
            return "удалить локальную ветку $branch"
        }

        override fun report(): String {
            return "ветка $branch удалена"
        }
    }

    /** Удалить ветку [branch] в `origin` — long-ветку после итогового PR; всегда удаляющее. */
    data class DeleteRemoteBranch(
        val branch: String,
    ) : BranchAction {

        override val isDestructive: Boolean = true

        override fun describe(): String {
            return "удалить $branch в origin"
        }

        override fun report(): String {
            return "ветка $branch удалена в origin"
        }
    }

    /** Удалить свою копию [copy] — изнутри: после неё текущей папки нет; всегда удаляющее. */
    data class RemoveCopy(
        val copy: String,
    ) : BranchAction {

        override val isDestructive: Boolean = true

        override fun describe(): String {
            return "удалить копию $copy"
        }

        override fun report(): String {
            return "копия $copy удалена — текущей папки больше нет"
        }
    }
}

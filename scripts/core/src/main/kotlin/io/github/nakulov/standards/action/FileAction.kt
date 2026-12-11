package io.github.nakulov.standards.action

import io.github.nakulov.standards.fact.IncludedFiles

private const val COMMIT = "закоммитьте через задачу: task new, затем task start <N> <slug> --with-changes"
private const val WRITTEN = "записан, $COMMIT"
private const val NO_LINK = "ссылки нет — поставлю ссылку"
private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
private const val LINKED = "ссылка поставлена"
private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"

/**
 * Действия области файлов: файл проекта, подключение плагина в `.claude/settings.json`, ссылка на машине и файлы
 * основной папки в копию задачи. Выполняет `FileActionHandler` в `:adapters`.
 */
sealed interface FileAction : Action {

    companion object {

        const val SETTINGS = ".claude/settings.json"

        // Имя плагина и его маркетплейса совпадают: и в манифесте, и в ключе enabledPlugins.
        const val STANDARD_NAME = "engineering-standards"
        const val PLUGIN = "$STANDARD_NAME@$STANDARD_NAME"
        const val REPOSITORY = "Nakulov/$STANDARD_NAME"
    }

    /**
     * Записать [content] в [path] от корня репозитория. [state] — что с файлом сейчас («нет», «отличается от
     * стандарта»): его знает решение шага, действие только вставляет в строку.
     */
    data class WriteFile(
        val path: String,
        val content: String,
        val state: String,
        override val isDestructive: Boolean = false,
    ) : FileAction {

        override fun describe(): String {
            return "$path: $state"
        }

        override fun report(): String {
            return "$path: $state — $WRITTEN"
        }
    }

    /**
     * Поставить символьную ссылку [link] на [target] — абсолютные пути; [isReplacingWrapper] — на месте ссылки обёртка
     * прошлой версии, она заменяется.
     */
    data class LinkFile(
        val link: String,
        val target: String,
        val isReplacingWrapper: Boolean,
        override val isDestructive: Boolean = false,
    ) : FileAction {

        override fun describe(): String {
            val state = if (isReplacingWrapper) OLD_WRAPPER else NO_LINK
            return "$link: $state"
        }

        override fun report(): String {
            val done = if (isReplacingWrapper) WRAPPER_REPLACED else LINKED
            return "$link: $done — $MACHINE_RECORD"
        }
    }

    /** Добавить маркетплейс стандарта в `extraKnownMarketplaces` — ключа нет. */
    data object AddMarketplace : FileAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "$SETTINGS: нет маркетплейса $STANDARD_NAME"
        }

        override fun report(): String {
            return "$SETTINGS: маркетплейс $STANDARD_NAME добавлен — $COMMIT"
        }
    }

    /** Заменить чужой источник маркетплейса стандарта; [was] — прежний источник одной строкой. Удаляющее. */
    data class ReplaceMarketplace(
        val was: String,
        override val isDestructive: Boolean = true,
    ) : FileAction {

        override fun describe(): String {
            return "$SETTINGS: источник маркетплейса $STANDARD_NAME отличается: $was — заменит на github $REPOSITORY"
        }

        override fun report(): String {
            return "$SETTINGS: источник маркетплейса $STANDARD_NAME заменён, было: $was — $COMMIT"
        }
    }

    /** Включить плагин стандарта в `enabledPlugins` — ключа нет или значение не `true`/`false`. */
    data object EnablePlugin : FileAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "$SETTINGS: плагин $PLUGIN не включён"
        }

        override fun report(): String {
            return "$SETTINGS: плагин $PLUGIN включён — $COMMIT"
        }
    }

    /** Дописать разрешение [rule] в конец `permissions.allow`. */
    data class AddAllow(
        val rule: String,
        override val isDestructive: Boolean = false,
    ) : FileAction {

        override fun describe(): String {
            return "$SETTINGS: нет разрешения $rule"
        }

        override fun report(): String {
            return "$SETTINGS: разрешение $rule добавлено — $COMMIT"
        }
    }

    /**
     * Удалить файл [path] от корня репозитория — локальный план после сохранения в ветку задачи. Не удаляющее: копия
     * уже в ветке; признак нужен только режимам `setup`.
     */
    data class DeleteFile(
        val path: String,
    ) : FileAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "$path: удалить локальную копию"
        }

        override fun report(): String {
            return "$path: локальная копия удалена"
        }
    }

    /**
     * Скопировать файлы [paths] — пути от корня основной папки [from] — в копию задачи [to]: файлы
     * `.worktreeinclude`, без которых копию не собрать (`local.properties`).
     */
    data class CopyFiles(
        val paths: List<String>,
        val from: String,
        val to: String,
    ) : FileAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "${IncludedFiles.LIST_FILE}: скопировать в $to: ${paths.joinToString()}"
        }

        override fun report(): String {
            return "из ${IncludedFiles.LIST_FILE} скопировано: ${paths.joinToString()}"
        }
    }
}

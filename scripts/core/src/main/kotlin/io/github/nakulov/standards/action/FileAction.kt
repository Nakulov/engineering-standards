package io.github.nakulov.standards.action

private const val WRITTEN = "записан, закоммитьте через задачу"
private const val NO_LINK = "ссылки нет — поставлю ссылку"
private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
private const val LINKED = "ссылка поставлена"
private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"
private const val SETTINGS = ".claude/settings.json"
private const val MARKETPLACE = "engineering-standards"
private const val PLUGIN = "engineering-standards@engineering-standards"
private const val REPOSITORY = "Nakulov/engineering-standards"
private const val COMMIT = "закоммитьте через задачу"

/**
 * Действия области файлов: файл проекта, подключение плагина в `.claude/settings.json` и ссылка на машине. Выполняет
 * `FileActionHandler` в `:adapters`.
 */
sealed interface FileAction : Action {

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
            return "$SETTINGS: нет маркетплейса $MARKETPLACE"
        }

        override fun report(): String {
            return "$SETTINGS: маркетплейс $MARKETPLACE добавлен — $COMMIT"
        }
    }

    /** Заменить чужой источник маркетплейса стандарта; [was] — прежний источник одной строкой. Удаляющее. */
    data class ReplaceMarketplace(
        val was: String,
        override val isDestructive: Boolean = true,
    ) : FileAction {

        override fun describe(): String {
            return "$SETTINGS: источник маркетплейса $MARKETPLACE отличается: $was — заменит на github $REPOSITORY"
        }

        override fun report(): String {
            return "$SETTINGS: источник маркетплейса $MARKETPLACE заменён, было: $was — $COMMIT"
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
}

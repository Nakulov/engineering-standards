package io.github.nakulov.standards.action

private const val WRITTEN = "записан, закоммитьте через задачу"
private const val NO_LINK = "ссылки нет — поставлю ссылку"
private const val OLD_WRAPPER = "обёртка прошлой версии — заменю ссылкой"
private const val LINKED = "ссылка поставлена"
private const val WRAPPER_REPLACED = "обёртка заменена ссылкой"
private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"

/** Действия области файлов: файл проекта и ссылка на машине. Выполняет `FileActionHandler` в `:adapters`. */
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
}

package io.github.nakulov.standards.action

import io.github.nakulov.standards.lifecycle.Status

/** Действия области GitHub и доски проекта: задачи, PR, карточки, ветки. */
sealed interface GitHubAction : Action {

    /** Перевести карточку задачи [issue] в [status]. */
    data class MoveCard(
        val issue: Int,
        val status: Status,
        override val isDestructive: Boolean = false,
    ) : GitHubAction {

        override fun describe(): String {
            return "перевести #$issue в «${status.title}»"
        }

        override fun report(): String {
            return "#$issue → ${status.title}"
        }
    }

    /**
     * Создать ветку [name] от ветки [from] на GitHub. При замене основной ветки — удаляющее: `statusOf` смотрит на
     * действие отдельно, и без `--confirm` неудаляющее создание прошло бы, `dev` стала бы основной, шаг сошёлся бы, а
     * старая ветка не удалилась бы никогда.
     */
    data class CreateBranch(
        val name: String,
        val from: String,
        override val isDestructive: Boolean,
    ) : GitHubAction {

        override fun describe(): String {
            return "создаст ветку $name от $from"
        }

        override fun report(): String {
            return "ветка $name создана от $from"
        }
    }

    /**
     * Сделать [name] веткой по умолчанию. При замене основной ветки — удаляющее, по той же причине, что
     * [CreateBranch].
     */
    data class SetDefaultBranch(
        val name: String,
        override val isDestructive: Boolean,
    ) : GitHubAction {

        override fun describe(): String {
            return "основная ветка станет $name"
        }

        override fun report(): String {
            return "основная ветка — $name, локально: git switch $name"
        }
    }

    /** Удалить ветку [name] на GitHub — всегда удаляющее. */
    data class DeleteBranch(
        val name: String,
    ) : GitHubAction {

        override val isDestructive: Boolean = true

        override fun describe(): String {
            return "удалит ветку $name"
        }

        override fun report(): String {
            return "ветка $name удалена — локально: git fetch --prune"
        }
    }

    /** Записать тело задачи [issue] целиком: [body] — тело с частями плана между метками. */
    data class EditIssueBody(
        val issue: Int,
        val body: String,
    ) : GitHubAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "обновить тело #$issue: части плана"
        }

        override fun report(): String {
            return "#$issue: тело задачи обновлено"
        }
    }

    /**
     * Создать веху [title] с описанием [description]; [due] — срок `ГГГГ-ММ-ДД`, `null` — без срока. Итог — ссылка на
     * веху: её даёт GitHub только после выполнения.
     */
    data class CreateStage(
        val title: String,
        val description: String,
        val due: String? = null,
    ) : GitHubAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "создать веху «$title»"
        }

        override fun report(): String {
            return "веха «$title» создана"
        }
    }

    /**
     * Создать задачу с меткой типа [label], заголовком [title], телом [body], связями «blocked by» [blockedBy] и
     * «подзадача» [parent], добавить на доску репозитория и поставить Backlog. Одно действие: номер задачи известен
     * только обработчику — он даёт его итогом.
     */
    data class CreateTask(
        val label: String,
        val title: String,
        val body: String,
        val blockedBy: List<Int>,
        val parent: Int? = null,
    ) : GitHubAction {

        override val isDestructive: Boolean = false

        override fun describe(): String {
            return "создать задачу «$title»: ${formatKind()}"
        }

        override fun report(): String {
            return "задача создана: ${formatKind()}"
        }

        private fun formatKind(): String {
            if (parent == null) return label
            return "$label, подзадача #$parent"
        }
    }

    /**
     * Действия над PR ветки — свой обработчик: их итог — ссылка на PR от `gh`; печатает его оболочка
     * решения после `report()`.
     */
    sealed interface PullRequestAction : GitHubAction {

        /**
         * Открыть PR из [head] в [base] с заголовком [title] и телом [body]: [isDraft] — черновик, иначе сразу к
         * ревью.
         */
        data class CreatePullRequest(
            val base: String,
            val head: String,
            val title: String,
            val body: String,
            val isDraft: Boolean = true,
        ) : PullRequestAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return if (isDraft) "открыть черновик PR из $head в $base" else "открыть PR из $head в $base"
            }

            override fun report(): String {
                return if (isDraft) "PR (черновик) из $head в $base открыт" else "PR из $head в $base открыт"
            }
        }

        /**
         * Заменить заголовок [title] и тело [body] открытого PR [number] ветки [head]: повтор `task pr` обновляет PR.
         */
        data class UpdatePullRequest(
            val number: Int,
            val head: String,
            val title: String,
            val body: String,
        ) : PullRequestAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "обновить заголовок и тело PR #$number"
            }

            override fun report(): String {
                return "PR #$number обновлён"
            }
        }

        /** Перевести черновик PR [number] ветки [head] в ревью. */
        data class MarkPullRequestReady(
            val number: Int,
            val head: String,
        ) : PullRequestAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "перевести PR #$number из черновика в ревью"
            }

            override fun report(): String {
                return "PR #$number готов к ревью"
            }
        }
    }

    /**
     * Действия шагов `setup` над репозиторием GitHub — свой обработчик: обработчик области GitHub не перерастает
     * порог `TooManyFunctions`.
     */
    sealed interface RepositorySetupAction : GitHubAction {

        /**
         * Изменить настройки репозитория одним запросом. В [changes] бывают поля с `from == to` — партнёр
         * squash-пары: GitHub меняет заголовок и тело только вместе; в строку отчёта они не попадают.
         */
        data class UpdateRepositorySettings(
            val changes: List<SettingChange>,
        ) : RepositorySetupAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return formatChanges()
            }

            override fun report(): String {
                return formatChanges()
            }

            private fun formatChanges(): String {
                return changes.filter { change -> change.from != change.to }
                    .joinToString(separator = ", ") { change -> "${change.name}: ${change.from} → ${change.to}" }
            }
        }

        /** Создать ruleset [ruleset] — его ещё нет в репозитории. */
        data class CreateRuleset(
            val ruleset: Ruleset,
        ) : RepositorySetupAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "нет ruleset ${ruleset.name}"
            }

            override fun report(): String {
                return "создан ruleset ${ruleset.name}"
            }
        }

        /** Перезаписать ruleset [id] эталоном [ruleset]; [differing] — отличавшиеся поля и типы правил. */
        data class UpdateRuleset(
            val id: Long,
            val ruleset: Ruleset,
            val differing: List<String>,
        ) : RepositorySetupAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "ruleset ${ruleset.name} отличается: ${differing.joinToString(separator = ", ")}"
            }

            override fun report(): String {
                return "ruleset ${ruleset.name} исправлен"
            }
        }

        /** Снять классическую защиту ветки [branch] — её заменяет ruleset; всегда удаляющее. */
        data class DeleteBranchProtection(
            val branch: String,
        ) : RepositorySetupAction {

            override val isDestructive: Boolean = true

            override fun describe(): String {
                return "удалит классическую защиту $branch — её заменяет ruleset"
            }

            override fun report(): String {
                return "классическая защита $branch удалена"
            }
        }

        /**
         * Действия над метками репозитория — свой обработчик: обработчик шагов `setup` над репозиторием не
         * перерастает порог `TooManyFunctions`.
         */
        sealed interface LabelAction : RepositorySetupAction {

            /** Создать метку [label] — её нет в репозитории. */
            data class CreateLabel(
                val label: Label,
            ) : LabelAction {

                override val isDestructive: Boolean = false

                override fun describe(): String {
                    return "нет метки ${label.name}"
                }

                override fun report(): String {
                    return "создана метка ${label.name}"
                }
            }

            /** Перезаписать цвет и описание метки эталоном [label]. */
            data class UpdateLabel(
                val label: Label,
            ) : LabelAction {

                override val isDestructive: Boolean = false

                override fun describe(): String {
                    return "${label.name} отличается цветом или описанием"
                }

                override fun report(): String {
                    return "метка ${label.name} исправлена"
                }
            }

            /**
             * Удалить стандартную метку GitHub [name]. Стоит на задачах — удаляющее: удаление снимет её с задач.
             */
            data class DeleteLabel(
                val name: String,
                override val isDestructive: Boolean,
            ) : LabelAction {

                override fun describe(): String {
                    return "удалит стандартную метку GitHub $name (${formatUsage()})"
                }

                override fun report(): String {
                    return "стандартная метка GitHub $name удалена (${formatUsage()})"
                }

                private fun formatUsage(): String {
                    return if (isDestructive) {
                        "стоит на задачах"
                    } else {
                        "не используется"
                    }
                }
            }
        }
    }

    /**
     * Действия шага `setup` «доска» — свой обработчик и не под [RepositorySetupAction]: маршрут обработчика области
     * GitHub увёл бы их в обработчик шагов над репозиторием. Действие не ссылается на результат другого: следующий
     * проход видит новую доску как факт.
     */
    sealed interface BoardAction : GitHubAction {

        /** Скопировать доску-шаблон [templateId] владельцу [ownerId] с названием [title]. */
        data class CopyBoard(
            val templateId: String,
            val ownerId: String,
            val title: String,
        ) : BoardAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "нет доски — будет создана копия шаблона «$title»"
            }

            override fun report(): String {
                return "создана доска «$title» — копия шаблона"
            }
        }

        /** Связать доску [boardId] с репозиторием [repositoryId]; [url] — для строк отчёта. */
        data class LinkBoard(
            val boardId: String,
            val url: String,
            val repositoryId: String,
        ) : BoardAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "доска $url будет связана с репозиторием"
            }

            override fun report(): String {
                return "доска $url связана с репозиторием"
            }
        }

        /**
         * Записать варианты поля Status [fieldId] целым списком [options]: порядок — порядок колонок, текущие — со
         * своими id, без id — недостающие статусы стандарта.
         */
        data class UpdateStatusOptions(
            val fieldId: String,
            val options: List<StatusOption>,
        ) : BoardAction {

            override val isDestructive: Boolean = false

            override fun describe(): String {
                return "нет статусов: ${formatAdded()}"
            }

            override fun report(): String {
                return "добавлены статусы: ${formatAdded()}"
            }

            private fun formatAdded(): String {
                return options.filter { option -> option.id == null }
                    .joinToString(separator = ", ") { option -> option.name }
            }
        }
    }
}

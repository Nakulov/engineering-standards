package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.settings.PluginSettingsFile
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlin.io.path.exists
import kotlin.io.path.readSymbolicLink
import kotlin.io.path.readText

class FileActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeHandlerFileSystem()
    val repository = mockk<GitRepository> {
        every { root() } returns HANDLER_ROOT
    }
    val handler = FileActionHandler(
        repository,
        fileSystem,
        settingsFile = PluginSettingsFile(repository, fileSystem),
    )

    given(name = "файла и папок над ним нет") {
        `when` {
            handler.perform(makeTemplateWrite())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_TEMPLATE_PATH).readText() shouldBe HANDLER_CONTENT
            }
        }
    }

    given(name = "файл есть") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_GITIGNORE_PATH,
            text = HANDLER_OLD_CONTENT,
        )
        `when` {
            handler.perform(makeGitignoreWrite())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_GITIGNORE_PATH).readText() shouldBe HANDLER_CONTENT
            }
        }
    }

    given(name = "ссылки нет") {
        `when` {
            handler.perform(makeHandlerNewLink())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_LINK).readSymbolicLink() shouldBe
                    makeHandlerPath(fileSystem, path = HANDLER_TARGET)
            }
        }
    }

    given(name = "на месте ссылки обёртка прошлой версии") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_LINK,
            text = HANDLER_OLD_WRAPPER,
        )
        `when` {
            handler.perform(makeHandlerWrapperLink())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_LINK).readSymbolicLink() shouldBe
                    makeHandlerPath(fileSystem, path = HANDLER_TARGET)
            }
        }
    }

    given(name = ".github — файл: папку шаблонов не создать") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_GITHUB_PATH,
            text = HANDLER_OLD_CONTENT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = TEMPLATE_NOT_WRITTEN_MESSAGE) {
            handler.perform(makeTemplateWrite())
        }
    }

    given(name = "~/.local/bin — файл: ссылку не поставить") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_BIN,
            text = HANDLER_OLD_CONTENT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = LINK_NOT_WRITTEN_MESSAGE) {
            handler.perform(makeHandlerNewLink())
        }
    }

    given(name = "settings.json нет — маркетплейс") {
        `when` {
            handler.perform(FileAction.AddMarketplace)
            then {
                makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_MARKETPLACE_TEXT
            }
        }
    }

    given(name = "чужой источник маркетплейса, чужие ключи") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_SETTINGS_PATH,
            text = HANDLER_FOREIGN_TEXT,
        )
        `when` {
            handler.perform(makeHandlerMarketplaceReplace())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_REPLACED_TEXT
            }
        }
    }

    given(name = "в enabledPlugins чужой плагин") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_SETTINGS_PATH,
            text = HANDLER_PLUGINS_TEXT,
        )
        `when` {
            handler.perform(FileAction.EnablePlugin)
            then {
                makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_ENABLED_TEXT
            }
        }
    }

    given(name = "в allow чужое разрешение, кириллица в ключе") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_SETTINGS_PATH,
            text = HANDLER_ALLOW_TEXT,
        )
        `when` {
            handler.perform(makeHandlerTaskAllow())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_SETTINGS_PATH).readText() shouldBe HANDLER_ALLOWED_TEXT
            }
        }
    }

    given(name = "локальный план есть") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_PLAN_PATH,
            text = HANDLER_CONTENT,
        )
        `when` {
            handler.perform(makeHandlerPlanDelete())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_PLAN_PATH).exists() shouldBe false
            }
        }
    }

    given(name = "локального плана уже нет, рядом другой план") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_NEIGHBOR_PLAN_PATH,
            text = HANDLER_OLD_CONTENT,
        )
        `when` {
            handler.perform(makeHandlerPlanDelete())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_PLAN_PATH).exists() shouldBe false
                makeHandlerPath(fileSystem, path = HANDLER_NEIGHBOR_PLAN_PATH).readText() shouldBe
                    HANDLER_OLD_CONTENT
            }
        }
    }

    given(name = "на месте плана папка с файлом: не удалить") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_PLAN_INNER_PATH,
            text = HANDLER_CONTENT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_NOT_DELETED_MESSAGE) {
            handler.perform(makeHandlerPlanDelete())
        }
    }

    given(name = "файлы .worktreeinclude — в новую копию") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_PROPERTIES_PATH,
            text = HANDLER_PROPERTIES_TEXT,
        )
        makeHandlerFile(
            fileSystem,
            path = HANDLER_IDEA_PATH,
            text = HANDLER_IDEA_TEXT,
        )
        `when` {
            handler.perform(makeHandlerIncludedCopy())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_COPY_PROPERTIES_PATH).readText() shouldBe
                    HANDLER_PROPERTIES_TEXT
                makeHandlerPath(fileSystem, path = HANDLER_COPY_IDEA_PATH).readText() shouldBe HANDLER_IDEA_TEXT
            }
        }
    }

    given(name = "файл в копии уже есть — заменён файлом основной папки") {
        makeHandlerFile(
            fileSystem,
            path = HANDLER_PROPERTIES_PATH,
            text = HANDLER_PROPERTIES_TEXT,
        )
        makeHandlerFile(
            fileSystem,
            path = HANDLER_COPY_PROPERTIES_PATH,
            text = HANDLER_OLD_CONTENT,
        )
        `when` {
            handler.perform(makeHandlerPropertiesCopy())
            then {
                makeHandlerPath(fileSystem, path = HANDLER_COPY_PROPERTIES_PATH).readText() shouldBe
                    HANDLER_PROPERTIES_TEXT
            }
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = INCLUDED_NOT_COPIED_MESSAGE) {
        handler.perform(makeHandlerPropertiesCopy())
    }
})

package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlin.io.path.readSymbolicLink
import kotlin.io.path.readText

class FileActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeHandlerFileSystem()
    val repository = mockk<GitRepository> {
        every { root() } returns HANDLER_ROOT
    }
    val handler = FileActionHandler(repository, fileSystem)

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
})

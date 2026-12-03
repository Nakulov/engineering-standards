package io.github.nakulov.standards.task.settings

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.path.readText

class PluginSettingsFileSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeSettingsFileSystem()
    val repository = mockk<GitRepository> {
        every { root() } returns SETTINGS_ROOT
    }
    val settingsFile = PluginSettingsFile(repository, fileSystem)

    shouldReturnTest(expected = makeEmptySettings(), options = TestOptions(name = "файла нет — пустой объект")) {
        settingsFile.read()
    }

    given(name = "файл из пробелов") {
        makeSettingsFile(
            fileSystem,
            path = SETTINGS_PATH,
            text = BLANK_SETTINGS_TEXT,
        )
        shouldReturnTest(expected = makeEmptySettings()) {
            settingsFile.read()
        }
    }

    given(name = "настройки проекта") {
        makeSettingsFile(
            fileSystem,
            path = SETTINGS_PATH,
            text = PROJECT_SETTINGS_TEXT,
        )
        shouldReturnTest(expected = makeProjectSettings()) {
            settingsFile.read()
        }
    }

    given(name = "не JSON") {
        makeSettingsFile(
            fileSystem,
            path = SETTINGS_PATH,
            text = BROKEN_SETTINGS_TEXT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_JSON_MESSAGE) {
            settingsFile.read()
        }
    }

    given(name = "на верхнем уровне массив") {
        makeSettingsFile(
            fileSystem,
            path = SETTINGS_PATH,
            text = ARRAY_SETTINGS_TEXT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_OBJECT_MESSAGE) {
            settingsFile.read()
        }
    }

    given(name = "на месте файла папка — не прочитать") {
        makeSettingsFolder(fileSystem, path = SETTINGS_PATH)
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_SETTINGS_MESSAGE) {
            settingsFile.read()
        }
    }

    withGivens(
        nameFn = { case -> "объект ${case.arg2} в ${case.arg1}" },
        case(arg1 = makeEmptySettings(), arg2 = "enabledPlugins", arg3 = makeEmptySettings()),
        case(arg1 = makeProjectSettings(), arg2 = "enabledPlugins", arg3 = makeOtherPlugins()),
    ) { settings, key, expected ->
        shouldReturnTest(expected) {
            settingsFile.getObject(settings, key)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = PLUGINS_NOT_OBJECT_MESSAGE) {
        settingsFile.getObject(makeBrokenPluginsSettings(), key = "enabledPlugins")
    }

    withGivens(
        nameFn = { case -> "permissions.allow в ${case.arg1}" },
        case(arg1 = makeProjectSettings(), arg2 = makeEmptyAllow()),
        case(arg1 = makeAllowSettings(), arg2 = makeReadAllow()),
    ) { settings, expected ->
        shouldReturnTest(expected) {
            settingsFile.getAllow(settings)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = ALLOW_NOT_ARRAY_MESSAGE) {
        settingsFile.getAllow(makeBrokenAllowSettings())
    }

    withGivens(
        nameFn = { case -> "${case.arg1}.${case.arg2}" },
        case(
            arg1 = "enabledPlugins",
            arg2 = "engineering-standards@engineering-standards",
            arg3 = JsonPrimitive(value = true),
            arg4 = makePluginAddedSettings(),
        ),
        case(
            arg1 = "enabledPlugins",
            arg2 = SETTINGS_OTHER_PLUGIN,
            arg3 = JsonPrimitive(value = true),
            arg4 = makeOtherPluginEnabledSettings(),
        ),
        case(
            arg1 = "permissions",
            arg2 = "allow",
            arg3 = makeTaskAllow(),
            arg4 = makePermissionsAddedSettings(),
        ),
    ) { parentKey, key, value, expected ->
        shouldReturnTest(expected) {
            settingsFile.setValue(
                settings = makeProjectSettings(),
                parentKey = parentKey,
                key = key,
                value = value,
            )
        }
    }

    given(name = "запись: папки .claude нет") {
        `when` {
            settingsFile.write(makeWrittenSettings())
            then {
                fileSystem.getPath(SETTINGS_PATH).readText() shouldBe WRITTEN_SETTINGS_TEXT
            }
        }
    }

    given(name = ".claude — файл: настройки не записать") {
        makeSettingsFile(
            fileSystem,
            path = SETTINGS_FOLDER,
            text = BLANK_SETTINGS_TEXT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNWRITABLE_SETTINGS_MESSAGE) {
            settingsFile.write(makeWrittenSettings())
        }
    }
})

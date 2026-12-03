package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.settings.PluginSettingsFile
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class SettingsFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeFactsFileSystem()
    val repository = mockk<GitRepository> {
        every { root() } returns ROOT
    }
    val facts = SettingsFacts(
        repository,
        fileSystem,
        settingsFile = PluginSettingsFile(repository, fileSystem),
    )

    shouldReturnTest(expected = makeEmptyPluginSettingsFacts(), options = TestOptions(name = "файлов нет")) {
        facts.getPluginSettings()
    }

    withGivens(
        nameFn = { case -> "settings.json: ${case.arg1}" },
        case(arg1 = "по стандарту", arg2 = CONNECTED_SETTINGS_TEXT, arg3 = makeConnectedPluginSettingsFacts()),
        case(arg1 = "чужой маркетплейс", arg2 = FOREIGN_SETTINGS_TEXT, arg3 = makeForeignPluginSettingsFacts()),
        case(arg1 = "плагин false", arg2 = DISABLED_SETTINGS_TEXT, arg3 = makeDisabledPluginSettingsFacts()),
        case(arg1 = "плагин строкой", arg2 = STRING_PLUGIN_SETTINGS_TEXT, arg3 = makeEmptyPluginSettingsFacts()),
        case(
            arg1 = "нестроковые в allow",
            arg2 = MIXED_ALLOW_SETTINGS_TEXT,
            arg3 = makeMixedAllowPluginSettingsFacts(),
        ),
    ) { name, text, expected ->
        makeFactsFile(
            fileSystem,
            path = SETTINGS_FACTS_PATH,
            text = text,
        )
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.getPluginSettings()
        }
    }

    withGivens(
        nameFn = { case -> "манифест: ${case.arg1}" },
        case(arg1 = "стандарт", arg2 = STANDARD_MANIFEST_TEXT, arg3 = makeStandardRepositoryPluginSettingsFacts()),
        case(arg1 = "другой плагин", arg2 = OTHER_MANIFEST_TEXT, arg3 = makeEmptyPluginSettingsFacts()),
    ) { name, text, expected ->
        makeFactsFile(
            fileSystem,
            path = MANIFEST_FACTS_PATH,
            text = text,
        )
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.getPluginSettings()
        }
    }

    given(name = "манифест не JSON") {
        makeFactsFile(
            fileSystem,
            path = MANIFEST_FACTS_PATH,
            text = BROKEN_MANIFEST_TEXT,
        )
        shouldThrowWithMessageTest<TaskError.Failure>(message = BROKEN_MANIFEST_MESSAGE) {
            facts.getPluginSettings()
        }
    }

    given(name = "на месте манифеста папка") {
        makeManifestFolder(fileSystem)
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNREADABLE_MANIFEST_MESSAGE) {
            facts.getPluginSettings()
        }
    }
})

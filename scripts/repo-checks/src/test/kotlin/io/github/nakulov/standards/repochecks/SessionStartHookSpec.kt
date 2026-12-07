package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec

// Вне стандарта: спека проверяет не класс, а bash-хук `hooks/session-start` — запускает его копию процессом во
// временной папке плагина с заглушкой установленного task в домашней папке. Подготовка и запуск — в
// SessionStartHookSpecData.
class SessionStartHookSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val plugin = makeHookPlugin(rules = mapOf("b.md" to "Правило Б\n", "a.md" to "Правило А\n"))
    val bare = makeHookPlugin(rules = emptyMap())

    shouldReturnTest(makeUpdatedRun(plugin), options = TestOptions(name = "task установлен — обновлён")) {
        makeHookRun(plugin, makeInstalledHome(code = 0))
    }

    shouldReturnTest(makeUpdateFailedRun(plugin), options = TestOptions(name = "обновление упало — сессия идёт")) {
        makeHookRun(plugin, makeInstalledHome(code = 1))
    }

    shouldReturnTest(makeNotInstalledRun(bare), options = TestOptions(name = "task не установлен — подсказка")) {
        makeHookRun(bare, makeTempDir(prefix = "home"))
    }
})

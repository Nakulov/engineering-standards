package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import java.io.ByteArrayOutputStream

class SystemConsoleSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val out = ByteArrayOutputStream()
    val err = ByteArrayOutputStream()
    val console = SystemConsole(out = makePrintStream(out), err = makePrintStream(err))

    given(name = "строка") {
        `when` {
            console.line(CONSOLE_LINE)
            then {
                out.toString(Charsets.UTF_8) shouldBe CONSOLE_LINE_OUTPUT
                err.toString(Charsets.UTF_8) shouldBe ""
            }
        }
    }

    given(name = "ошибка") {
        `when` {
            console.error(CONSOLE_ERROR)
            then {
                out.toString(Charsets.UTF_8) shouldBe ""
                err.toString(Charsets.UTF_8) shouldBe CONSOLE_ERROR_OUTPUT
            }
        }
    }
})

package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.ActionStatus
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.setup.StepResult
import io.github.nakulov.standards.setup.findRefusal
import io.github.nakulov.standards.setup.statusOf
import io.github.nakulov.standards.setup.toActionLine
import io.github.nakulov.standards.setup.toMessageLine
import io.github.nakulov.standards.setup.toOkLine
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.cli.runDecision

private const val MAX_PASSES = 3

/**
 * Исполнитель `setup`: окружение, затем [entries] по порядку, каждый сходится до следующего. Шаг ядра — проходы:
 * факты → решение → по действию `statusOf`: «исправлено» выполняется и печатает `report()`, остальное — `describe()`;
 * затем сообщения. Проход без выполненных действий — шаг сошёлся (`--check` не выполняет — один проход); повтор
 * строки шага не печатается, шаг без строк — `[ok] <область>`. Прежний шаг — один вызов, его строки как есть.
 */
class SetupRunner(
    private val facts: FactSource,
    private val entries: List<SetupEntry>,
    private val executor: ActionExecutor,
    private val console: Console,
) {

    /**
     * 0 — соответствует, 1 — отклонения или нужен `--confirm`. Отказ окружения — stderr и `ProgramResult(1)` до шагов;
     * шаг не сошёлся за 3 прохода и сбой действия — исключение для `TaskLauncher` (код 2).
     */
    fun run(mode: SetupMode): Int {
        val refusal = facts.getEnvironment()
            .findRefusal()
        if (refusal != null) {
            runDecision(
                refusal,
                executor,
                console,
            )
        }
        // Все элементы — до конца, а не до первого отклонения: отчёт полный.
        val failing = entries.map { entry -> hasFailingAfterEntry(entry, mode) }
        return if (true in failing) 1 else 0
    }

    private fun hasFailingAfterEntry(entry: SetupEntry, mode: SetupMode): Boolean {
        return when (entry) {
            is SetupEntry.Core -> hasFailingAfterCore(entry.step, mode)
            is SetupEntry.Legacy -> hasFailingAfterLegacy(entry.step, mode)
        }
    }

    private fun hasFailingAfterCore(step: SetupStep, mode: SetupMode): Boolean {
        // Строка → роняет ли она код; повтор строки в следующем проходе не печатается.
        val printed = mutableMapOf<String, Boolean>()
        var result = step.decide(facts)
        var pass = 1
        while (runPass(result, mode, printed) > 0) {
            if (pass == MAX_PASSES) {
                throw TaskError.Failure(message = "setup не сошёлся за $MAX_PASSES прохода: ${result.area}")
            }
            pass++
            result = step.decide(facts)
        }
        if (printed.isEmpty()) {
            console.line(result.toOkLine())
        }
        return true in printed.values
    }

    // Выполненных действий в проходе: 0 — шаг сошёлся.
    private fun runPass(
        result: StepResult,
        mode: SetupMode,
        printed: MutableMap<String, Boolean>,
    ): Int {
        var performed = 0
        result.actions.forEach { action ->
            val status = mode.statusOf(action)
            val isPerformed = status == ActionStatus.FIXED
            if (isPerformed) {
                executor.perform(action)
                performed++
            }
            val text = if (isPerformed) action.report() else action.describe()
            printOnce(
                line = result.toActionLine(status, text),
                isFailing = status.isFailing,
                printed = printed,
            )
        }
        result.messages.forEach { message ->
            printOnce(
                line = result.toMessageLine(message),
                isFailing = message.kind.isFailing,
                printed = printed,
            )
        }
        return performed
    }

    private fun printOnce(
        line: String,
        isFailing: Boolean,
        printed: MutableMap<String, Boolean>,
    ) {
        if (line in printed) return
        printed[line] = isFailing
        console.line(line)
    }

    // Прежний шаг — один вызов без проходов, снятия повторов и [ok]: вывод не меняется, пока шаг не переведён.
    private fun hasFailingAfterLegacy(step: Setup.Step, mode: SetupMode): Boolean {
        val findings = step.run(toLegacyMode(mode))
        findings.forEach { finding -> console.line(finding.line()) }
        return findings.any { finding -> finding.status.failing }
    }

    private fun toLegacyMode(mode: SetupMode): Setup.Mode {
        return when (mode) {
            SetupMode.CHECK -> Setup.Mode(apply = false, confirmed = false)
            SetupMode.APPLY -> Setup.Mode(apply = true, confirmed = false)
            SetupMode.CONFIRM -> Setup.Mode(apply = true, confirmed = true)
        }
    }
}

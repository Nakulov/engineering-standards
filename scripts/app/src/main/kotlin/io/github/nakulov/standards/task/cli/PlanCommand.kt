package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.clikt.parameters.types.int
import io.github.nakulov.standards.task.git.BranchName
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.plan.PlanRequest
import io.github.nakulov.standards.task.plan.collectPlanFacts
import io.github.nakulov.standards.task.plan.decidePlan
import java.nio.file.Path

private const val PLAN_HELP = "<N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; " +
    "задача из Backlog — в Groomed"

/**
 * `plan <N> <slug> [--long] --issue-parts <файл>`: утверждённый план — в ветку задачи, части — в тело задачи. Файл
 * частей — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2), slug не по правилам веток — сбой [BranchName]
 * (код 2).
 */
class PlanCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "plan") {

    private val directory: Path by requireObject()
    private val issue: Int by argument(name = "<N>").int()
    private val slug: String by argument(name = "<slug>")
    private val isLong: Boolean by option("--long", help = "ветка long/<N>-<slug>").flag()
    private val parts: String by option(
        "--issue-parts",
        metavar = "<файл>",
        help = "части плана для тела задачи",
    ).required()

    override fun help(context: Context): String {
        return PLAN_HELP
    }

    override fun run() {
        val branch = BranchName.of(
            issue = issue,
            slug = slug,
            long = isLong,
        )
        val request = PlanRequest(
            branch = branch,
            partsPath = directory.resolve(parts)
                .toString(),
        )
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectPlanFacts(workspace.getFactSource())
            .decidePlan(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

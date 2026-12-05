package io.github.nakulov.standards.task.plan

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.TaskLifecycle
import io.github.nakulov.standards.task.cli.TaskError

private const val TITLE_PREFIX = "# "
private const val ORIGIN = "origin/"
private const val BASE = "origin/dev"
private const val ADD = "Добавить"
private const val UPDATE = "Обновить"

/**
 * Факты `task plan`: [task] — задача, [body] — её тело, [branch] — ветка плана после `git fetch`; [plan] — текст
 * плана, [parts] — файл частей, `null` — файла нет.
 */
data class PlanFacts(
    val task: TaskFacts,
    val body: String,
    val branch: BranchFacts,
    val plan: String? = null,
    val parts: String? = null,
)

/**
 * Утверждённый план — в ветку задачи в `origin`, части — в тело задачи, локальный план удаляется, задача из Backlog —
 * в Groomed. Отказ: нет плана, заголовка или частей; задача закрыта или эпик; ветка открыта в копии или локальная не
 * сведена с `origin`; части не ложатся в тело.
 */
fun PlanFacts.decidePlan(request: PlanRequest): Decision {
    val refusal = findFileRefusal(request) ?: findTaskRefusal() ?: findBranchRefusal()
    return if (refusal != null) Decision.Refused(text = refusal) else decideMerge(request)
}

private fun PlanFacts.findFileRefusal(request: PlanRequest): String? {
    return when {
        plan == null -> "нет ${request.planPath} — сначала напишите план"
        findTitle() == null -> "в ${request.planPath} нет строки «# название»"
        parts == null -> "нет файла частей ${request.partsPath}"
        else -> null
    }
}

private fun PlanFacts.findTaskRefusal(): String? {
    return when {
        !task.isOpen -> "#${task.number} закрыта"
        task.isEpic -> "#${task.number} — эпик: план — на подзадачу"
        else -> null
    }
}

// Локальная впереди или разошлась — перевод на коммит плана стёр бы её коммиты.
private fun PlanFacts.findBranchRefusal(): String? {
    val name = branch.name
    return when {
        branch.openedAt != null ->
            "ветка $name открыта в ${branch.openedAt} — выполнение начато, план правит исполнитель"

        branch.hasLocal && !branch.hasRemote -> "локальная $name не отправлена в origin — отправьте её или удалите"

        branch.sync == Sync.AHEAD -> "локальная $name впереди $ORIGIN$name — отправьте её: git push"

        branch.sync == Sync.DIVERGED -> "локальная $name расходится с $ORIGIN$name — сведите вручную"

        else -> null
    }
}

private fun PlanFacts.findTitle(): String? {
    return plan?.lines()
        ?.firstOrNull { line -> line.startsWith(prefix = TITLE_PREFIX) }
        ?.removePrefix(prefix = TITLE_PREFIX)
        ?.trim()
}

// Части не ложатся в тело — отказ IssueParts; иначе план, тело, локальная копия и переход по таблице groomed.
private fun PlanFacts.decideMerge(request: PlanRequest): Decision {
    val merged = try {
        mergeBody(request)
    } catch (error: TaskError.Refusal) {
        return Decision.Refused(text = error.message.orEmpty())
    }
    // Таблица groomed не отказывает: из Backlog — перевод, из другого статуса — заметка.
    val status = TaskLifecycle.decideOnGroomed(task.number, task.status) as Decision.Proceed
    val actions = listOf(
        createSavePlan(request),
        GitHubAction.EditIssueBody(issue = task.number, body = merged),
        FileAction.DeleteFile(path = request.planPath),
    )
    return Decision.Proceed(actions = actions + status.actions, notes = status.notes)
}

private fun PlanFacts.mergeBody(request: PlanRequest): String {
    return IssueParts.merge(
        body = body,
        parts = parts.orEmpty(),
        planLine = "План: ветка `${branch.name}`, `${request.planPath}`",
    )
}

// Ветка уже в origin — план поверх неё; нет — от origin/dev. Локальная есть — переводится на результат.
private fun PlanFacts.createSavePlan(request: PlanRequest): GitAction.SavePlan {
    val name = branch.name
    val verb = if (branch.hasRemote) UPDATE else ADD
    return GitAction.SavePlan(
        branch = name,
        slug = request.branch.slug,
        planPath = request.planPath,
        base = if (branch.hasRemote) "$ORIGIN$name" else BASE,
        message = "$verb план: ${findTitle().orEmpty()}",
        isMovingLocal = branch.hasLocal,
    )
}

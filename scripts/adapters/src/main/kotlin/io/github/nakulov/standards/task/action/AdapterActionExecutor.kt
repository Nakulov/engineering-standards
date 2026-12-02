package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.github.Issues

/**
 * Исполнитель действий решения через адаптеры. Сбой останавливает выполнение на первом действии: ошибка адаптера
 * идёт дальше без обёртки, отката нет — повтор команды заново читает факты. Тип [Action] получает обработчик в PR
 * решения, которое его создаёт.
 */
class AdapterActionExecutor(
    private val issues: Issues,
    private val board: Board,
    private val console: Console,
) : ActionExecutor {

    override fun execute(actions: List<Action>, isDryRun: Boolean) {
        for (action in actions) {
            if (isDryRun) {
                console.line(action.describe())
            } else {
                perform(action)
                console.line(action.report())
            }
        }
    }

    private fun perform(action: Action) {
        when (action) {
            is Action.MoveCard -> moveCard(action)
        }
    }

    private fun moveCard(action: Action.MoveCard) {
        val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
        board.move(item, status = action.status.title)
    }
}

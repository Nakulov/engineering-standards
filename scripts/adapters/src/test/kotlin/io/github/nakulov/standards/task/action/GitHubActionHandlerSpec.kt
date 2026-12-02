package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.github.Issues
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitHubActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val issues = mockk<Issues> {
        every { nodeId(ISSUE) } returns NODE_ID
    }
    val board = mockk<Board> {
        every { item(issue = ISSUE, nodeId = NODE_ID) } returns makeItem()
    }
    val handler = GitHubActionHandler(issues, board)

    given(name = "перевод карточки") {
        justRun { board.move(makeItem(), status = IN_PROGRESS) }
        `when` {
            handler.perform(makeMoveToInProgress())
            then {
                verifySequence {
                    issues.nodeId(ISSUE)
                    board.item(issue = ISSUE, nodeId = NODE_ID)
                    board.move(makeItem(), status = IN_PROGRESS)
                }
            }
        }
    }
})

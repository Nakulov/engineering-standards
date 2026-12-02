package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.lifecycle.Status
import io.kotest.core.spec.style.BehaviorSpec

class GitHubActionSpec : BehaviorSpec({
    val moveCard = GitHubAction.MoveCard(issue = 163, status = Status.IN_REVIEW)

    shouldReturnTest(expected = "перевести #163 в «In review»") {
        moveCard.describe()
    }

    shouldReturnTest(expected = "#163 → In review") {
        moveCard.report()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "перевод карточки не удаляет")) {
        moveCard.isDestructive
    }
})

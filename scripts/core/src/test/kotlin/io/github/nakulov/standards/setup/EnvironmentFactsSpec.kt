package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.kotest.core.spec.style.BehaviorSpec

class EnvironmentFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "права токена: ${case.arg2.scopes}, администратор: ${case.arg2.isAdmin}" },
        case(arg1 = null, arg2 = makeReadyEnvironment()),
        case(arg1 = Decision.Refused(text = NO_REPO_MESSAGE), arg2 = makeNoRepoEnvironment()),
        case(arg1 = Decision.Refused(text = NO_PROJECT_MESSAGE), arg2 = makeNoProjectEnvironment()),
        case(arg1 = Decision.Refused(text = NO_SCOPES_MESSAGE), arg2 = makeNoScopesEnvironment()),
        case(arg1 = Decision.Refused(text = NOT_ADMIN_MESSAGE), arg2 = makeNotAdminEnvironment()),
    ) { expected, environment ->
        shouldReturnTest(expected) {
            environment.findRefusal()
        }
    }
})

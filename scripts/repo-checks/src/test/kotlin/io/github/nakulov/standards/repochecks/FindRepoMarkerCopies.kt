package io.github.nakulov.standards.repochecks

// Вне стандарта: пары файлов — факт о репозитории, а не данные случая: правило плагина → агенты с его копией
// (правила плагина грузятся только основной сессии).
private fun findRuleAgents(): Map<String, List<String>> {
    return mapOf(
        "bash-commands" to listOf(
            "plan-executor",
            "implementation-reviewer",
            "test-reviewer",
            "standards-reviewer",
        ),
        "bank" to listOf(
            "plan-executor",
            "plan-reviewer",
            "standards-reviewer",
        ),
    )
}

/** Пары файлов репозитория, у которых блоки с маркерами — копии 1 в 1. */
fun findRepoMarkerCopies(): List<MarkerCopies> {
    val skillCopies = listOf(
        MarkerCopies(
            source = "skills/decompose/SKILL.md",
            copy = "agents/plan-reviewer.md",
            prefix = "plan",
        ),
        MarkerCopies(
            source = "skills/execute/SKILL.md",
            copy = "agents/plan-executor.md",
            prefix = "execute",
        ),
    )
    val ruleCopies = findRuleAgents().flatMap { (rule, agents) ->
        agents.map { agent ->
            MarkerCopies(
                source = "rules/$rule.md",
                copy = "agents/$agent.md",
                prefix = "rules:$rule",
            )
        }
    }
    val reviewers = listOf(
        "implementation-reviewer",
        "test-reviewer",
        "standards-reviewer",
    )
    val agentCopies = reviewers.map { reviewer ->
        MarkerCopies(
            source = "agents/plan-executor.md",
            copy = "agents/$reviewer.md",
            prefix = "agents",
        )
    }
    return skillCopies + ruleCopies + agentCopies
}

package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

// Вне стандарта: спека проверяет не класс, а пары файлов — блоки между маркерами в них копии 1 в 1:
// `plan:*` — `skills/decompose/SKILL.md` и `agents/plan-reviewer.md`,
// `execute:*` — `skills/execute/SKILL.md` и `agents/plan-executor.md`,
// `rules:<правило>` — `rules/<правило>.md` и агенты, которым оно нужно: правила плагина грузятся только
// основной сессии,
// `agents:*` — `agents/plan-executor.md`, 3 ревьюера и `agents/review-fixer.md`.
// Пары файлов — в FindRepoMarkerCopies, чтение блоков — в ReadMarkerBlocks, сравнение — в FindMarkerMismatches.
class MarkersSpec : BehaviorSpec({
    shouldReturnTest(
        expected = emptyList<String>(),
        options = TestOptions(name = "блоки plan:*, execute:*, rules:* и agents:* — копии 1 в 1"),
    ) {
        findMarkerMismatches(copies = findRepoMarkerCopies())
    }

    shouldReturnTest(
        expected = listOf(
            "agents:working-folder",
            "execute:unit",
            "plan:coverage",
            "plan:decomposition",
            "plan:granularity",
            "plan:no-stubs",
            "plan:types",
            "rules:bank",
            "rules:bash-commands",
        ),
        options = TestOptions(name = "в источниках все блоки plan:*, execute:*, rules:* и agents:*"),
    ) {
        findSourceMarkers(copies = findRepoMarkerCopies())
    }
})

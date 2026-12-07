package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.newtask.IssueTemplate
import io.kotest.core.spec.style.BehaviorSpec

// Вне стандарта: спека проверяет не класс, а файлы шаблонов `templates/**` — в них нет конкретного содержимого
// (итоги груминга попали в шаблон задачи и прошли ревью): поиск — в FindConcreteContent.
// Второй тест: у каждого шаблона задачи есть метка типа в `labels.yml` — иначе `task new` сломается только в чужом
// репозитории (FindTemplatesWithoutLabel). Третий — метка настоящего шаблона каждого типа (ReadProjectTemplate).
class TemplatesSpec : BehaviorSpec({
    shouldReturnTest(
        expected = emptyMap<String, List<String>>(),
        options = TestOptions(name = "нет дат и #N вне комментариев"),
    ) {
        findConcreteContent()
    }

    shouldReturnTest(
        expected = emptyList<String>(),
        options = TestOptions(name = "метка каждого шаблона — в labels.yml"),
    ) {
        findTemplatesWithoutLabel()
    }

    // Настоящие шаблоны репозитория: у каждого типа — своя метка.
    withGivens(
        nameFn = { case -> "метка шаблона проекта: ${case.arg2}" },
        case(arg1 = "type:task", arg2 = "task"),
        case(arg1 = "type:bug", arg2 = "bug"),
        case(arg1 = "type:epic", arg2 = "epic"),
        case(arg1 = "type:research", arg2 = "research"),
    ) { expected, type ->
        shouldReturnTest(expected) {
            IssueTemplate.findTypeLabel(readProjectTemplate(type))
        }
    }
})

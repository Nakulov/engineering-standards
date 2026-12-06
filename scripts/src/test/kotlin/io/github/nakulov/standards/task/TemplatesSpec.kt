package io.github.nakulov.standards.task

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.newtask.IssueTemplate
import io.kotest.core.spec.style.BehaviorSpec

// Вне стандарта: спека проверяет не класс, а файлы шаблонов `templates/**` — в них нет конкретного содержимого
// (#35: итоги груминга #6 попали в шаблон задачи и прошли ревью и `diff`). Чтение и поиск — в TemplatesSpecData.
// Второй тест (#8): у каждого шаблона задачи есть метка типа в `labels.yml` — иначе `task new` сломается только в
// чужом репозитории. Переносится в проверку шаблонов CI (#10).
class TemplatesSpec :
    BehaviorSpec({
        shouldReturnTest(emptyMap<String, List<String>>(), options = TestOptions(name = "нет дат и #N вне комментариев")) {
            findConcreteContent()
        }

        shouldReturnTest(emptyList<String>(), options = TestOptions(name = "метка каждого шаблона — в labels.yml")) {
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
                IssueTemplate.findTypeLabel(makeProjectTemplateText(type))
            }
        }
    })

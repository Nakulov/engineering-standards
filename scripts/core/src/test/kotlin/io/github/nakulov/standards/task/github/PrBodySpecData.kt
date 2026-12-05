package io.github.nakulov.standards.task.github

const val PR_BODY_PART_OF_LINK = "Part of #13"
const val PR_BODY_CLOSES_LINK = "Closes #13"
const val PR_BODY_QUOTED_LINK = "Closes #41"
const val PR_BODY_CHECK = "./gradlew :core:test"
const val PR_BODY_TEXT = "<!-- Заголовок — что стало. -->\nCloses #\n<!-- Задача в одном PR — Closes #N. -->\n\n" +
    "## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:** <!-- заполняет task pr: команды и результат -->\n**Вручную:**\n- [ ] Черновик открыт.\n"
const val PR_BODY_COMPOSED = "Part of #13\n\n## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:**\n- `./gradlew :core:test` — прошла\n**Вручную:**\n- [ ] Черновик открыт.\n"
const val PR_BODY_NO_CHECKS = "Closes #13\n\n## Что меняет PR\n\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:** нет\n**Вручную:**\n- [ ] Черновик открыт.\n"

// Подсказка между пустыми строками: одна пустая строка остаётся.
const val PR_BODY_NO_LINK_TEXT = "## Что меняет PR\n\n<!-- подсказка -->\n\nБез заготовки связи.\n\n## Проверки\n" +
    "**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
const val PR_BODY_NO_LINK = "Closes #13\n## Что меняет PR\n\nБез заготовки связи.\n\n## Проверки\n" +
    "**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n"

// Остаются: комментарий внутри строки, в `коде`, в блоке ```, с текстом после -->, без -->; многострочный — вырезается.
const val PR_BODY_QUOTED_TEXT = "Closes #\n<!-- подсказка\nна две строки -->\n\n## Что меняет PR\n\n" +
    "Заготовка `<!-- - что — почему -->` в шаблоне. <!-- не вся строка -->\n<!-- подсказка --> и текст после\n\n" +
    "```\n<!-- пример из шаблона -->\n```\n\n## Проверки\n**Автоматически:** <!-- заполняет task pr -->\n" +
    "**Вручную:**\n- [ ] Нет.\n<!-- без конца\n"
const val PR_BODY_QUOTED = "Closes #41\n\n## Что меняет PR\n\n" +
    "Заготовка `<!-- - что — почему -->` в шаблоне. <!-- не вся строка -->\n<!-- подсказка --> и текст после\n\n" +
    "```\n<!-- пример из шаблона -->\n```\n\n## Проверки\n**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n" +
    "<!-- без конца\n"
const val PR_BODY_NO_AUTOMATIC_TEXT = "## Что меняет PR\n\nБез раздела проверок.\n"
const val PR_BODY_NO_AUTOMATIC_MESSAGE = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

fun makePrBodyChecks(): List<String> {
    return listOf(element = PR_BODY_CHECK)
}

package io.github.nakulov.standards.setup

private const val AREA = "файлы"
private const val FOREIGN = "шаблон вне стандарта:"

/**
 * Факты копий стандарта: [copies] — шаблоны задач и PR в `.github/` (GitHub читает их только из репозитория),
 * `.editorconfig` (IDE читает его только из проекта); [issueTemplates] — пути файлов `.github/ISSUE_TEMPLATE/`
 * проекта.
 */
data class StandardFilesFacts(
    val copies: List<FileCopy>,
    val issueTemplates: List<String>,
)

/**
 * Точные копии стандарта в проекте: расходятся — запись в рабочую копию, в проект она попадает через задачу и PR.
 * Шаблон задачи вне стандарта только называется.
 */
fun StandardFilesFacts.decideStandardFiles(): StepResult {
    val targets = copies.map { copy -> copy.target }
    val notes = issueTemplates.filter { path -> path !in targets }
        .sorted()
        .map { path -> StepMessage(kind = MessageKind.NOTE, text = "$FOREIGN $path") }
    return StepResult(
        area = AREA,
        actions = copies.toWrites(),
        messages = notes,
    )
}

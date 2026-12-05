package io.github.nakulov.standards.task.plan

import io.github.nakulov.standards.task.git.BranchName

/** Аргументы `task plan`: ветка плана [branch] и файл частей задачи [partsPath] — абсолютный путь. */
data class PlanRequest(
    val branch: BranchName,
    val partsPath: String,
) {

    val planPath: String
        get() = "plans/${branch.slug}.md"
}

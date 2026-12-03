package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}/git/ref/heads/<ветка>`: объект, на который указывает ветка. */
@Serializable
data class RefResponse(
    @SerialName("object")
    val target: RefObjectDto,
)

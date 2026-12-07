package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh repo view --json owner,name`. */
@Serializable
data class RepositoryNameResponse(
    @SerialName("owner")
    val owner: OwnerLoginDto,
    @SerialName("name")
    val name: String,
)

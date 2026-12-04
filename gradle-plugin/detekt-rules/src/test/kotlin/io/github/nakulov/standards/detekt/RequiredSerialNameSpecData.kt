package io.github.nakulov.standards.detekt

const val UNNAMED_FIELDS_CODE = """
package sample

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    @SerialName("id")
    val id: Long,
    val name: String,
    @Serializable(with = KopecksSerializer::class)
    val price: Long,
) {

    var nickname: String = "none"
}

@Serializable
enum class Role {
    @SerialName("admin")
    ADMIN,
    GUEST,
}
"""

const val NAMED_FIELDS_CODE = """
package sample

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class UserDto(
    @SerialName("id")
    val id: Long,
    @Transient
    val cache: String = "none",
) {

    @SerialName("nickname")
    var nickname: String = "none"

    val title: String
        get() = "user"

    val label: String by lazy { "user" }
}

@Serializable
enum class Role {
    @SerialName("admin")
    ADMIN,
}
"""

const val CLASS_SERIALIZER_CODE = """
package sample

import kotlinx.serialization.Serializable

@Serializable(with = PriceSerializer::class)
data class PriceDto(
    val amount: Long,
)
"""

const val NOT_SERIALIZABLE_CODE = """
package sample

data class Account(
    val name: String,
)
"""

const val ABSTRACT_FIELDS_CODE = """
package sample

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class EventDto {

    abstract val id: Long
}

@Serializable
sealed interface PayloadDto {

    val kind: String
}

@Serializable
@SerialName("click")
data class ClickDto(
    @SerialName("id")
    override val id: Long,
) : EventDto()
"""

// Плагин kotlinx.serialization такой код не скомпилирует (параметр без val): он нужен только разбору правилом,
// чтобы проверить ветку «параметр без val и var — не поле».
const val PLAIN_PARAMETER_CODE = """
package sample

import kotlinx.serialization.Serializable

@Serializable
class SeedDto(
    seed: Int,
) {

    init {
        check(seed > 0)
    }
}
"""

fun makeUnnamedFieldsFindings(): List<String> {
    return listOf(
        "11:9 KT-CLASS-11. «name»: без @SerialName — переименование меняет ключ JSON.",
        "13:9 KT-CLASS-11. «price»: без @SerialName — переименование меняет ключ JSON.",
        "16:9 KT-CLASS-11. «nickname»: без @SerialName — переименование меняет ключ JSON.",
        "23:5 KT-CLASS-11. «GUEST»: без @SerialName — переименование меняет ключ JSON.",
    )
}

package io.github.nakulov.standards.detekt

const val REIFIED_SERIALIZER_MESSAGE =
    "KT-CLASS-12. `X.serializer()` → `serializer<X>()`: сгенерированный метод не виден анализу detekt."

const val GENERATED_SERIALIZER_CODE = """
val items = decode(IssueItemsDto.serializer(), text)
"""

const val GENERIC_SERIALIZER_CODE = """
val pages = GraphqlResponse.serializer(IssueItemsDto.serializer())
"""

const val JSON_ELEMENT_SERIALIZER_CODE = """
val text = Json.encodeToString(JsonElement.serializer(), settings)
"""

const val BUILTIN_SERIALIZER_CODE = """
val names = ListSerializer(String.serializer())
"""

const val QUALIFIED_SERIALIZER_CODE = """
val element = kotlinx.serialization.json.JsonElement.serializer()
"""

const val REIFIED_SERIALIZER_CODE = """
val items = decode(serializer<IssueItemsDto>(), text)
"""

const val MODULE_SERIALIZER_CODE = """
val any = module.serializer(type)
"""

const val LIST_SERIALIZER_CODE = """
val names = ListSerializer(serializer<String>())
"""

const val TYPED_CLASS_SERIALIZER_CODE = """
val item = Companion.serializer<Item>()
"""

const val LOWERCASE_QUALIFIED_SERIALIZER_CODE = """
val item = foo.bar.serializer()
"""

fun makeGeneratedSerializerFindings(): List<String> {
    return listOf(
        "2:20 $REIFIED_SERIALIZER_MESSAGE",
    )
}

fun makeGenericSerializerFindings(): List<String> {
    return listOf(
        "2:40 $REIFIED_SERIALIZER_MESSAGE",
        "2:13 $REIFIED_SERIALIZER_MESSAGE",
    )
}

fun makeJsonElementSerializerFindings(): List<String> {
    return listOf(
        "2:32 $REIFIED_SERIALIZER_MESSAGE",
    )
}

fun makeBuiltinSerializerFindings(): List<String> {
    return listOf(
        "2:28 $REIFIED_SERIALIZER_MESSAGE",
    )
}

fun makeQualifiedSerializerFindings(): List<String> {
    return listOf(
        "2:15 $REIFIED_SERIALIZER_MESSAGE",
    )
}

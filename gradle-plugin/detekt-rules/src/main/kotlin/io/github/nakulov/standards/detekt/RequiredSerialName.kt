package io.github.nakulov.standards.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtAnnotated
import org.jetbrains.kotlin.psi.KtAnnotationEntry
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtProperty

private const val RULE_ID = "KT-CLASS-11"
private const val SERIALIZABLE = "Serializable"
private const val SERIAL_NAME = "SerialName"
private const val TRANSIENT = "Transient"

internal class RequiredSerialName(
    config: Config,
) : Rule(
    config,
    description = "$RULE_ID. У поля и константы enum класса с @$SERIALIZABLE — @$SERIAL_NAME.",
) {

    override fun visitClass(klass: KtClass) {
        super.visitClass(klass)
        if (!isPlainSerializable(klass)) return
        findSerializedDeclarations(klass)
            .filter { declaration -> findAnnotation(declaration, SERIAL_NAME) == null }
            .forEach { declaration -> reportDeclaration(declaration) }
    }

    // @Serializable(with = …) на классе: формат задаёт свой сериализатор, имена полей ему не нужны.
    private fun isPlainSerializable(klass: KtClass): Boolean {
        val annotation = findAnnotation(klass, SERIALIZABLE) ?: return false
        return annotation.valueArguments
            .isEmpty()
    }

    private fun findSerializedDeclarations(klass: KtClass): List<KtNamedDeclaration> {
        return findCandidates(klass)
            .filter { declaration -> findAnnotation(declaration, TRANSIENT) == null }
    }

    private fun findCandidates(klass: KtClass): List<KtNamedDeclaration> {
        if (klass.isEnum()) {
            return klass.declarations
                .filterIsInstance<KtEnumEntry>()
        }
        val parameters: List<KtNamedDeclaration> = klass.primaryConstructorParameters
            .filter { parameter -> parameter.hasValOrVar() }
        if (klass.isInterface()) return parameters
        val properties = klass.getProperties()
            .filter { property -> hasBackingField(property) }
        return parameters + properties
    }

    // Свойство без поля хранения (`val title get() = …`), делегат (`by lazy { … }`) и абстрактное
    // свойство (`abstract val`, свойство interface) kotlinx не сериализует: ключ задаёт переопределение.
    private fun hasBackingField(property: KtProperty): Boolean {
        if (property.hasDelegate() || property.hasModifier(KtTokens.ABSTRACT_KEYWORD)) return false
        return property.hasInitializer() || property.getter == null
    }

    private fun findAnnotation(declaration: KtAnnotated, name: String): KtAnnotationEntry? {
        return declaration.annotationEntries
            .firstOrNull { entry -> getShortName(entry) == name }
    }

    private fun getShortName(entry: KtAnnotationEntry): String? {
        return entry.shortName
            ?.asString()
    }

    private fun reportDeclaration(declaration: KtNamedDeclaration) {
        val entity = Entity.atName(declaration)
        val message = "$RULE_ID. «${declaration.name}»: без @$SERIAL_NAME — переименование меняет ключ JSON."
        val finding = Finding(entity, message)
        report(finding)
    }
}

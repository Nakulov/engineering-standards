package io.github.nakulov.standards.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression

private const val RULE_ID = "KT-CLASS-12"
private const val SERIALIZER = "serializer"
private const val MESSAGE =
    "$RULE_ID. `X.serializer()` → `serializer<X>()`: сгенерированный метод не виден анализу detekt."

internal class ReifiedSerializer(
    config: Config,
) : Rule(
    config,
    description = "$RULE_ID. Сериализатор — `serializer<T>()`, не сгенерированный `X.serializer()`.",
) {

    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        val call = expression.selectorExpression as? KtCallExpression ?: return
        if (!isGeneratedSerializer(call, expression.receiverExpression)) return
        val entity = Entity.from(expression)
        val finding = Finding(entity, MESSAGE)
        report(finding)
    }

    private fun isGeneratedSerializer(call: KtCallExpression, receiver: KtExpression): Boolean {
        val name = call.calleeExpression
            ?.text
        return name == SERIALIZER && call.typeArguments.isEmpty() && isClassName(receiver)
    }

    // Составной получатель (`kotlinx.serialization.json.JsonElement`) — класс по последнему сегменту.
    private fun isClassName(receiver: KtExpression): Boolean {
        val name = (receiver as? KtDotQualifiedExpression)?.selectorExpression ?: receiver
        return name.text
            .first()
            .isUpperCase()
    }
}

package sample

// Вместо Kotest: правила стандарта узнают спеку по короткому имени супертипа, библиотека образцу не нужна.
open class BehaviorSpec(
    bodyConsumer: BehaviorSpec.() -> Unit,
) {

    init {
        bodyConsumer()
    }
}

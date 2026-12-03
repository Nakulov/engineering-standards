package io.github.nakulov.standards.setup

/**
 * Прежние шаги `setup` до перевода на схему ядра: шаг и его режим. Выполняет их исполнитель `SetupRunner` в `:app`
 * одним вызовом; переведённый шаг становится шагом ядра и уходит отсюда.
 */
object Setup {

    /** Шаг стандарта: сверяет свою часть репозитория и, если [Mode.apply], исправляет. */
    fun interface Step {

        fun run(mode: Mode): List<Finding>
    }

    /** [apply] — исправлять, иначе только сверять; [confirmed] — разрешены удаляющие шаги. */
    data class Mode(
        val apply: Boolean,
        val confirmed: Boolean,
    )
}

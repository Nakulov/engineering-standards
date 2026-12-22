package sample

class NamesSpec : BehaviorSpec({
    val names = listOf("Аня", "Боря")
    every { check(names.isNotEmpty()) }
})

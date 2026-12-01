// Прежний код до переноса по слоям — в папке scripts/.
include("scripts")

// Модули по слоям — в папках scripts/<модуль>, пути Gradle — :<модуль>.
fun includeModule(name: String) {
    include(name)
    project(/* path = */ ":$name").projectDir = rootDir.resolve(relative = "scripts/$name")
}

includeModule(name = "core")
includeModule(name = "adapters")
includeModule(name = "app")
includeModule(name = "repo-checks")

// Плагины модулей — один раз на сборку: без apply false каждый модуль грузит Kotlin Gradle Plugin своим загрузчиком
// классов, и модули видят разные копии плагина.
plugins {
    // Задача check у корня: к ней привязаны проверки сборки gradle-plugin ниже.
    base
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
}

// Сборка gradle-plugin/ подключена через pluginManagement, и её модули в check по имени задачи не попадают: один
// ./gradlew check — локально и в CI — проверяет и их.
val pluginBuild = gradle.includedBuild(/* name = */ "gradle-plugin")
tasks.named(/* name = */ "check") {
    dependsOn(pluginBuild.task(/* path = */ ":detekt-rules:check"))
    dependsOn(pluginBuild.task(/* path = */ ":conventions:check"))
}

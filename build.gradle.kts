// Плагины модулей — один раз на сборку: без apply false каждый модуль грузит Kotlin Gradle Plugin своим загрузчиком
// классов, и модули видят разные копии плагина.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
}

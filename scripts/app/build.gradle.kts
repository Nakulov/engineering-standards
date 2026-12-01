plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
    id(/* id = */ "standards.kotlin")
}

// Dagger — только здесь: классы :core и :adapters без аннотаций, сюда они подключаются через @Provides.
dependencies {
    implementation(project(/* path = */ ":core"))
    implementation(project(/* path = */ ":adapters"))
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
}

// Порог — 0: модуль пуст; замер ставит подзадача, которая переносит команды (KT-TEST-7).
standards {
    coverageMinBound = 0
}

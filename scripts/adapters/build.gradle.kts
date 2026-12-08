plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    `java-test-fixtures`
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    implementation(projects.core)
    implementation(libs.jakarta.inject)
    implementation(libs.kaml)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
    testImplementation(libs.kotestkit.serialization)
    testImplementation(libs.mockk)
}

// Запрет внешнего мира вне адаптеров — поверх конфига стандарта.
extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
    config.from(rootProject.file(/* path = */ "scripts/detekt.yml"))
}

// Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
tasks.test {
    useJUnitPlatform()
}

// Порог — замер после переноса адаптеров с округлением вниз (KT-TEST-7). Поднимается, не снижается; 99 → 98 с согласия пользователя — замер 98.9977 упал ниже 99 до #227.
standards {
    coverageMinBound = 98
}

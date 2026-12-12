plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("standards.kotlin")
}

// KMP-модуль только с целью JVM: check проходит; находку desktopMain держит бейзлайн своей задачи —
// detekt-baseline-mainDesktop.xml.
kotlin {
    jvm("desktop")
}

// Тестов в образце нет: порог 0 — образец проверяет состав check и бейзлайн, а не покрытие.
standards {
    coverageMinBound = 0
}

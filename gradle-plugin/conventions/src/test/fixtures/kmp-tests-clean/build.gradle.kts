plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("standards.kotlin")
}

// Тесты KMP лежат в src/desktopTest: спека одной строкой и файл данных больше чем с 20 функциями проходят detekt.
kotlin {
    jvm(name = "desktop")
}

// Образец проверяет только detekt тестов: порог 0.
standards {
    coverageMinBound = 0
}

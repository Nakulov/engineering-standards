plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("standards.kotlin")
}

// Заглушка вне блока мока в src/desktopTest — находка правил тестов; пакет test в src/commonMain — основной код,
// исключения для тестов на него не действуют.
kotlin {
    jvm(name = "desktop")
}

// Образец проверяет только detekt: порог 0.
standards {
    coverageMinBound = 0
}

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("standards.kotlin")
}

// Чистый KMP-модуль с целями JVM и Android: check проходит.
kotlin {
    jvm("desktop")
    android {
        namespace = "sample.clean"
        compileSdk = 36
        minSdk = 23
    }
}

// Тестов в образце нет: порог 0 — образец проверяет состав check, а не покрытие.
standards {
    coverageMinBound = 0
}

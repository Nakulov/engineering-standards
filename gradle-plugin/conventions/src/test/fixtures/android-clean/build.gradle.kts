plugins {
    id("com.android.application")
    id("standards.kotlin")
}

// Приложение на встроенном Kotlin AGP 9, без плагина Kotlin: check проходит и анализирует оба варианта сборки.
android {
    namespace = "sample.clean"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
    }
}

// Тестов в образце нет: порог 0 — образец проверяет состав check, а не покрытие.
standards {
    coverageMinBound = 0
}

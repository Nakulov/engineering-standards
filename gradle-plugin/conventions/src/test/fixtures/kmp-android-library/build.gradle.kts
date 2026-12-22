// com.android.library стоит раньше multiplatform: ветка Android подключается, когда о KMP ещё неизвестно.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.multiplatform")
    id("standards.kotlin")
}

// KMP с androidTarget() на AGP без встроенного Kotlin: detektMain и detektTest в нём не создаются — check их не ждёт.
kotlin {
    androidTarget()
}

android {
    namespace = "sample.kmplibrary"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
    }
}

// Тестов в образце нет: порог 0 — образец проверяет состав check, а не покрытие.
standards {
    coverageMinBound = 0
}

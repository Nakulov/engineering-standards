plugins {
    id("com.android.library")
    id("standards.kotlin")
}

// Нарушение только в src/release: check падает на detektRelease — анализируется не только debug.
android {
    namespace = "sample.violation"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
    }
}

// Тестов в образце нет: порог 0, чтобы check падал только на находке detekt.
standards {
    coverageMinBound = 0
}

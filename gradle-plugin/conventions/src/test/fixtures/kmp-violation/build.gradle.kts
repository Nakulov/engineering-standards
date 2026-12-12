plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("standards.kotlin")
}

// Нарушение только в androidMain: check падает на detektMainAndroid — Android-цель анализируется с типами.
kotlin {
    jvm("desktop")
    android {
        namespace = "sample.violation"
        compileSdk = 36
        minSdk = 23
    }
}

// Тестов в образце нет: порог 0, чтобы check падал только на находке detekt.
standards {
    coverageMinBound = 0
}

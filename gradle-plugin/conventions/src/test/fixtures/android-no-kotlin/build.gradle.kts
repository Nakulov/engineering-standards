plugins {
    id("com.android.library")
    id("standards.kotlin")
}

// Встроенный Kotlin отключён в gradle.properties: плагин называет причину, а не падает на ненайденной detektTest.
android {
    namespace = "sample.nokotlin"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
    }
}

standards {
    coverageMinBound = 0
}

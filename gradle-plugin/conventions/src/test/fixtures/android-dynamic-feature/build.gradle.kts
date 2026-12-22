plugins {
    id("com.android.dynamic-feature")
    id("standards.kotlin")
}

// Расширение kotlin здесь есть — от встроенного Kotlin, а ветки для id нет: без ошибки check остался бы без detekt.
android {
    namespace = "sample.dynamicfeature"
    compileSdk = 36
    defaultConfig {
        minSdk = 23
    }
}

standards {
    coverageMinBound = 0
}

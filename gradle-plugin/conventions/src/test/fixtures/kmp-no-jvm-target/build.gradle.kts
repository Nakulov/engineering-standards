plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("standards.kotlin")
}

// Только JS: detekt с анализом типов и Kover работают на целях JVM и Android — плагин стандарта отказывает.
kotlin {
    js {
        nodejs()
    }
}

standards {
    coverageMinBound = 0
}

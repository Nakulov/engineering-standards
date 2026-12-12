import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-gradle-plugin`
    `maven-publish`
}

// Группа — та же, что у detekt-rules: POM плагина ссылается на правила. Версию задаёт CI: -Pversion=<сборка dev или выпуск>.
group = "io.github.nakulov.standards"

// Kotlin DSL проекта читает классы плагина компилятором Gradle: метаданные — не новее Kotlin внутри Gradle.
kotlin {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        apiVersion.set(KotlinVersion.KOTLIN_2_2)
    }
}

// Плагины Kotlin и AGP для проектов-образцов TestKit: на одном classpath с плагином, иначе detekt не видит их классы.
val testPluginClasspath: Configuration by configurations.creating

dependencies {
    implementation(project(":detekt-rules"))
    implementation(libs.detekt.gradle.plugin)
    implementation(libs.kover.gradle.plugin)
    // Цели KMP — из API Kotlin-плагина проекта: плагин стандарта Kotlin не применяет и не тянет свою версию.
    compileOnly(libs.kotlin.gradle.plugin)

    testImplementation(libs.kotestkit)
    testPluginClasspath(libs.kotlin.gradle.plugin)
    testPluginClasspath(libs.android.gradle.plugin)
}

gradlePlugin {
    plugins {
        create("standardsKotlin") {
            id = "standards.kotlin"
            implementationClass = "io.github.nakulov.standards.gradle.StandardsKotlinPlugin"
        }
    }
}

tasks.pluginUnderTestMetadata {
    pluginClasspath.from(testPluginClasspath)
}

// Проекты-образцы TestKit: путь — тестам, содержимое — входы теста (без их build и кэшей).
tasks.test {
    useJUnitPlatform()
    val fixtures = file("src/test/fixtures")
    systemProperty("standards.fixtures", fixtures.absolutePath)
    val fixtureFiles = fileTree(fixtures) {
        exclude("**/build/**", "**/.gradle/**", "**/.kotlin/**")
    }
    inputs.files(fixtureFiles)
}

// Публикации — от java-gradle-plugin: jar плагина (pluginMaven) и маркер standards.kotlin для plugins { id(…) version … }.
// Публикует CI (.github/workflows/publish-gradle-plugin.yml).
publishing {
    repositories {
        maven {
            name = "gitHubPackages"
            url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
            // orNull: сборку подключает includeBuild корня, без токена она должна настраиваться — токен нужен только публикации.
            credentials {
                username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                    .orNull
                password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                    .orNull
            }
        }
    }
}

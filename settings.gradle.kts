pluginManagement {
    // Плагин соглашений стандарта standards.kotlin и свои правила detekt — сборка gradle-plugin/.
    includeBuild("gradle-plugin")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
plugins {
    // Версия строкой, а не из gradle/libs.versions.toml: в plugins {} файла settings каталог ещё недоступен.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()

        // KotestKit нужен только тестам: без учётных данных настройка не падает — так собираются task и плагин в CI.
        maven {
            url = uri("https://maven.pkg.github.com/Nakulov/KotestKit")
            credentials {
                username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                    .orNull
                password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                    .orNull
            }
        }
    }
}

// Ссылки на модули без строк: projects.core вместо project(":core"); опечатку ловит компилятор.
enableFeaturePreview(/* name = */ "TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "engineering-standards"

// Модули сборки — отдельным файлом: его же читает сверка scripts/ARCHITECTURE.md.
apply(from = "modules.settings.gradle.kts")

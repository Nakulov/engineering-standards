plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

// Группа — та же, что у conventions: плагин тянет правила по своему POM. Версию задаёт CI: -Pversion=<сборка dev или выпуск>.
group = "io.github.nakulov.standards"

dependencies {
    compileOnly(libs.detekt.api)

    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(libs.kotestkit)
}

tasks.test {
    useJUnitPlatform()
}

// Правила — отдельным артефактом: проект получает их зависимостью плагина conventions. Публикует CI
// (.github/workflows/publish-gradle-plugin.yml).
publishing {
    publications {
        create<MavenPublication>(/* name = */ "detektRules") {
            from(components["java"])
        }
    }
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

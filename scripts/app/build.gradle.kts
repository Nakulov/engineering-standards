plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
    application
    alias(libs.plugins.standards.kotlin)
    `maven-publish`
}

// Номер версии установки: CI передаёт номер сборки dev или выпуска (-Ptask.version=…); локальная сборка —
// 0.0.0-SNAPSHOT, младше любой опубликованной: task update ставит поверх неё опубликованную версию.
version = providers.gradleProperty(/* propertyName = */ "task.version")
    .getOrElse(/* defaultValue = */ "0.0.0-SNAPSHOT")

application {
    applicationName = "task"
    mainClass = "io.github.nakulov.standards.task.cli.MainKt"
}

// Номер версии — файлом VERSION в корне установки: по нему task update сравнивает установленную версию с последней.
val versionFile = tasks.register(/* name = */ "taskVersionFile") {
    val file = layout.buildDirectory.file(/* path = */ "task-version/VERSION")
    val value = version.toString()
    inputs.property(/* name = */ "version", value)
    outputs.file(file)
    doLast {
        file.get().asFile.writeText(text = "$value\n")
    }
}

// Шаблоны плагина — внутри установки, той же версии, что и код: task stage и setup читают их от корня установки.
distributions {
    main {
        distributionBaseName = "task"
        contents {
            from(rootProject.file(/* path = */ "templates")) {
                into(/* destPath = */ "templates")
            }
            from(versionFile)
        }
    }
}

// Установка — одна на пользователя; ссылку ~/.local/bin/task на её bin/task ставит task setup.
val home = providers.systemProperty(/* propertyName = */ "user.home")
    .get()
tasks.installDist {
    destinationDir = file(/* path = */ "$home/.local/share/engineering-standards/task")
}

// Архив установки — в GitHub Packages: task update скачивает его по номеру версии. Публикует CI
// (.github/workflows/publish-task.yml).
publishing {
    publications {
        create<MavenPublication>(/* name = */ "task") {
            groupId = "io.github.nakulov.standards"
            artifactId = "task"
            artifact(tasks.distZip)
        }
    }
    repositories {
        maven {
            name = "gitHubPackages"
            url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
            // Учётные данные нужны только публикации: без них настройка не падает — сборка без токена.
            credentials {
                username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                    .orNull
                password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                    .orNull
            }
        }
    }
}

// Dagger 2 — только здесь. Адаптеры подключаются своим @Inject (jakarta.inject) и @Binds, классы :core — через @Provides.
dependencies {
    implementation(projects.core)
    implementation(projects.adapters)
    // Разбор аргументов: только clikt-core — без mordant и цветного вывода (#164, решение 2).
    implementation(libs.clikt.core)
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
    testImplementation(libs.kotestkit)
    testImplementation(libs.jimfs)
    testImplementation(libs.mockk)
}

// Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
tasks.test {
    useJUnitPlatform()
}

// Запрет внешнего мира вне адаптеров — поверх конфига стандарта.
extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
    config.from(rootProject.file(/* path = */ "scripts/detekt.yml"))
}

// Порог — замер после корня Clikt и графа Dagger с округлением вниз (KT-TEST-7). Поднимается, не снижается.
standards {
    coverageMinBound = 82
}

kover {
    reports {
        filters {
            excludes {
                // Точка входа: exitProcess завершает JVM, в тестах её не вызвать (KT-TEST-7); проверяется запуском task.
                classes("io.github.nakulov.standards.task.cli.MainKt")
                // Фабрики Dagger: DaggerTaskComponent создаёт классы напрямую, *_Factory никто не вызывает — всегда 0%.
                classes("*_Factory")
            }
        }
    }
}

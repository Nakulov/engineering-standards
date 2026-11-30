import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.kotlin.jvm)
    application
    id("standards.kotlin")
    `maven-publish`
}

// Номер версии установки: CI передаёт номер выпуска (-Ptask.version=1.0.<номер запуска>); локальная сборка — 1.0.0,
// младше любого выпуска: task update ставит поверх неё опубликованную версию.
version = providers.gradleProperty(/* propertyName = */ "task.version")
    .getOrElse(/* defaultValue = */ "1.0.0")

// Логику компилирует и `kotlinc` человека при первом запуске `scripts/task`: минимальная версия языка и API задаётся
// здесь, чтобы код новее неё не прошёл сборку (#13, решение 1); то же число — в `scripts/task`. Тесты запускаются только Gradle, им ограничение не нужно.
tasks.named<KotlinCompile>("compileKotlin") {
    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_2)
        apiVersion.set(KotlinVersion.KOTLIN_2_2)
    }
}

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
            credentials {
                username = providers.gradleProperty(/* propertyName = */ "gpr.user").get()
                password = providers.gradleProperty(/* propertyName = */ "gpr.key").get()
            }
        }
    }
}

dependencies {
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
    testImplementation(libs.mockk)
}

// Порог покрытия — замер scripts/ с округлением вниз (KT-TEST-7); поднимает #107, не снижаем.
standards {
    coverageMinBound = 97
}

// Точки входа: exitProcess завершает JVM, в тестах их не вызвать (KT-TEST-7); проверяются запуском scripts/task и scripts/setup.
kover {
    reports {
        filters {
            excludes {
                classes("io.github.nakulov.standards.task.cli.MainKt", "io.github.nakulov.standards.setup.SetupMainKt")
            }
        }
    }
}

tasks.test {
    useJUnitPlatform()
    systemProperty("task.launcher", file("task").absolutePath)
    systemProperty("task.setupLauncher", file("setup").absolutePath)
    systemProperty("task.repoRoot", rootProject.projectDir.absolutePath)
    systemProperty("task.prTemplate", rootProject.file("templates/github/pull_request_template.md").absolutePath)
    systemProperty("task.cache", layout.buildDirectory.dir("test-cache").get().asFile.absolutePath)
    // Спеки читают эти файлы через task.repoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
    inputs.files(
        rootProject.files(
            "skills", "agents", "rules", "docs", "templates", ".github",
            "hooks/session-start", "scripts/task-wrapper",
        ),
    )
        .withPropertyName(/* propertyName = */ "repoFiles")
}

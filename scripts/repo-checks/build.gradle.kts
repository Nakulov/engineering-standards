plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    // Спека шаблона PR собирает тело тем же PrBody, что и task pr.
    testImplementation(projects.core)
    testImplementation(libs.kotestkit)
}

// Порог — 0: рабочего кода нет, в модуле только спеки содержимого репозитория.
standards {
    coverageMinBound = 0
}

tasks.test {
    useJUnitPlatform()
    // Корень репозитория для спек: читает его только RepoRoot.
    systemProperty(/* name = */ "task.repoRoot", rootProject.projectDir.absolutePath)
    // Спеки читают эти файлы через task.repoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
    inputs.files(
        rootProject.file(/* path = */ "templates/github/pull_request_template.md"),
        rootProject.file(/* path = */ "templates/github/stage.md"),
        rootProject.file(/* path = */ "modules.settings.gradle.kts"),
        rootProject.fileTree(/* baseDir = */ "scripts") {
            include("ARCHITECTURE.md", "build.gradle.kts", "*/build.gradle.kts")
        },
    )
        .withPropertyName(/* propertyName = */ "repoFiles")
}

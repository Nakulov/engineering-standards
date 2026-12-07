plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    // Спека шаблона PR собирает тело тем же PrBody, что и task pr.
    testImplementation(projects.core)
    // Спеки Python-шаблонов запускают ruff и pytest через ProcessShell.
    testImplementation(projects.adapters)
    // Аннотации конструктора ProcessShell (`@Inject`) — как у :scripts, где спеки запускали тот же ProcessShell.
    testImplementation(libs.jakarta.inject)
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
    // Папка временных проектов и плагинов спек: внутри build/, чистится вместе со сборкой.
    systemProperty(
        /* name = */ "task.cache",
        layout.buildDirectory.dir(/* path = */ "test-cache").get().asFile.absolutePath,
    )
    // Спеки читают эти файлы через RepoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
    inputs.files(
        rootProject.files(
            "skills", "agents", "rules", "docs", "templates", ".github",
            "hooks/session-start", "modules.settings.gradle.kts",
        ),
        rootProject.fileTree(/* baseDir = */ "scripts") {
            include("ARCHITECTURE.md", "build.gradle.kts", "*/build.gradle.kts")
        },
    )
        .withPropertyName(/* propertyName = */ "repoFiles")
}

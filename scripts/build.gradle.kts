plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    // Код, перенесённый по слоям: :scripts пользуется им, пока сам не уйдёт.
    implementation(projects.core)
    implementation(projects.adapters)
    // Фасад Git — @Inject constructor, как адаптеры: граф :app собирает его без @Provides на шесть параметров.
    implementation(libs.jakarta.inject)
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
    testImplementation(libs.mockk)
}

// Порог покрытия — замер scripts/ с округлением вниз (KT-TEST-7); поднимает #107, не снижаем.
standards {
    coverageMinBound = 97
}

tasks.test {
    useJUnitPlatform()
    systemProperty("task.repoRoot", rootProject.projectDir.absolutePath)
    systemProperty("task.prTemplate", rootProject.file("templates/github/pull_request_template.md").absolutePath)
    systemProperty("task.cache", layout.buildDirectory.dir("test-cache").get().asFile.absolutePath)
    // Спеки читают эти файлы через task.repoRoot: без входов правка только в них оставляет тест UP-TO-DATE.
    inputs.files(
        rootProject.files(
            "skills", "agents", "rules", "docs", "templates", ".github",
            "hooks/session-start",
        ),
    )
        .withPropertyName(/* propertyName = */ "repoFiles")
}

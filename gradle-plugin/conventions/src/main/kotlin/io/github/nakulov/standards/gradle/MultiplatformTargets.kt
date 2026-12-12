package io.github.nakulov.standards.gradle

import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.Project
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetsContainer

// Как у detekt (DetektKmpJvmCompilations.kt): только на этих целях detekt анализирует с типами.
private val JVM_PLATFORMS = setOf(KotlinPlatformType.jvm, KotlinPlatformType.androidJvm)

// Цели JVM и Android модуля KMP. Читает API Kotlin-плагина — создаётся только при kotlin("multiplatform").
internal class MultiplatformTargets(
    private val project: Project,
) {

    fun hasJvmTarget(): Boolean {
        return findJvmTargets().isNotEmpty()
    }

    private fun findJvmTargets(): NamedDomainObjectCollection<KotlinTarget> {
        return project.extensions
            .getByType(KotlinTargetsContainer::class.java)
            .targets
            .matching { target -> target.platformType in JVM_PLATFORMS }
    }
}

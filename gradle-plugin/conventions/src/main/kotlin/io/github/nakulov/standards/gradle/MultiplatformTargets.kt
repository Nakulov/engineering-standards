package io.github.nakulov.standards.gradle

import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetsContainer

private const val DETEKT_TASK = "detekt"

// Как у detekt (DetektKmpJvmCompilations.kt): только на этих целях detekt анализирует с типами.
private val JVM_PLATFORMS = setOf(KotlinPlatformType.jvm, KotlinPlatformType.androidJvm)

// Цели JVM и Android модуля KMP. Читает API Kotlin-плагина — создаётся только при kotlin("multiplatform").
internal class MultiplatformTargets(
    private val project: Project,
) {

    fun hasJvmTarget(): Boolean {
        return findJvmTargets().isNotEmpty()
    }

    // check — detekt с анализом типов каждой компиляции цели JVM или Android: detektMainDesktop, detektMainAndroid.
    // detekt регистрирует задачу на каждую такую компиляцию (DetektKmpJvmCompilations.kt) — те же цели, что здесь.
    fun dependCheckOnDetekt(check: TaskProvider<Task>) {
        findJvmTargets().configureEach { target ->
            target.compilations
                .configureEach { compilation -> addDetekt(check, compilation) }
        }
    }

    private fun findJvmTargets(): NamedDomainObjectCollection<KotlinTarget> {
        return project.extensions
            .getByType(KotlinTargetsContainer::class.java)
            .targets
            .matching { target -> target.platformType in JVM_PLATFORMS }
    }

    // Имя задачи — как у detekt (SharedTasks.kt): компиляция + цель.
    private fun addDetekt(check: TaskProvider<Task>, compilation: KotlinCompilation<*>) {
        val target = compilation.target
            .name
            .replaceFirstChar { char -> char.uppercase() }
        val variant = compilation.name + target
        val suffix = variant.replaceFirstChar { char -> char.uppercase() }
        check.configure { task -> task.dependsOn(DETEKT_TASK + suffix) }
    }
}

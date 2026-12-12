package io.github.nakulov.standards.gradle

import dev.detekt.gradle.Detekt
import dev.detekt.gradle.DetektCreateBaselineTask
import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetsContainer
import java.io.File

private const val DETEKT_BASELINE_TASK = "detektBaseline"
private const val TARGET_BASELINE = "detekt-baseline-%s.xml"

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
                .configureEach { compilation ->
                    val variant = findVariant(compilation)
                    dependCheck(check, variant)
                    setBaseline(variant)
                }
        }
    }

    private fun findJvmTargets(): NamedDomainObjectCollection<KotlinTarget> {
        return project.extensions
            .getByType(KotlinTargetsContainer::class.java)
            .targets
            .matching { target -> target.platformType in JVM_PLATFORMS }
    }

    // Имя задачи — как у detekt (SharedTasks.kt): компиляция + цель.
    private fun findVariant(compilation: KotlinCompilation<*>): String {
        val targetName = compilation.target
            .name
            .replaceFirstChar { char -> char.uppercase() }
        return compilation.name + targetName
    }

    private fun dependCheck(check: TaskProvider<Task>, variant: String) {
        check.configure { task -> task.dependsOn(PLAIN_DETEKT + makeSuffix(variant)) }
    }

    private fun makeSuffix(variant: String): String {
        return variant.replaceFirstChar { char -> char.uppercase() }
    }

    // Бейзлайн — свой на задачу: по умолчанию detekt берёт detekt-baseline-<компиляция>.xml без цели,
    // и цели перезаписывают один файл.
    private fun setBaseline(variant: String) {
        val suffix = makeSuffix(variant)
        val baseline = project.file(TARGET_BASELINE.format(variant))
        project.tasks
            .withType(Detekt::class.java)
            .named { name -> name == PLAIN_DETEKT + suffix }
            .configureEach { detekt -> setExistingBaseline(detekt, baseline) }
        project.tasks
            .withType(DetektCreateBaselineTask::class.java)
            .named { name -> name == DETEKT_BASELINE_TASK + suffix }
            .configureEach { task ->
                task.baseline
                    .set(baseline)
            }
    }

    // Отсутствующий файл detekt не принимает как бейзлайн: передаётся, только если он есть.
    private fun setExistingBaseline(detekt: Detekt, baseline: File) {
        val existing = project.provider { baseline.takeIf { file -> file.exists() } }
        val file = project.layout
            .file(existing)
        detekt.baseline
            .set(file)
    }
}

package io.github.nakulov.standards.gradle

import dev.detekt.gradle.extensions.DetektExtension
import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import kotlinx.kover.gradle.plugin.dsl.KoverVerificationRulesConfig
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import java.io.File
import java.net.JarURLConnection
import java.util.concurrent.Callable

private const val PLUGIN_ID = "standards.kotlin"
private const val EXTENSION = "standards"
private const val KOTLIN_JVM = "org.jetbrains.kotlin.jvm"
private const val KOTLIN_MULTIPLATFORM = "org.jetbrains.kotlin.multiplatform"
private const val DETEKT_PLUGIN = "dev.detekt"
private const val DETEKT_PLUGINS = "detektPlugins"
private const val KTLINT_WRAPPER = "dev.detekt:detekt-rules-ktlint-wrapper"
private const val CONFIG_RESOURCE = "/standards/detekt.yml"
private const val RULES_CLASS = "io/github/nakulov/standards/detekt/StandardsProvider.class"
private const val BASELINE = "detekt-baseline.xml"
private const val KOVER_PLUGIN = "org.jetbrains.kotlinx.kover"
private const val KOVER_HTML_REPORT = "koverHtmlReport"
private const val CHECK = "check"
internal const val PLAIN_DETEKT = "detekt"
private const val DETEKT_MAIN = "detektMain"
private const val DETEKT_TEST = "detektTest"
private const val ANDROID_APPLICATION = "com.android.application"
private const val ANDROID_LIBRARY = "com.android.library"
private const val KOTLIN_EXTENSION = "kotlin"

private val SUPPORTED_PLUGINS = listOf(
    KOTLIN_JVM,
    KOTLIN_MULTIPLATFORM,
    ANDROID_APPLICATION,
    ANDROID_LIBRARY,
)

/**
 * Плагин соглашений Kotlin `standards.kotlin`: detekt с конфигом стандарта, своими правилами и ktlint,
 * и Kover с порогом проекта `standards { coverageMinBound }`.
 * Kotlin не применяет — версия, toolchain и `languageVersion` остаются в проекте.
 * Подключается к `kotlin("jvm")`, `kotlin("multiplatform")` или к `com.android.application` и `com.android.library`
 * со встроенным Kotlin AGP 9; в KMP нужна цель JVM или Android.
 * Без Kotlin, без такой цели или без порога `standards { coverageMinBound }` — ошибка конфигурации.
 */
class StandardsKotlinPlugin : Plugin<Project> {

    private var isAnalysisApplied = false

    override fun apply(project: Project) {
        val standards = project.extensions
            .create(EXTENSION, StandardsExtension::class.java)
        // Проверка настройки — раньше afterEvaluate detekt и Kover: без цели JVM их настройка может упасть первой.
        project.afterEvaluate { evaluated -> checkSetup(evaluated, standards) }
        project.pluginManager
            .withPlugin(KOTLIN_JVM) { _ -> applyJvmStandards(project, standards) }
        // Встроенный Kotlin AGP 9 даёт те же detektMain и detektTest, что kotlin("jvm"): в них — все варианты сборки.
        project.pluginManager
            .withPlugin(ANDROID_APPLICATION) { _ -> applyJvmStandards(project, standards) }
        project.pluginManager
            .withPlugin(ANDROID_LIBRARY) { _ -> applyJvmStandards(project, standards) }
        project.pluginManager
            .withPlugin(KOTLIN_MULTIPLATFORM) { _ -> applyMultiplatformStandards(project, standards) }
    }

    private fun checkSetup(project: Project, standards: StandardsExtension) {
        val hasSupportedPlugin = SUPPORTED_PLUGINS.any { id ->
            project.pluginManager
                .hasPlugin(id)
        }
        // android.builtInKotlin=false: плагин Android есть, Kotlin нет — нет и расширения kotlin.
        val hasKotlinExtension = project.extensions
            .findByName(KOTLIN_EXTENSION) != null
        val hasKotlin = hasSupportedPlugin && hasKotlinExtension
        val isMultiplatform = project.pluginManager
            .hasPlugin(KOTLIN_MULTIPLATFORM)
        // kotlin("jvm") — сам цель JVM; API Kotlin-плагина читается только в KMP.
        val hasJvmTarget = !isMultiplatform || MultiplatformTargets(project).hasJvmTarget()
        val coverageMinBound = standards.coverageMinBound
            .orNull
        val problem = findMissingSetup(
            hasKotlin,
            hasJvmTarget,
            coverageMinBound,
        ) ?: return
        throw GradleException(problem)
    }

    private fun applyJvmStandards(project: Project, standards: StandardsExtension) {
        applyAnalysis(project, standards)
        // В KMP-модуле с плагином Android сводных задач нет, а multiplatform может стоять в plugins после него:
        // список задач читается, когда строится граф.
        val detektTasks = Callable {
            val isMultiplatform = project.pluginManager
                .hasPlugin(KOTLIN_MULTIPLATFORM)
            if (isMultiplatform) emptyList() else listOf(DETEKT_MAIN, DETEKT_TEST)
        }
        // NamedArguments и NamedLiteralArgument работают только с анализом типов: check — detektMain и detektTest.
        project.tasks
            .named(CHECK) { check -> check.dependsOn(detektTasks) }
    }

    private fun applyMultiplatformStandards(project: Project, standards: StandardsExtension) {
        applyAnalysis(project, standards)
        val check = project.tasks
            .named(CHECK)
        MultiplatformTargets(project).dependCheckOnDetekt(check)
    }

    // В KMP-модуле с плагином Android срабатывают обе ветки, а detekt и порог Kover настраиваются один раз.
    private fun applyAnalysis(project: Project, standards: StandardsExtension) {
        if (isAnalysisApplied) return
        isAnalysisApplied = true
        applyDetekt(project)
        applyKover(project, standards)
    }

    private fun applyDetekt(project: Project) {
        project.pluginManager
            .apply(DETEKT_PLUGIN)
        val detekt = project.extensions
            .getByType(DetektExtension::class.java)
        detekt.buildUponDefaultConfig
            .set(/* value = */ true)
        val config = project.provider {
            project.resources
                .text
                .fromString(getConfigText())
                .asFile()
        }
        detekt.config
            .from(config)
        // Бейзлайн проекта: detekt берёт detekt-baseline-main.xml / -test.xml, отсутствующий файл пропускает.
        val baseline = project.file(BASELINE)
        detekt.baseline
            .set(baseline)
        val rules = project.files(findRulesJar())
        project.dependencies
            .add(DETEKT_PLUGINS, rules)
        // Версия ktlint-обёртки — версия самого detekt: одно значение, без второй записи версии.
        val ktlintWrapper = detekt.toolVersion
            .map { version -> "$KTLINT_WRAPPER:$version" }
        project.dependencies
            .addProvider(DETEKT_PLUGINS, ktlintWrapper)
        // Простой detekt — без анализа типов, а в KMP ещё и NO-SOURCE: check его не ждёт.
        project.tasks
            .named(CHECK) { check -> removePlainDetekt(check) }
    }

    // koverVerify Kover сам ставит в check; HTML-отчёт — после каждого прогона тестов: build/reports/kover/html.
    private fun applyKover(project: Project, standards: StandardsExtension) {
        project.pluginManager
            .apply(KOVER_PLUGIN)
        val kover = project.extensions
            .getByType(KoverProjectExtension::class.java)
        kover.reports { reports ->
            reports.verify { rules -> addCoverageRule(rules, standards) }
        }
        project.tasks
            .withType(Test::class.java)
            .configureEach { test -> test.finalizedBy(KOVER_HTML_REPORT) }
    }

    private fun addCoverageRule(rules: KoverVerificationRulesConfig, standards: StandardsExtension) {
        rules.rule { rule -> rule.minBound(standards.coverageMinBound) }
    }

    private fun removePlainDetekt(check: Task) {
        val dependencies = check.dependsOn
            .filterNot { dependency -> (dependency as? TaskProvider<*>)?.name == PLAIN_DETEKT }
        check.setDependsOn(dependencies)
    }

    private fun getConfigText(): String {
        val resource = javaClass.getResource(CONFIG_RESOURCE)
        requireNotNull(resource) { "$PLUGIN_ID: в плагине нет $CONFIG_RESOURCE" }
        return resource.readText()
    }

    // Свои правила — jar модуля detekt-rules с classpath плагина: так они находятся и из includeBuild, и в TestKit.
    private fun findRulesJar(): File {
        val resource = javaClass.classLoader
            .getResource(RULES_CLASS)
        requireNotNull(resource) { "$PLUGIN_ID: правил detekt стандарта нет на classpath плагина" }
        val connection = resource.openConnection()
        require(connection is JarURLConnection) { "$PLUGIN_ID: правила detekt не в jar: $resource" }
        val jar = connection.jarFileURL
            .toURI()
        return File(jar)
    }
}

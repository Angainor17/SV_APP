import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

// Apply detekt to all subprojects for type resolution
subprojects {
    apply(plugin = "dev.detekt")

    detekt {
        config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    }
}

// Диагностика Compose: ./gradlew -PcomposeMetrics :app:compileDebugKotlin
// Отчёты о стабильности и метрики рекомпозиции — в build/compose_reports и build/compose_metrics.
if (providers.gradleProperty("composeMetrics").isPresent) {
    subprojects {
        plugins.withId("org.jetbrains.kotlin.plugin.compose") {
            extensions.configure<ComposeCompilerGradlePluginExtension> {
                reportsDestination.set(layout.buildDirectory.dir("compose_reports"))
                metricsDestination.set(layout.buildDirectory.dir("compose_metrics"))
            }
        }
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    source.setFrom(
        files(
            "app/src/main/kotlin",
            "commonarchitecture/src/main/kotlin",
            "commonui/src/main/kotlin",
            "main/src/main/kotlin",
            "books/src/main/kotlin",
            "wiki/src/main/kotlin",
            "news/src/main/kotlin",
            "info/src/main/kotlin",
            "models/src/main/kotlin",
            "api/src/main/kotlin",
            "managers/src/main/kotlin",
        ),
    )
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    reports {
        html.required.set(true)
    }
}

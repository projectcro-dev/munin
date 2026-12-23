// Top-level build file for Munin (Project Crow lunar calendar)
import org.gradle.api.attributes.java.TargetJvmEnvironment

plugins {
    id("com.android.application") version "8.2.0" apply false
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
    id("app.cash.paparazzi") version "1.3.3" apply false
}

// Paparazzi issue #1231/#1257: Gradle resolves Guava's -android variant; LayoutLib and
// sdk-common need the -jre variant. Force it for all subprojects that apply Paparazzi.
subprojects {
    plugins.withId("app.cash.paparazzi") {
        afterEvaluate {
            dependencies.constraints {
                add("testImplementation", "com.google.guava:guava") {
                    attributes {
                        attribute(
                            TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                            objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM)
                        )
                    }
                    because("LayoutLib and sdk-common need Guava's -jre variant; see cashapp/paparazzi#1231")
                }
            }
        }
    }
}

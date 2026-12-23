import com.android.build.api.dsl.LibraryExtension
import com.android.build.gradle.BaseExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.sonarqube)
    id("version-bump")
    alias(libs.plugins.compose.compiler) apply false
}

val shortSha: Provider<String> = providers.exec { commandLine("git", "rev-parse", "--short=7", "HEAD") }
    .standardOutput.asText.map { output -> output.trim() }
val libraryVersion: String = providers.environmentVariable("JITPACK_VERSION")
    .orElse(providers.environmentVariable("VERSION"))
    .orElse(providers.environmentVariable("VERSION_NAME"))
    .orElse(shortSha)
    .get()

allprojects {
    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(jvmVersion.toString()))
        }
    }

    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "androidx.navigation" && requested.name == "navigation-compose") {
                useVersion(libs.versions.androidxNavigation.get())
            }
            if (requested.group == "org.bouncycastle" && requested.name == "bcprov-jdk15on") {
                useTarget(libs.bouncyCastle)
            }
        }
    }
}

////todo: user sonar cloud after repos are public
//sonar {
//    properties {
//        properties(
//            mapOf(
//                "sonar.projectKey" to "WalletConnect_WalletConnectKotlinV2",
//                "sonar.organization" to "walletconnect",
//                "sonar.host.url" to "https://sonarcloud.io",
//                "sonar.gradle.skipCompile" to true,
//                "sonar.coverage.exclusions" to "sample/**,**/di/**,/buildSrc/**,**/gradle/**,**/test/**,**/androidTest/**,**/build.gradle.kts",
//            )
//        )
//    }
//}

subprojects {
    apply(plugin = rootProject.libs.plugins.sonarqube.get().pluginId)

////todo: user sonar cloud after repos are public
//    extensions.configure<SonarExtension> {
//        setAndroidVariant("debug")
//
//        isSkipProject = name == "bom"
//        properties {
//            properties(
//                mapOf(
//                    "sonar.gradle.skipCompile" to true,
//                    "sonar.sources" to "${projectDir}/src/main/kotlin",
//                    "sonar.java.binaries" to layout.buildDirectory,
//                    "sonar.coverage.jacoco.xmlReportPaths" to "${layout.buildDirectory}/reports/jacoco/xml/jacoco.xml"
//                )
//            )
//        }
//    }

    afterEvaluate {
        if (hasProperty("android")) {
            extensions.configure(BaseExtension::class.java) {
                packagingOptions {
                    with(resources.excludes) {
                        add("META-INF/INDEX.LIST")
                        add("META-INF/DEPENDENCIES")
                        add("META-INF/LICENSE.md")
                        add("META-INF/NOTICE.md")
                    }
                }

                dependencies {
                    add("testImplementation", libs.mockk)
                    add("testImplementation", libs.jUnit)
                    add("testRuntimeOnly", libs.jUnit.engine)
                }
            }
        }

        plugins.withId(rootProject.libs.plugins.javaLibrary.get().pluginId) {
            dependencies {
                add("testImplementation", libs.mockk)
                add("testImplementation", libs.jUnit)
                add("testRuntimeOnly", libs.jUnit.engine)
            }
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    plugins.withId("com.android.library") {
        extensions.configure<LibraryExtension> {
            publishing {
                singleVariant("release") { withSourcesJar() }
            }
        }
        publishKitModule(componentName = "release")
    }

    plugins.withId("java-library") {
        extensions.configure<JavaPluginExtension> { withSourcesJar() }
        publishKitModule(componentName = "java")
    }
}

fun Project.publishKitModule(componentName: String) {
    // The Android component and the artifact id appear only after the module script is evaluated
    afterEvaluate {
        extensions.configure<PublishingExtension> {
            publications.create<MavenPublication>("release") {
                from(components[componentName])
                groupId = "com.github.piratecash.reown-kotlin"
                artifactId = extra[KEY_PUBLISH_ARTIFACT_ID].toString()
                version = libraryVersion
            }
        }
    }
}

task<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

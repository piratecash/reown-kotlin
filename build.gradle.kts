import com.android.build.gradle.BaseExtension
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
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

    plugins.withId("org.jetbrains.kotlin.multiplatform") {
        configureMultiplatformModule()
    }

    plugins.withId("java-library") {
        extensions.configure<JavaPluginExtension> { withSourcesJar() }
        // The artifact id appears only after the module script is evaluated
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications.create<MavenPublication>("release") {
                    from(components["java"])
                    artifactId = publishArtifactId
                }
            }
        }
    }

    plugins.withId("maven-publish") {
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications.withType<MavenPublication>().configureEach {
                    groupId = "com.github.piratecash.reown-kotlin"
                    version = libraryVersion
                }
            }
        }
    }
}

val Project.publishArtifactId: String get() = extra[KEY_PUBLISH_ARTIFACT_ID].toString()

/** Android + desktop JVM. The root artifact keeps the pre-multiplatform id, so existing consumers resolve unchanged. */
@OptIn(ExperimentalKotlinGradlePluginApi::class)
fun Project.configureMultiplatformModule() {
    extensions.configure<KotlinMultiplatformExtension> {
        androidTarget { publishLibraryVariants("release") }
        jvm("desktop")

        compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

        applyDefaultHierarchyTemplate {
            common {
                group("jvmCommon") {
                    withAndroidTarget()
                    withJvm()
                }
            }
        }

        sourceSets.named { it == "jvmCommonTest" }.configureEach {
            dependencies {
                implementation(libs.mockk)
                implementation(libs.jUnit)
                runtimeOnly(libs.jUnit.engine)
            }
        }
    }

    tasks.withType<JavaCompile>().named { it.startsWith("compileDesktop") }.configureEach {
        sourceCompatibility = jvmVersion.toString()
        targetCompatibility = jvmVersion.toString()
    }

    // The artifact id appears only after the module script is evaluated
    afterEvaluate {
        extensions.configure<KotlinMultiplatformExtension> {
            androidTarget { mavenPublication { artifactId = "$publishArtifactId-android" } }
            jvm("desktop") { mavenPublication { artifactId = "$publishArtifactId-desktop" } }
        }
        extensions.configure<PublishingExtension> {
            publications.named<MavenPublication>("kotlinMultiplatform") { artifactId = publishArtifactId }
        }
        // AGP's "test" covers Android only
        tasks.named("test") { dependsOn("desktopTest") }
    }
}

task<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}

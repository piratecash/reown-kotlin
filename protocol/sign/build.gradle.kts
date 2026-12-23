plugins {
    id(libs.plugins.android.library.get().pluginId)
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.google.ksp)
    id("jacoco-report")
    `maven-publish`
}

project.apply {
    extra[KEY_PUBLISH_ARTIFACT_ID] = SIGN
    extra[KEY_PUBLISH_VERSION] = SIGN_VERSION
    extra[KEY_SDK_NAME] = "Sign"
}

android {
    namespace = "com.reown.sign"
    compileSdk = COMPILE_SDK

    defaultConfig {
        minSdk = MIN_SDK

        aarMetadata {
            minCompileSdk = MIN_SDK
        }

        buildConfigField(
            type = "String",
            name = "SDK_VERSION",
            value = "\"${requireNotNull(extra.get(KEY_PUBLISH_VERSION))}\""
        )
        buildConfigField(
            "String",
            "PROJECT_ID",
            "\"${System.getenv("WC_CLOUD_PROJECT_ID") ?: ""}\""
        )
        buildConfigField(
            "Integer",
            "TEST_TIMEOUT_SECONDS",
            "${System.getenv("TEST_TIMEOUT_SECONDS") ?: 10}"
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments += mutableMapOf("clearPackageData" to "true")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "${rootDir.path}/gradle/proguard-rules/sdk-rules.pro"
            )
        }
    }

    lint {
        abortOnError = true
        ignoreWarnings = true
        warningsAsErrors = false
    }

    compileOptions {
        sourceCompatibility = jvmVersion
        targetCompatibility = jvmVersion
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"

        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }

        registerManagedDevices()
    }

    buildFeatures {
        buildConfig = true
    }
}

sqldelight {
    databases {
        create("SignDatabase") {
            packageName.set("com.reown.sign")
            srcDirs.setFrom("src/commonMain/sqldelight")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
//            generateAsync.set(true) // TODO: Enable once all repository methods have been converted to suspend functions
            verifyMigrations.set(true)
            verifyDefinitions.set(true)
        }
    }
}

kotlin {
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }

    sourceSets {
        val jvmCommonMain by getting
        val jvmCommonTest by getting
        val desktopMain by getting
        val desktopTest by getting

        commonMain.dependencies {
            api(project(":core:android"))
        }
        jvmCommonMain.dependencies {
            implementation("org.msgpack:msgpack-core:0.9.1")
            implementation(libs.androidx.annotation)
            implementation(libs.bundles.sqlDelight.jvm)
        }
        androidMain.dependencies {
            implementation(libs.sqlDelight.android)
        }
        desktopMain.dependencies {
            implementation(libs.json)
        }

        jvmCommonTest.dependencies {
            implementation(libs.json)
            implementation(libs.coroutines.test)
            implementation(libs.bundles.scarlet.test)
            implementation(libs.bundles.sqlDelight.test)
            implementation(libs.koin.test)
        }
        androidUnitTest.dependencies {
            implementation(libs.bundles.androidxTest)
            implementation(libs.robolectric)
        }
        desktopTest.dependencies {
            implementation(libs.androidx.sqlite.bundled)
        }
    }
}

dependencies {
    add("kspAndroid", libs.moshi.ksp)
    add("kspDesktop", libs.moshi.ksp)

    androidTestUtil(libs.androidx.testOrchestrator)
    androidTestImplementation(libs.bundles.androidxAndroidTest)
}

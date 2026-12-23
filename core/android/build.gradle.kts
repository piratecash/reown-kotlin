plugins {
    id("com.android.library")
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
    alias(libs.plugins.sqlDelight)
    alias(libs.plugins.google.ksp)
    id("jacoco-report")
    `maven-publish`
}

project.apply {
    extra[KEY_PUBLISH_ARTIFACT_ID] = ANDROID_CORE
    extra[KEY_PUBLISH_VERSION] = CORE_VERSION
    extra[KEY_SDK_NAME] = "Android Core"
}

android {
    namespace = "com.reown.android"
    compileSdk = COMPILE_SDK

    defaultConfig {
        minSdk = MIN_SDK

        buildConfigField(type = "String", name = "SDK_VERSION", value = "\"${requireNotNull(extra.get(KEY_PUBLISH_VERSION))}\"")
        buildConfigField("String", "PROJECT_ID", "\"${System.getenv("WC_CLOUD_PROJECT_ID") ?: ""}\"")
        buildConfigField("Integer", "TEST_TIMEOUT_SECONDS", "${System.getenv("TEST_TIMEOUT_SECONDS") ?: 30}")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments += mutableMapOf("clearPackageData" to "true")

        File("${rootDir.path}/gradle/consumer-rules").listFiles()?.let { proguardFiles ->
            consumerProguardFiles(*proguardFiles)
        }

        ndk.abiFilters += listOf("armeabi-v7a", "x86", "x86_64", "arm64-v8a")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "${rootDir.path}/gradle/proguard-rules/sdk-rules.pro")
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

    // The Kotlin plugin adds only the Kotlin directory of androidUnitTest
    sourceSets.getByName("test").java.srcDir("src/androidUnitTest/java")

    packaging {
        jniLibs.pickFirsts.add("lib/arm64-v8a/libuniffi_yttrium.so")
        jniLibs.pickFirsts.add("lib/armeabi-v7a/libuniffi_yttrium.so")
        jniLibs.pickFirsts.add("lib/x86_64/libuniffi_yttrium.so")
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"

        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }

        registerManagedDevices()
    }
}

sqldelight {
    databases {
        create("AndroidCoreDatabase") {
            packageName.set("com.reown.android.sdk.core")
            srcDirs.setFrom("src/commonMain/sqldelight")
            schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
//            generateAsync.set(true) // TODO: Enable once all repository methods have been converted to suspend functions
            verifyMigrations.set(true)
        }
    }
}

val generateDesktopSdkVersion by tasks.registering {
    val sdkVersion = CORE_VERSION
    val outputDirectory = layout.buildDirectory.dir("generated/desktopSdkVersion")
    inputs.property("sdkVersion", sdkVersion)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().file("DesktopSdkVersion.kt").asFile
            .writeText("package com.reown.android.internal\n\ninternal const val DESKTOP_SDK_VERSION = \"$sdkVersion\"\n")
    }
}

kotlin {
    compilerOptions { freeCompilerArgs.add("-Xcontext-receivers") }

    sourceSets {
        val jvmCommonMain by getting
        val jvmCommonTest by getting
        val desktopMain by getting
        val desktopTest by getting

        jvmCommonMain.dependencies {
            api(project(":foundation"))

            api(libs.coroutines.core)
            api(libs.koin.jvm)
            api(libs.web3jCrypto)
            api(libs.bundles.retrofit)
            implementation(libs.androidx.annotation)
            implementation(libs.bundles.sqlDelight.jvm)
        }
        androidMain.dependencies {
            api("com.github.reown-com:yttrium:0.9.55")
            implementation("net.java.dev.jna:jna:5.15.0@aar")

            api(libs.coroutines)
            implementation(libs.scarlet.android)
            implementation(libs.sqlDelight.android)
            //noinspection UseTomlInstead
            api("net.zetetic:sqlcipher-android:4.6.1@aar")
            implementation(libs.relinker)
            api(libs.androidx.security)
            api(libs.koin.android)
            api(libs.timber)
            api(libs.bundles.kethereum)
            api(libs.beagle.logOkhttp)
        }
        desktopMain.kotlin.srcDir(generateDesktopSdkVersion)
        desktopMain.dependencies {
            api(libs.androidx.sqlite)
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

    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.core)

    androidTestUtil(libs.androidx.testOrchestrator)
    androidTestImplementation(libs.bundles.androidxAndroidTest)
}

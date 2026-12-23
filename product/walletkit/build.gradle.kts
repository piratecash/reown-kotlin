plugins {
    id("com.android.library")
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
    alias(libs.plugins.google.ksp)
    id("jacoco-report")
    `maven-publish`
}

project.apply {
    extra[KEY_PUBLISH_ARTIFACT_ID] = WALLETKIT
    extra[KEY_PUBLISH_VERSION] = WALLETKIT_VERSION
    extra[KEY_SDK_NAME] = "walletkit"
}

android {
    namespace = "com.reown.walletkit"
    compileSdk = COMPILE_SDK

    defaultConfig {
        minSdk = MIN_SDK

        aarMetadata {
            minCompileSdk = MIN_SDK
        }

        buildConfigField(type = "String", name = "SDK_VERSION", value = "\"${requireNotNull(extra.get(KEY_PUBLISH_VERSION))}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "${rootDir.path}/gradle/proguard-rules/sdk-rules.pro", "${projectDir}/web3wallet-rules.pro")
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

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    compilerOptions { optIn.add("kotlin.time.ExperimentalTime") }

    sourceSets {
        val jvmCommonMain by getting
        val jvmCommonTest by getting
        val desktopTest by getting

        commonMain.dependencies {
            api(project(":core:android"))
            implementation(project(":protocol:sign"))
        }
        jvmCommonMain.dependencies {
            implementation(libs.androidx.annotation)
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
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.core)

    androidTestUtil(libs.androidx.testOrchestrator)
    androidTestImplementation(libs.bundles.androidxAndroidTest)
}

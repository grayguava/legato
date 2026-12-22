plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

/*
 * User-added audio addons: the catalogue lifecycle, candidate matching and
 * stream verification behind one facade (`AddonService`), so playback,
 * downloads and the settings page never speak the wire protocol themselves.
 * The future lockdown (hardware proof for a first-party official addon)
 * lands in this module alone.
 */
android {
    namespace = "com.grayguava.legato.addonservice"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":legato:base"))
    api(project(":legato:settings"))
    implementation(project(":legato:source"))

    implementation("androidx.core:core-ktx:1.18.0")
    implementation("com.github.grayguava.sourcegato:addons:0.13.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.7.0")
}

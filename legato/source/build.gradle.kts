plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/*
 * Where the music comes from: YouTube Music, InnerTubeX, PoTokens, Subsonic
 * servers, internet radio, the phone's own files, and the catalogue metadata
 * and cover art that go with them.
 */
android {
    namespace = "com.grayguava.legato.source"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "VERSION_NAME", "\"${rootProject.extra["legato.versionName"]}\"")
        buildConfigField("int", "VERSION_CODE", rootProject.extra["legato.versionCode"].toString())
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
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

    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.annotation:annotation:1.11.0")

    // ---- sourcegato (JitPack): song info, artwork and the YouTube platform ----
    // The Innertube client, stream resolution (InnerTubeX, NewPipe bundled
    // stripped, PoTokens) and the bundled providers come from here; Legato
    // keeps only thin delegating facades in innertube/.
    api("com.github.grayguava.sourcegato:songinfo:0.13.0")
    api("com.github.grayguava.sourcegato:artwork:0.13.0")
    api("com.github.grayguava.sourcegato:youtube:0.13.0")
    api("com.github.grayguava.sourcegato:links:0.13.0")
    implementation("com.github.grayguava.sourcegato:addons:0.13.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.7.0")
}

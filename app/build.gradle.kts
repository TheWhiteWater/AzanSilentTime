plugins {
    id("com.android.application")
    kotlin("android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.room")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "nz.co.redice.azansilenttime"
    compileSdk = 36

    defaultConfig {
        applicationId = "nz.co.redice.azansilenttime"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.useJUnitPlatform()
            if (it.name.contains("Release")) {
                it.exclude("**/AzanSetupWorkflowTest.class")
                it.exclude("**/AzanPublicationUiTest.class")
                it.exclude("**/AzanPublicationAuditRegressionTest.class")
                it.exclude("**/AzanOfflineCitySearchTest.class")
                it.exclude("**/AzanReleaseUxTest.class")
            }
        }
    }

    lint {
        disable += "NewerVersionAvailable"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    sourceSets {
        named("main") {
            java.srcDir(rootProject.layout.projectDirectory.dir("src/app/main/kotlin"))
            manifest.srcFile(rootProject.layout.projectDirectory.file("src/app/main/AndroidManifest.xml"))
            res.srcDir(rootProject.layout.projectDirectory.dir("src/app/main/res"))
            assets.srcDir(rootProject.layout.projectDirectory.dir("src/app/main/assets"))
        }
        named("test") {
            java.srcDir(rootProject.layout.projectDirectory.dir("tests/app"))
            manifest.srcFile(rootProject.layout.projectDirectory.file("tests/app/AndroidManifest.xml"))
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

room {
    schemaDirectory(project.layout.projectDirectory.dir("schemas").asFile.path)
}

dependencies {
    implementation(project(":prayer-domain"))

    implementation("dev.modekit:modekit-core:0.1.0-alpha01")
    implementation("dev.modekit:modekit-runtime-android:0.1.0-alpha01")
    implementation("dev.modekit:modekit-trigger-schedule:0.1.0-alpha01")
    implementation("dev.modekit:modekit-action-dnd:0.1.0-alpha01")

    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.activity:activity-compose:1.12.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("com.google.dagger:hilt-android:2.56.2")
    ksp("com.google.dagger:hilt-android-compiler:2.56.2")

    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.12.2")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.room:room-testing:2.8.4")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
}

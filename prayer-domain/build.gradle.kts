import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
    sourceSets.named("main") {
        kotlin.srcDir(rootProject.layout.projectDirectory.dir("src/prayer-domain/main/kotlin"))
    }
    sourceSets.named("test") {
        kotlin.srcDir(rootProject.layout.projectDirectory.dir("tests/prayer-domain"))
    }
}

dependencies {
    implementation("dev.modekit:modekit-core:0.1.0-alpha01")
    implementation("com.batoulapps.adhan:adhan:1.2.1")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
}

tasks.test {
    useJUnitPlatform()
}

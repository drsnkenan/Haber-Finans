import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    api(libs.coroutines.core)
    api(libs.serialization.json)
    implementation(libs.jsoup)
    implementation(libs.readability4j)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}

tasks.register<JavaExec>("verifySources") {
    group = "verification"
    description = "Fetches every feed in sources.json and reports whether it parses."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.haberfinans.core.tools.VerifySourcesKt")
    args(rootProject.file("app/src/main/assets/sources.json").absolutePath)
}

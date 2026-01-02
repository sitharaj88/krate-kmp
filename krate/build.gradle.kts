plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.dokka)
    `maven-publish`
    signing
}

group = property("GROUP").toString()
version = property("VERSION_NAME").toString()

kotlin {
    explicitApi()
    applyDefaultHierarchyTemplate()

    androidTarget {
        publishLibraryVariants("release")
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Krate"
            isStatic = true
        }
    }

    js(IR) {
        browser {
            commonWebpackConfig {
                cssSupport { enabled.set(true) }
            }
        }
        binaries.executable()
    }

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.io.core)
            implementation(compose.runtime)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }

        androidMain.dependencies {
            implementation(libs.androidx.lifecycle.runtime)
            implementation(compose.ui)
            implementation(libs.kotlinx.io.core)
        }
    }
}

android {
    namespace = "in.sitharaj.krate"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// ==================== Publishing Configuration ====================

// Shared javadoc - each publication gets the same content
val dokkaHtmlTask = tasks.named("dokkaHtml")

publishing {
    publications.withType<MavenPublication> {
        val javadocJar = tasks.register("${name}JavadocJar", Jar::class) {
            archiveClassifier.set("javadoc")
            archiveAppendix.set(this@withType.name)
            from(dokkaHtmlTask)
        }
        artifact(javadocJar)
        
        pom {
            name.set("Krate")
            description.set("Enterprise-grade Kotlin Multiplatform File System Library")
            url.set("https://github.com/sitharaj88/krate-kmp")
            
            licenses {
                license {
                    name.set("Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                }
            }
            
            developers {
                developer {
                    id.set("sitharaj88")
                    name.set("Sitharaj Seenivasan")
                    email.set("sitharaj88@gmail.com")
                }
            }
            
            scm {
                url.set("https://github.com/sitharaj88/krate-kmp")
                connection.set("scm:git:git://github.com/sitharaj88/krate-kmp.git")
                developerConnection.set("scm:git:ssh://github.com:sitharaj88/krate-kmp.git")
            }
        }
    }
    
    repositories {
        maven {
            name = "LocalStaging"
            url = uri(layout.buildDirectory.dir("staging-deploy"))
        }
    }
}

// File-based signing using ~/.gradle/gradle.properties:
// signing.keyId=XXXXXXXX (last 8 chars of your key ID)
// signing.password=your_passphrase
// signing.secretKeyRingFile=/path/to/.gnupg/secring.gpg

signing {
    sign(publishing.publications)
}

// Task to create unsigned bundle (for testing or when GPG is not configured)
tasks.register<Zip>("zipBundleUnsigned") {
    dependsOn("publishAllPublicationsToLocalStagingRepository")
    from(layout.buildDirectory.dir("staging-deploy"))
    archiveFileName.set("krate-bundle-unsigned.zip")
    destinationDirectory.set(layout.buildDirectory.dir("bundle"))
}

// Task to create signed bundle (requires GPG)
tasks.register<Zip>("zipBundle") {
    dependsOn("publishAllPublicationsToLocalStagingRepository")
    from(layout.buildDirectory.dir("staging-deploy"))
    archiveFileName.set("krate-bundle.zip")
    destinationDirectory.set(layout.buildDirectory.dir("bundle"))
}


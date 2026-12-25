import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Where the key is and its password. Not in the repository: see AGENTS.md.
val signingFile = rootProject.file("keystore.properties")
val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }

android {
    namespace = "com.pixelweather.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.almarar10.cabolume"
        minSdk = 26
        targetSdk = 37
        versionCode = 11
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingFile.exists()) {
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // Its key is another one, so it is installed next to the published app and not over it.
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            // Without the key, the APK comes out unsigned.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
}

/** Copies the Spanish texts for the languages whose speakers read Spanish better than English. */
abstract class CopySpanishTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val texts: RegularFileProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        for (language in listOf("ast", "ca", "eu", "gl")) {
            texts.get().asFile.copyTo(output.get().file("values-$language/strings.xml").asFile, overwrite = true)
        }
    }
}

androidComponents {
    onVariants { variant ->
        val copy = tasks.register<CopySpanishTexts>("copy${variant.name.replaceFirstChar(Char::uppercase)}SpanishTexts") {
            texts = layout.projectDirectory.file("src/main/res/values-es/strings.xml")
        }
        variant.sources.res?.addGeneratedSourceDirectory(copy, CopySpanishTexts::output)
    }
}

// The classes do not depend on each other. A quarter of the cores leaves room for lint and the emulator.
tasks.withType<Test>().configureEach {
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 4).coerceIn(1, 4)
}

// Writes scenes as PNG without a device. Options and examples in AGENTS.md.
tasks.register<Test>("exportScenes") {
    group = "verification"
    description = "Exports scenes to build/scene-previews by hour, weather and instant."
    val unitTests = tasks.named<Test>("testDebugUnitTest")
    testClassesDirs = files(unitTests.map { it.testClassesDirs })
    classpath = files(unitTests.map { it.classpath })
    filter.includeTestsMatching("*SceneExportTest")
    for (option in listOf("sceneHour", "sceneWeather", "sceneTime", "sceneScale", "sceneMoon", "sceneCold")) {
        providers.gradleProperty(option).orNull?.let { systemProperty(option, it) }
    }
    // The images are the point: always write them.
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
}

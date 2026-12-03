import java.util.Properties

val ktlintCli = configurations.create("ktlintCli")
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ksp)
}

// local.properties nunca se sube a git (ver .gitignore): es el lugar para que
// cada quien apunte su build a OTRO backend sin tocar codigo ni commitear nada
// -- util porque la URL del tunel de Cloudflare (release) cambia cada vez que
// alguien lo reinicia, y en debug a veces se quiere probar contra el backend
// de otra persona en vez de localhost. Agregar a tu local.properties:
//   backend.debug.url=http://10.0.2.2:8000/
//   backend.release.url=https://tu-tunel-actual.trycloudflare.com/
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

fun backendUrl(buildType: String, default: String): String =
    localProperties.getProperty("backend.$buildType.url") ?: default

android {
    namespace = "mx.tec.sonrisas.asistencia"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "mx.tec.sonrisas.asistencia"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // 10.0.2.2 es el alias oficial del emulador de Android para el
            // localhost de la maquina host.
            buildConfigField("String", "BASE_URL", "\"${backendUrl("debug", "http://10.0.2.2:8000/")}\"")
        }
        release {
            optimization {
                enable = false
            }
            // Placeholder: cambialo con backend.release.url en tu local.properties
            // en lo que el tunel de Cloudflare queda fijo (ver issue #26).
            buildConfigField(
                "String",
                "BASE_URL",
                "\"${backendUrl("release", "https://matched-excellent-planner-acceptable.trycloudflare.com/")}\"",
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.gson)
    implementation(libs.play.services.location)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    detektPlugins(libs.detekt.formatting)
    add("ktlintCli", "com.pinterest.ktlint:ktlint-cli:1.5.0") // final version upgrade
}
// configuration tools for ci/cd
tasks.register<JavaExec>("ktlintSourcesCheck") {
    group = "verification"
    description = "Revisa el formato de src/**/*.kt con ktlint"
    classpath = ktlintCli
    mainClass.set("com.pinterest.ktlint.Main")
    args("src/**/*.kt", "!**/build/**")
}

tasks.register<JavaExec>("ktlintSourcesFormat") {
    group = "formatting"
    description = "Corrige automáticamente el formato de src/**/*.kt"
    classpath = ktlintCli
    mainClass.set("com.pinterest.ktlint.Main")
    args("-F", "src/**/*.kt", "!**/build/**")
}

tasks.named("ktlintCheck") { dependsOn("ktlintSourcesCheck") }
tasks.named("ktlintFormat") { dependsOn("ktlintSourcesFormat") }

detekt {
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files("$rootDir/config/detekt/detekt.yml")) // specific config rules
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
    jvmTarget = "11"
}

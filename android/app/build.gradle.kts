import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val repoRoot: File = rootProject.projectDir.parentFile

// package.json es la única fuente de verdad de la versión (se conserva la
// derivación del build Groovy anterior).
val packageJsonText = repoRoot.resolve("package.json").readText()
val appVersionName = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"")
    .find(packageJsonText)?.groupValues?.get(1)
    ?: error("No se encontró \"version\" en package.json")
val versionParts = appVersionName.split(".").map { it.toInt() }
require(versionParts.size == 3) { "versionName debe tener formato major.minor.patch: $appVersionName" }
val (vMajor, vMinor, vPatch) = versionParts
val appVersionCode = vMajor * 10000 + vMinor * 100 + vPatch

val buildTimestamp = System.currentTimeMillis()
// versionCode dinámico para debug. Se escribe en un archivo desde un task (tiempo
// de ejecución) y se lee en configuración: la configuration cache registra el
// archivo como input y se invalida al cambiar, evitando congelar un timestamp
// obsoleto (causa de INSTALL_FAILED_VERSION_DOWNGRADE al reutilizar la caché).
val debugVersionCodeFilePath = layout.buildDirectory.file("generated/debugVersionCode.txt")
    .get().asFile.absolutePath
val writeDebugVersionCode by tasks.registering {
    // Solo se capturan Strings: las referencias al script no son serializables
    // con configuration cache.
    val path = debugVersionCodeFilePath
    outputs.file(path)
    // Sin inputs, Gradle marcaría la task como up-to-date y el archivo nunca
    // se refrescaría; se fuerza ejecución en cada build.
    outputs.upToDateWhen { false }
    doLast {
        val f = File(path)
        f.parentFile?.mkdirs()
        f.writeText((System.currentTimeMillis() / 1000).toString())
    }
}
tasks.named("preBuild") { dependsOn(writeDebugVersionCode) }
val debugVersionCode: Int = File(debugVersionCodeFilePath).let { f ->
    if (f.exists()) f.readText().trim().toIntOrNull() else null
} ?: (System.currentTimeMillis() / 1000).toInt()
val effectiveVersionCode = maxOf(appVersionCode, debugVersionCode)

// local.properties: SDK + claves de firma + posibles claves de Supabase.
// No se registran valores en ningún momento.
val localPropertiesFile = rootProject.file("local.properties")
val keystoreProperties = Properties().apply {
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

fun readDotEnv(file: File): Map<String, String> {
    if (!file.isFile) return emptyMap()
    return runCatching {
        file.readLines(Charsets.UTF_8).mapNotNull { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@mapNotNull null
            val separator = line.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val rawKey = line.substring(0, separator).trim().removePrefix("export ").trim()
            var value = line.substring(separator + 1).trim()
            if (value.length >= 2 &&
                ((value.startsWith("\"") && value.endsWith("\"")) ||
                    (value.startsWith("'") && value.endsWith("'")))) {
                value = value.substring(1, value.length - 1)
            }
            rawKey to value
        }.toMap()
    }.getOrDefault(emptyMap())
}

val dotEnvLocal = readDotEnv(repoRoot.resolve(".env.local"))
val dotEnv = readDotEnv(repoRoot.resolve(".env"))

fun cleanValue(value: String?): String? =
    value?.trim()?.trim('"', '\'')?.takeIf { it.isNotEmpty() }

fun resolveLocalOrEnvValue(key: String, vararg extraAliases: String): String {
    val aliases = listOf(key, "VITE_$key") + extraAliases.toList()
    for (alias in aliases) {
        cleanValue(keystoreProperties.getProperty(alias))?.let { return it }
    }
    for (source in listOf(dotEnvLocal, dotEnv)) {
        for (alias in aliases) {
            cleanValue(source[alias])?.let { return it }
        }
    }
    return ""
}

fun escapeBuildConfigString(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "\\r")

val supabaseUrl = resolveLocalOrEnvValue("SUPABASE_URL")
val supabaseAnonKey = resolveLocalOrEnvValue("SUPABASE_ANON_KEY", "SUPABASE_KEY", "VITE_SUPABASE_KEY")
val googleWebClientId = resolveLocalOrEnvValue("GOOGLE_WEB_CLIENT_ID")

android {
    namespace = "com.franvi.gymlog"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.franvi.gymlog"
        minSdk = 24
        targetSdk = 36
        versionCode = effectiveVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BUILD_TIMESTAMP", "\"$buildTimestamp\"")
        // Valores leídos de local.properties / .env.local / .env en tiempo de build.
        // Si faltan, quedan vacíos y SupabaseConfig usa un fallback seguro.
        buildConfigField("String", "SUPABASE_URL", "\"${escapeBuildConfigString(supabaseUrl)}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${escapeBuildConfigString(supabaseAnonKey)}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${escapeBuildConfigString(googleWebClientId)}\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = keystoreProperties.getProperty("STORE_FILE")
            if (storeFilePath != null) {
                storeFile = file(storeFilePath)
                storePassword = keystoreProperties.getProperty("STORE_PASSWORD")
                keyAlias = keystoreProperties.getProperty("KEY_ALIAS")
                keyPassword = keystoreProperties.getProperty("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // En local usa la misma firma release cuando está configurada; en CI
            // sin local.properties conserva la firma debug por defecto.
            if (keystoreProperties.getProperty("STORE_FILE") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }



    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))

    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.room:room-ktx:2.7.0")
    implementation("androidx.room:room-runtime:2.7.0")
    implementation("com.squareup.moshi:moshi-kotlin:1.15.2")
    implementation("com.squareup.okhttp3:logging-interceptor:4.10.0")
    implementation("com.squareup.okhttp3:okhttp:4.10.0")
    implementation("com.squareup.retrofit2:converter-moshi:2.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("org.robolectric:robolectric:4.16.1")

    androidTestImplementation(platform("androidx.compose:compose-bom:2026.06.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.6.2")

    debugImplementation("androidx.compose.ui:ui-test-manifest")
    debugImplementation("androidx.compose.ui:ui-tooling")

    ksp("androidx.room:room-compiler:2.7.0")
    ksp("com.squareup.moshi:moshi-kotlin-codegen:1.15.2")
}

// Cada build release deja el APK en la raíz del repo con la versión en el
// nombre (mismo comportamiento que el build Groovy anterior). La copia usa
// File IO con rutas capturadas como Strings: Project.copy/referencias al
// script no son serializables con configuration cache.
tasks.configureEach {
    if (name == "assembleRelease") {
        val sourceApkPath = layout.buildDirectory
            .file("outputs/apk/release/app-release.apk").get().asFile.absolutePath
        val destApkPath = File(repoRoot, "GymLog-v$appVersionName.apk").absolutePath
        doLast {
            val src = File(sourceApkPath)
            if (src.exists()) {
                src.copyTo(File(destApkPath), overwrite = true)
            }
        }
    }
}
import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.jcarlosrt.librescan"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.jcarlosrt.librescan"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    signingConfigs {
        // Clave PÚBLICA de la comunidad: permite que cada APK compilado por GitHub
        // se instale como actualización del anterior. No protege contra copias
        // firmadas por terceros; ver README ("Firma del APK").
        create("comunidad") {
            storeFile = file("librescan-comunidad.keystore")
            storePassword = "librescan"
            keyAlias = "librescan"
            keyPassword = "librescan"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("comunidad")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// Descarga los modelos de OCR (español e inglés, tessdata_fast) la primera vez que se compila.
val descargarTessdata by tasks.registering {
    description = "Descarga los modelos de OCR si faltan"
    val destino = layout.projectDirectory.dir("src/main/assets/tessdata").asFile
    outputs.dir(destino)
    doLast {
        destino.mkdirs()
        for (idioma in listOf("spa", "eng")) {
            val f = File(destino, "$idioma.traineddata")
            if (f.exists() && f.length() > 0) continue
            val url = URI("https://github.com/tesseract-ocr/tessdata_fast/raw/main/$idioma.traineddata").toURL()
            logger.lifecycle("Descargando $url")
            url.openStream().use { entrada: java.io.InputStream -> f.outputStream().use { salida -> entrada.copyTo(salida) } }
        }
    }
}
tasks.named("preBuild") { dependsOn(descargarTessdata) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // OCR sin conexión (Apache 2.0)
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.7.0")
}

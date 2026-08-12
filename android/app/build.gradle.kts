import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "es.sinul.notificationsreader"
    // 37 y no 36: las versiones actuales de androidx (core-ktx 1.19, lifecycle 2.11) exigen
    // compilar contra 37, aunque la app siga apuntando a targetSdk 36 en tiempo de ejecución.
    compileSdk = 37

    defaultConfig {
        applicationId = "es.sinul.notificationsreader"
        // 26 es donde NotificationListenerService y los canales de notificación dejan de
        // necesitar ramas por versión; por debajo no compensa para una app de uso propio.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        // AppAuth registra su RedirectUriReceiverActivity con este esquema. Tiene que coincidir
        // con el redirect_uri del cliente en config/clients.ts del auth-server; si no coinciden,
        // el navegador vuelve con un intent que no recoge nadie y el login se queda colgado.
        manifestPlaceholders["appAuthRedirectScheme"] = "es.sinul.notificationsreader"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.security.crypto)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.appauth)

    testImplementation(libs.junit)
}

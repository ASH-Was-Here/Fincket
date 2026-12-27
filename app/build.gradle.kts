plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.fincket.app"

    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.fincket.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 6
        versionName = "1.0.0"

        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.schemaLocation"] = "$projectDir/schemas"
            }
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = providers.gradleProperty("fincketOptimize").orNull == "true"
            }
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.exifinterface)
    coreLibraryDesugaring(libs.desugarjdklibs)
    implementation(libs.jsoup)
    implementation(libs.biometric)
    implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
    implementation(libs.sqlite)
    implementation(libs.tesseract4android)
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.drawerlayout)

    implementation(libs.cardview)

    implementation(libs.recyclerview)

    implementation(libs.mpandroidchart)

    implementation(libs.roomruntime)
    annotationProcessor(libs.roomcompiler)

    implementation(libs.lifecyclelivedata)
    implementation(libs.lifecycleviewmodel)

    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
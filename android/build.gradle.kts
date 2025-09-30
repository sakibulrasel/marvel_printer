plugins {
    id("com.android.library")
}

android {
    namespace = "com.sakibul.marvel_printer"
    compileSdk = 35

    defaultConfig {
        minSdk = 21
         consumerProguardFiles("consumer-rules.pro") // if you have one
    }

    sourceSets {
        getByName("main") {
            // If your native .so files live under android/Libs/<abi>/*.so
//            jniLibs.srcDirs("Libs")
            jniLibs.srcDirs("src/main/jniLibs")
            // If you prefer the conventional location, you can move them to:
            // "src/main/jniLibs" and then remove the line above.
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        // If your AGP/Flutter toolchain is fine with 11, you can keep it.
        // JDK 17 is the safer default with modern AGP, but 11 also works for many.
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures { buildConfig = false }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }
}

repositories {
    flatDir { dirs("Libs") }   // looks for *.aar in android/Libs
}

dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar"))))
//    api("net.java.dev.jna:jna:5.13.0")
    api(files("libs/POSSDKForAndroid.jar"))
    api(files("libs/POSSDKForLib.jar"))
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}

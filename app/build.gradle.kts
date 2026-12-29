plugins { id("com.android.application") }

val devRoot = providers.gradleProperty("livekeys.devRoot").get()

android {
    namespace = "com.livekeys.app"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "com.livekeys.app"
        minSdk = 29 // AMidi
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    // El audio se compila optimizado también en debug.
                    "-DCMAKE_BUILD_TYPE=RelWithDebInfo",
                    "-DFLUIDSYNTH_ANDROID=$devRoot/fluidsynth-android",
                    "-DOBOE_ROOT=$devRoot/oboe/oboe-1.11.2",
                )
            }
        }
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "4.1.2"
        }
    }
    // FluidSynth arrastra otras bibliotecas que CMake no empaqueta por sí solo.
    sourceSets["main"].jniLibs.directories.add("$devRoot/fluidsynth-android/lib")
    packaging { jniLibs.pickFirsts += "lib/*/libfluidsynth.so" }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}

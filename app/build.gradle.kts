plugins { id("com.android.application") }

android {
    namespace = "dev.qd3"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.qd3"
        minSdk = 26
        targetSdk = 36
        versionCode = 31
        versionName = "0.6.23"
    }

    flavorDimensions += "framework"
    productFlavors {
        create("modern") { dimension = "framework" }
        create("legacy") { dimension = "framework" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    "modernCompileOnly"("io.github.libxposed:api:101.0.1")
    "legacyCompileOnly"("de.robv.android.xposed:api:82")
    testImplementation("junit:junit:4.13.2")
}

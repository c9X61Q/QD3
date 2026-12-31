plugins { id("com.android.application") }

android {
    namespace = "dev.qd3.probe"
    compileSdk = 36
    defaultConfig {
        minSdk = 30
        targetSdk = 36
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main").kotlin.srcDir("../app/src/main/kotlin")
}

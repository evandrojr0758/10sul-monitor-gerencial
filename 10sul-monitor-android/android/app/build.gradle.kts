plugins { id("com.android.application") }

android {
    namespace = "br.com.dezsul.monitoroffline"
    compileSdk = 35
    defaultConfig {
        applicationId = "br.com.dezsul.monitoroffline"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.10.0"
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("androidx.work:work-runtime:2.10.1")
}

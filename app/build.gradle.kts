import com.android.build.api.variant.BuildConfigField
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun signingProp(name: String): String? =
    providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(name)?.takeIf { it.isNotBlank() }

android {
    namespace = "org.unishiasy.vehiclelog"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "ir.farmoon.vehiclelog"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val projectDebugKeystore = rootProject.file("debug.keystore")
    if (projectDebugKeystore.isFile) {
        signingConfigs.getByName("debug").storeFile = projectDebugKeystore
    }

    val releaseStoreFilePath = signingProp("FARMOON_RELEASE_STORE_FILE")
    val releaseStorePassword = signingProp("FARMOON_RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = signingProp("FARMOON_RELEASE_KEY_ALIAS")
    val releaseKeyPassword = signingProp("FARMOON_RELEASE_KEY_PASSWORD") ?: releaseStorePassword
    val hasReleaseSigning = !releaseStoreFilePath.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseStoreFilePath).isFile

    if (hasReleaseSigning) {
        signingConfigs.create("release") {
            storeFile = file(releaseStoreFilePath!!)
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets.getByName("androidTest").assets.directories.add("schemas")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

androidComponents.onVariants { variant ->
    val localCloudEnabled =
        variant.buildType == "debug" && providers.gradleProperty("vehiclelogLocalCloud").orNull == "true"
    requireNotNull(variant.buildConfigFields).put(
        "LOCAL_CLOUD_ENABLED",
        BuildConfigField("boolean", localCloudEnabled, null),
    )
}

androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val requestedCode = providers.gradleProperty("vehiclelogReleaseVersionCode").orNull
    val requestedName = providers.gradleProperty("vehiclelogReleaseVersionName").orNull
    if (requestedCode != null || requestedName != null) {
        val versionCode = requestedCode?.toIntOrNull()
        require(versionCode != null && versionCode in 1..2_100_000_000 &&
            versionCode.toString() == requestedCode) {
            "Set vehiclelogReleaseVersionCode to an integer from 1 to 2100000000 without leading zeros."
        }
        require(requestedName != null && requestedName.matches(Regex("[A-Za-z0-9][A-Za-z0-9._+-]{0,63}"))) {
            "Set vehiclelogReleaseVersionName to a 1–64 character ASCII release label."
        }
        variant.outputs.forEach { output ->
            output.versionCode.set(versionCode)
            output.versionName.set(requestedName)
        }
    }
}

ksp {
    // The key/value overload preserves spaces in the schema path on KSP 2.3.6.
    arg("room.schemaLocation", layout.projectDirectory.dir("schemas").asFile.path)
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.test.junit4)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}

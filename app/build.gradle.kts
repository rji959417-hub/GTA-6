import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.security.MessageDigest

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.vicehorizon.vczxqm"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  androidResources {
    noCompress += listOf("mp3", "mpeg", "wav", "ogg", "m4a", "aac")
  }
}

abstract class SyncPublicGlbTask : DefaultTask() {
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val publicGlbFiles: ConfigurableFileCollection

  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val priorityRootFiles: ConfigurableFileCollection

  @get:InputFiles
  @get:PathSensitive(PathSensitivity.RELATIVE)
  abstract val mainAssetFiles: ConfigurableFileCollection

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun sync() {
    val out = outputDir.get().asFile
    out.deleteRecursively()
    out.mkdirs()
    val existingNames = mainAssetFiles.files.filter { it.isFile }.mapTo(HashSet()) { it.name }
    val audioExts = setOf("mp3", "mpeg", "wav", "ogg", "m4a", "aac")
    val seenAudioHashes = HashSet<String>()
    val sortedFiles = publicGlbFiles.files.filter { it.isFile }.sortedWith(compareBy({ it.name.length }, { it.name }))
    for (file in sortedFiles) {
      if (file.name !in existingNames) {
        val ext = file.extension.lowercase()
        if (ext in audioExts) {
          val digest =
            MessageDigest.getInstance("MD5")
              .digest(file.readBytes())
              .joinToString("") { "%02x".format(it) }
          if (!seenAudioHashes.add("$digest:${file.length()}")) continue
        }
        file.copyTo(File(out, file.name), overwrite = true)
      }
    }
    // Root-level user-uploaded FBX/GLB assets take priority over older public/ copies
    val rootFiles = priorityRootFiles.files.filter { it.isFile }.sortedBy { it.name }
    for (file in rootFiles) {
      if (file.name !in existingNames) {
        file.copyTo(File(out, file.name), overwrite = true)
      }
    }
  }
}

val syncPublicGlbAssets =
  tasks.register<SyncPublicGlbTask>("syncPublicGlbAssets") {
    publicGlbFiles.from(
      fileTree("${rootDir}/public") {
        include("**/*.glb", "**/*.gltf", "**/*.fbx", "**/*.mp3", "**/*.mpeg", "**/*.wav", "**/*.ogg", "**/*.m4a", "**/*.aac")
      },
    )
    priorityRootFiles.from(
      fileTree(rootDir) {
        include(
          "cyber_male_charector.glb",
          "Fast_Run.fbx",
          "Idle.fbx",
          "Rifle Idle.fbx",
          "low_poly_tree.glb",
          "tree.glb",
          "air_force_one.glb",
          "low_poly_city_v2.glb",
          "pack_-_low_poly_-_15_building.glb",
          "Running (1).fbx",
          "Jump (1).fbx",
          "Swimming.fbx",
          "Crouch Idle.fbx",
          "Crouch To Prone.fbx",
          "Crouched Run.fbx",
          "Prone To Crouch Transition.fbx",
          "Crouch Rapid Fire.fbx",
          "Fire Rifle.fbx",
          "Run And Throw Grenade.fbx",
          "gun.glb",
          "low-poly_hk_g3.glb",
          "low-poly_rpk-16.glb",
          "ak_47_assault_rifle.glb",
          "m60_machine_gun.glb",
          "pp-19_bizon.glb",
          "mp5_submachine_gun.glb",
          "tactical_tommy_gun.glb",
          "submachine_gun.glb",
          "tommy_gun.glb",
          "mp_40_submachine_gun.glb",
          "audio.json",
          "Ambient birds loop.mpeg",
          "ambient nature loop.mpeg",
          "car horn.mpeg",
          "Engine loop.mpeg",
          "engine rev.mpeg",
          "Footsteps run loop.mpeg",
          "gunshot auto.mpeg",
          "gunshot single.mpeg",
          "Reload rifle.mpeg",
          "reload smg.mpeg",
          "water splash a.mpeg",
          "water splash b.mpeg",
        )
      },
    )
    mainAssetFiles.from(
      fileTree("src/main/assets") {
        include("**/*.glb", "**/*.gltf", "**/*.fbx", "**/*.json", "**/*.mp3", "**/*.mpeg", "**/*.wav", "**/*.ogg", "**/*.m4a", "**/*.aac")
      },
    )
  }

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(
      syncPublicGlbAssets,
      SyncPublicGlbTask::outputDir,
    )
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

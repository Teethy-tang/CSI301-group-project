plugins { alias(libs.plugins.android.application) }
if (file("google-services.json").exists()) { apply(plugin = "com.google.gms.google-services") }

android {
    namespace = "edu.xjtlu.csi301.fogmap"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "edu.xjtlu.csi301.fogmap"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "edu.xjtlu.csi301.fogmap.FogMapTestRunner"
        javaCompileOptions { annotationProcessorOptions { arguments["room.schemaLocation"] = "$projectDir/schemas" } }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { viewBinding = true; buildConfig = true }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint { abortOnError = true }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/courseAssets"))
}

// Only the explicit audited bundle index may enter the APK. Raw materials are never scanned.
val packageCourseAssets by tasks.registering(Sync::class) {
    val index = groovy.json.JsonSlurper().parse(rootProject.file("content/bundles.json")) as Map<*, *>
    val bundles = index["bundles"] as List<*>
    from(rootProject.file("content/bundles.json"))
    bundles.forEach { item ->
        val bundle = item as String
        val base = rootProject.file("content/$bundle")
        val manifest = groovy.json.JsonSlurper().parse(base.resolve("data/manifest.json")) as Map<*, *>
        from(base.resolve("data/manifest.json")) { into("$bundle/data") }
        (manifest["files"] as List<*>).forEach { name -> from(base.resolve("data/$name")) { into("$bundle/data") } }
        val materials = groovy.json.JsonSlurper().parse(base.resolve("data/materials.json")) as List<*>
        materials.forEach { value ->
            val path = (value as Map<*, *>)["pdfPath"] as String?
            if (path != null) from(base.resolve(path)) { into("$bundle/${path.substringBeforeLast('/')}") }
        }
    }
    into(layout.buildDirectory.dir("generated/courseAssets"))
}
tasks.named("preBuild") { dependsOn(packageCourseAssets) }

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.swiperefresh)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.gson)
    testImplementation(libs.junit)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    androidTestImplementation(libs.test.espresso)
}

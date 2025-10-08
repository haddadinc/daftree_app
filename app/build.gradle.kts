import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
//    id ("kotlin-kapt")
    alias(libs.plugins.jetbrains.kotlin.android)
}


android {
    namespace = "com.hpp.daftree"
    compileSdk = 35
    packagingOptions {
        pickFirst("META-INF/DEPENDENCIES")
    }
    defaultConfig {
        applicationId = "com.hpp.daftree"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.5"
        multiDexEnabled = true
        buildConfigField("int", "VERSION_CODE", versionCode.toString())
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }
    applicationVariants.all {
        outputs.all {
            val outputImpl = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            // تنسيق التاريخ والوقت (yyyyMMdd-HHmm)
            val dateFormat = SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault())
            val formattedDate = dateFormat.format(Date())

            outputImpl.outputFileName = "ExpenseTracker-v${versionName}-${formattedDate}.apk"
        }
    }


    buildFeatures {
        buildConfig = true
    }
    buildTypes {
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // لتجربة حجم التطبيق أثناء التطوير
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {

        viewBinding = true
    }
    kotlinOptions {
        jvmTarget = "11"
    }



    packagingOptions {
        exclude ("META-INF/proguard/androidx-annotations.pro")
    }
}

dependencies {

//    implementation(libs.appcompat)
//    implementation(libs.material)
//    implementation(libs.activity)
//    implementation(libs.constraintlayout)
//    testImplementation(libs.junit)
//    androidTestImplementation(libs.ext.junit)
//    androidTestImplementation(libs.espresso.core)

    implementation ("androidx.appcompat:appcompat:1.7.0")
    implementation ("com.google.android.material:material:1.12.0")
    implementation ("androidx.activity:activity:1.10.1")
    implementation ("androidx.constraintlayout:constraintlayout:2.2.1")
    testImplementation ("junit:junit:4.13.2")
    androidTestImplementation ("androidx.test.ext:junit:1.2.1")
    androidTestImplementation ("androidx.test.espresso:espresso-core:3.6.1")


    implementation ("androidx.lifecycle:lifecycle-livedata-ktx:2.9.0")
    implementation ("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.0")
    implementation ("androidx.drawerlayout:drawerlayout:1.2.0")
    implementation ("androidx.coordinatorlayout:coordinatorlayout:1.3.0")


    // Google Sign-In
//    implementation ("com.google.android.gms:play-services-auth:21.3.0")

    // Navigation Component
//    implementation ("androidx.navigation:navigation-fragment:2.7.7")
    implementation ("androidx.navigation:navigation-ui:2.9.0")
    implementation ("androidx.navigation:navigation-fragment:2.9.0")
    implementation ("androidx.preference:preference:1.2.1")
    // Glide (لتحميل وعرض الصور)
    implementation ("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor ("com.github.bumptech.glide:compiler:4.16.0")
// In your app-level build.gradle
    implementation ("com.google.api-client:google-api-client-android:2.2.0")

    implementation("com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0") {
        exclude(group = "org.apache.httpcomponents")
    }
//    implementation ("com.google.api-client:google-api-client-android:2.8.0") // Check for latest
//    implementation ("com.google.apis:google-api-services-calendar:v3-rev20220715-2.0.0") // Check for latest
    implementation ("com.google.http-client:google-http-client-gson:1.44.1")
    implementation ("com.google.code.gson:gson:2.10.1")
    implementation ("de.hdodenhof:circleimageview:3.1.0")

    // Retrofit و Gson لتحويل JSON [43]
    implementation ("com.squareup.retrofit2:retrofit:2.9.0")
    implementation ("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation ("com.squareup.okhttp3:okhttp:4.12.0") // OkHttp (يستخدمه Retrofit داخليًا)
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    // FirebaseUI for Firestore
    implementation ("com.firebaseui:firebase-ui-firestore:8.0.2")
    val room_version = "2.7.2"
    val lifecycle_version = "2.9.1"

    // Room
    implementation ("androidx.room:room-runtime:$room_version")
    annotationProcessor ("androidx.room:room-compiler:$room_version")
    // لدعم RxJava أو Coroutines (اختياري)
    implementation ("androidx.room:room-ktx:$room_version")

    // ViewModel & LiveData
    implementation ("androidx.lifecycle:lifecycle-viewmodel-ktx:$lifecycle_version")
    implementation ("androidx.lifecycle:lifecycle-livedata-ktx:$lifecycle_version")
    val work_version = "2.9.0"
    implementation ("androidx.work:work-runtime-ktx:$work_version")
    // Firebase BoM (Bill of Materials)
    implementation(platform("com.google.firebase:firebase-bom:33.14.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation ("com.google.firebase:firebase-functions")
    implementation ("com.google.firebase:firebase-auth")
    implementation ("com.google.firebase:firebase-firestore")
    implementation ("com.google.firebase:firebase-storage") // إذا كنت ستحتاج لتخزين ملفات مثل صور المستخدمين
    implementation ("com.google.firebase:firebase-messaging") // للإشعارات لاحقًا

     // Google Sign-In
    implementation ("com.google.android.gms:play-services-auth:21.2.0")
    implementation("com.google.android.gms:play-services-location:21.2.0") // مثال

    implementation ("org.mozilla:rhino:1.7.14")
    implementation ("com.itextpdf:itextpdf:5.5.13.2")
    implementation ("androidx.biometric:biometric:1.2.0-alpha05")
//    implementation ("com.ibm.icu:icu4j:73.2")
    implementation ("org.nanohttpd:nanohttpd:2.3.1")
    // Security
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation ("androidx.webkit:webkit:1.14.0")
    implementation ("androidx.multidex:multidex:2.0.1")
//    implementation ("com.airbnb.android:lottie:5.2.0")
//    implementation ("com.facebook.android:facebook-android-sdk:16.0.2")
//
//    // MSAL for Microsoft sign-in (بديل OAuth)
//    implementation ("com.microsoft.identity.client:msal:2.0.17")
    implementation ("com.facebook.android:facebook-android-sdk:18.1.3")
    implementation ("com.facebook.android:facebook-login:18.1.3")
    implementation ("org.jsoup:jsoup:1.17.2")

}
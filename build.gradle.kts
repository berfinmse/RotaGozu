// AGP kendi Kotlin sürümüyle gelir; Firebase kütüphaneleri daha yenisini istediği için
// derleyici burada libs.versions.toml'daki sürüme yükseltilir.
buildscript {
    dependencies {
        classpath(libs.kotlin.gradle.plugin)
    }
}

// Tüm modüllerin ortak eklentileri; uygulanmaları modül dosyalarında yapılır.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false
}

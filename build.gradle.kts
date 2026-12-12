plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.mp) apply false
    alias(libs.plugins.android.application) apply false
}

// Versão única do app: -PappVersion=1.2.3 (usado pelo CI a partir da tag)
val appVersion: String = (findProperty("appVersion") as String?)?.removePrefix("v") ?: "1.0.0"
extra["appVersion"] = appVersion

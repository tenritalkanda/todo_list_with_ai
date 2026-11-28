plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.sonarqube)
}

// key + org harus sama persis dengan project yang dibuat saat onboarding SonarQube Cloud
sonar {
    properties {
        property("sonar.projectKey", "tenritalkanda_todo_list_with_ai")
        property("sonar.organization", "tenritalkanda-1")
        property("sonar.host.url", "https://sonarcloud.io")
    }
}

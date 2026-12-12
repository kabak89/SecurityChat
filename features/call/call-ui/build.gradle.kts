plugins {
    id("securitychat.convention.base")
    id("securitychat.convention.screenshot")
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

conventionBasePlugin {
    namespace = "com.security.chat.multiplatform.features.call.ui"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.resources)

            implementation(projects.common.coreUi)
            implementation(projects.common.uiKit)
            implementation(projects.common.permission)

            api(projects.features.call.callComponentApi)

            implementation(projects.features.call.callDomain)
        }
        jvmTest.dependencies {
            implementation(projects.common.coreTest)
        }
    }
}

dependencies {
    "androidRuntimeClasspath"(libs.androidx.ui.tooling)
}

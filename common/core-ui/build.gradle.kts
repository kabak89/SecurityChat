plugins {
    id("securitychat.convention.base")
    id("securitychat.convention.screenshot")
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

conventionBasePlugin {
    namespace = "com.security.chat.multiplatform.common.core.ui"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.resources)
            implementation(libs.decompose.extensions.compose.experimental)

            api(libs.compose.material3)
            api(libs.decompose.extensions.compose)
            api(libs.lifecycle.viewmodel.compose)
            api(libs.lifecycle.runtime.compose)
            api(libs.koin.core)
            api(libs.koin.compose)
            api(libs.koin.composeVM)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.collections.immutable)

            implementation(projects.common.coreDomain)
            implementation(projects.common.coreComponent)

            api(projects.common.iconsKit)
            api(projects.common.log)
            api(projects.common.localization)
            api(projects.common.error)
            api(projects.common.analytics)
        }
        jvmTest.dependencies {
            implementation(projects.common.coreTest)
        }
    }
}

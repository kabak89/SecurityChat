plugins {
    id("securitychat.convention.base")
    id("securitychat.convention.screenshot")
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
}

conventionBasePlugin {
    namespace = "com.security.chat.multiplatform.features.main.ui"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.resources)
            implementation(libs.decompose.extensions.compose.experimental)
            implementation(projects.common.coreUi)
            implementation(projects.common.uiKit)

            api(projects.features.main.mainComponentApi)
            implementation(projects.features.chats.chatsUi)
            implementation(projects.features.chat.chatUi)
            implementation(projects.features.chatInfo.chatInfoUi)
            implementation(projects.features.settings.settingsUi)
            implementation(projects.features.addChat.addChatUi)
        }
        jvmTest.dependencies {
            implementation(projects.common.coreTest)
        }
    }
}

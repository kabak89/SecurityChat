plugins {
    id("securitychat.convention.base")
    alias(libs.plugins.kotlinxSerialization)
}

conventionBasePlugin {
    namespace = "com.security.chat.multiplatform.features.main.component"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.features.main.mainComponentApi)
            api(projects.common.coreComponent)

            implementation(projects.features.chats.chatsComponent)
            implementation(projects.features.chats.chatsDomain)
            implementation(projects.features.chat.chatComponent)
            implementation(projects.features.chatInfo.chatInfoComponent)
            implementation(projects.features.settings.settingsComponent)
            implementation(projects.features.addChat.addChatComponent)
        }
    }
}

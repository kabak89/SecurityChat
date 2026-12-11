package com.security.chat.multiplatform

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.security.chat.multiplatform.common.core.db.NotSecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.db.SecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.permission.PermissionsManager
import com.security.chat.multiplatform.common.permission.entity.AllowanceResult
import com.security.chat.multiplatform.common.permission.entity.Permission
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.common.settings.PublicSettings
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.mockNetworkModule
import com.security.chat.multiplatform.testutil.pauseForVideo
import com.security.chat.multiplatform.testutil.runAppUiTest
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.koin.dsl.module
import org.koin.dsl.onClose
import securitychat.common.localization.generated.resources.common_allow
import securitychat.common.localization.generated.resources.common_cancel
import securitychat.common.localization.generated.resources.notification_permission_bluetooth_description
import securitychat.common.localization.generated.resources.notifications_bluetooth_restricted_message
import securitychat.common.localization.generated.resources.permissions_open_settings
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@Tag("ui")
class ChatListUpdatedUserBluetoothPermissionTest {

    @Test
    fun `updated user without Bluetooth access sees the permission rationale`() {
        val encryptedSettings = MemorySettings().apply {
            putString("KEY_USER_ID", "updated-user")
            putString(
                "KEY_TOKENS",
                """{"accessToken":"updated-access","refreshToken":"updated-refresh"}""",
            )
            putBoolean("KEY_IS_ONBOARDING_PASSED", true)
        }
        val publicSettings = MemorySettings().apply {
            putBoolean("KEY_CHAT_LIST_LAUNCH_RECORDED", true)
        }
        val permissionModule = module {
            single<EncryptedSettings> { encryptedSettings }
            single<PublicSettings> { publicSettings }
            single<PermissionsManager> { RestrictedPermissionsManager() }
            single { InMemoryDatabaseDriverFactory() } onClose { factory -> factory?.close() }
            single<SecuredDatabaseDriverFactory> { get<InMemoryDatabaseDriverFactory>() }
            single<NotSecuredDatabaseDriverFactory> { get<InMemoryDatabaseDriverFactory>() }
        }
        val networkModule = mockNetworkModule {
            respond(
                content = """{"groupChats":[]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString(),
                ),
            )
        }

        runAppUiTest(
            testModules = listOf(permissionModule, networkModule),
            videoName = "chat-list-updated-user-bluetooth-permission",
            videoSampleInterval = 200.milliseconds,
        ) {
            val rationale = getString(StringRes.notification_permission_bluetooth_description)
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(rationale).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(rationale).assertIsDisplayed()
            onNodeWithText(getString(StringRes.common_allow)).assertIsDisplayed()
            onNodeWithText(getString(StringRes.common_cancel)).performClick()
            pauseForVideo(1.seconds)

            val settingsMessage = getString(StringRes.notifications_bluetooth_restricted_message)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(settingsMessage).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(settingsMessage).assertIsDisplayed()
            onNodeWithText(getString(StringRes.permissions_open_settings)).assertIsDisplayed()
            onNodeWithText(getString(StringRes.common_cancel)).assertIsDisplayed()
        }
    }

    private class RestrictedPermissionsManager : PermissionsManager {

        override fun isPermissionAllowed(permission: Permission): AllowanceResult =
            if (permission == Permission.Bluetooth) {
                AllowanceResult.Restricted
            } else {
                AllowanceResult.Allowed
            }

        override fun openAppSettings() = Unit
    }

    private class InMemoryDatabaseDriverFactory :
        SecuredDatabaseDriverFactory,
        NotSecuredDatabaseDriverFactory {

        private val drivers = mutableListOf<SqlDriver>()

        override fun createDriver(
            databaseName: String,
            sqlSchema: SqlSchema<QueryResult.AsyncValue<Unit>>,
            version: Int,
        ): SqlDriver {
            val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
            runBlocking { sqlSchema.create(driver).await() }
            drivers += driver
            return driver
        }

        fun close() {
            drivers.forEach(SqlDriver::close)
            drivers.clear()
        }
    }
}

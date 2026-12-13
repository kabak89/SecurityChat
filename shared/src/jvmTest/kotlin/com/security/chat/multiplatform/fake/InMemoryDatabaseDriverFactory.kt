package com.security.chat.multiplatform.fake

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.security.chat.multiplatform.common.core.db.NotSecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.db.SecuredDatabaseDriverFactory
import kotlinx.coroutines.runBlocking
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose

internal fun inMemoryDatabaseModule(): Module {
    return module {
        single { InMemoryDatabaseDriverFactory() } onClose { factory -> factory?.close() }
        single<SecuredDatabaseDriverFactory> { get<InMemoryDatabaseDriverFactory>() }
        single<NotSecuredDatabaseDriverFactory> { get<InMemoryDatabaseDriverFactory>() }
    }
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

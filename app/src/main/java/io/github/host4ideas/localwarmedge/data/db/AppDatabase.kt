/*
 * Copyright 2026 host4ideas (https://github.com/host4ideas)
 * Copyright 2026 LocalWarmEdge contributors
 * SPDX-License-Identifier: AGPL-3.0-only
 *
 * This file is part of LocalWarmEdge by host4ideas.
 * Project: https://github.com/host4ideas/LocalWarmEdge
 *
 * Additional attribution terms under GNU AGPL v3 section 7(b): see NOTICE.
 *
 * LocalWarmEdge is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * LocalWarmEdge is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
 * or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with LocalWarmEdge. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.host4ideas.localwarmedge.data.db

import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.annotation.VisibleForTesting
import androidx.room.TypeConverters
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

@Database(
    entities = [PreloadedChat::class, ChatMessage::class, DocumentChunk::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun preloadedChatDao(): PreloadedChatDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun documentChunkDao(): DocumentChunkDao

    companion object {
        private const val TAG = "AppDatabase"
        private const val DB_NAME = "localwarmedge.db"

        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME,
            )
                // Android's platform SQLite does not always ship FTS5 (notably some emulators).
                // The bundled SQLite build guarantees the FTS5 module on every supported device.
                .setDriver(BundledSQLiteDriver())
                .addCallback(Fts5Callback)
                .build()
        }

        /**
         * In-memory database used by instrumented E2E tests. The FTS5 callback is identical to
         * production, so search behavior is exercised against the real SQLite implementation.
         */
        @VisibleForTesting
        fun buildInMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
            )
                .setDriver(BundledSQLiteDriver())
                .addCallback(Fts5Callback)
                .allowMainThreadQueries()
                .build()

        private object Fts5Callback : Callback() {
            // Room 2.8 invokes the SQLiteConnection overloads when a SQLiteDriver is configured.
            override fun onCreate(connection: SQLiteConnection) {
                super.onCreate(connection)
                Fts5Schema.ensure(connection)
            }

            override fun onOpen(connection: SQLiteConnection) {
                super.onOpen(connection)
                Fts5Schema.ensure(connection)
            }

            // Keep support-database handling for SupportSQLiteOpenHelper-based hosts.
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                Fts5Schema.ensure(db)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                Fts5Schema.ensure(db)
            }
        }
    }
}

/**
 * FTS5 is created outside of Room because Room does not expose an @Fts5 annotation. The virtual
 * table uses external content, so the ordinary [DocumentChunk] table remains the source of truth
 * and triggers keep the two copies in sync atomically.
 */
object Fts5Schema {
    @Volatile
    var available: Boolean = false
        private set

    private const val FTS_TABLE = "document_chunks_fts"

    fun ensure(db: SupportSQLiteDatabase) {
        try {
            ensureStatements(
                hasTable = { hasFtsTable(db) },
                execute = { db.execSQL(it) },
            )
        } catch (error: SQLiteException) {
            unavailable(error)
        }
    }

    fun ensure(connection: SQLiteConnection) {
        try {
            ensureStatements(
                hasTable = { hasFtsTable(connection) },
                execute = { sql -> connection.prepare(sql).use { it.step() } },
            )
        } catch (error: Exception) {
            unavailable(error)
        }
    }

    private inline fun ensureStatements(hasTable: () -> Boolean, execute: (String) -> Unit) {
        val existed = hasTable()
        execute(createTableSql)
        execute(createInsertTriggerSql)
        execute(createDeleteTriggerSql)
        execute(createUpdateTriggerSql)
        if (!existed) {
            execute("INSERT INTO $FTS_TABLE($FTS_TABLE) VALUES('rebuild')")
        }
        available = true
    }

    private fun unavailable(error: Exception) {
        available = false
        Log.w(
            "Fts5Schema",
            "FTS5 is unavailable; local document search will use the LIKE fallback.",
            error,
        )
    }

    private fun hasFtsTable(db: SupportSQLiteDatabase): Boolean =
        db.query(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1",
            arrayOf(FTS_TABLE),
        ).use { cursor -> cursor.moveToFirst() }

    private fun hasFtsTable(connection: SQLiteConnection): Boolean =
        connection.prepare(
            "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1",
        ).use { statement ->
            statement.bindText(1, FTS_TABLE)
            statement.step()
        }

    private val createTableSql = """
        CREATE VIRTUAL TABLE IF NOT EXISTS $FTS_TABLE USING fts5(
            content,
            displayName,
            content='document_chunks',
            content_rowid='id',
            tokenize='unicode61 remove_diacritics 2'
        )
    """.trimIndent()

    private val createInsertTriggerSql = """
        CREATE TRIGGER IF NOT EXISTS document_chunks_ai
        AFTER INSERT ON document_chunks BEGIN
            INSERT INTO $FTS_TABLE(rowid, content, displayName)
            VALUES (new.id, new.content, new.displayName);
        END
    """.trimIndent()

    private val createDeleteTriggerSql = """
        CREATE TRIGGER IF NOT EXISTS document_chunks_ad
        AFTER DELETE ON document_chunks BEGIN
            INSERT INTO $FTS_TABLE($FTS_TABLE, rowid, content, displayName)
            VALUES ('delete', old.id, old.content, old.displayName);
        END
    """.trimIndent()

    private val createUpdateTriggerSql = """
        CREATE TRIGGER IF NOT EXISTS document_chunks_au
        AFTER UPDATE ON document_chunks BEGIN
            INSERT INTO $FTS_TABLE($FTS_TABLE, rowid, content, displayName)
            VALUES ('delete', old.id, old.content, old.displayName);
            INSERT INTO $FTS_TABLE(rowid, content, displayName)
            VALUES (new.id, new.content, new.displayName);
        END
    """.trimIndent()
}

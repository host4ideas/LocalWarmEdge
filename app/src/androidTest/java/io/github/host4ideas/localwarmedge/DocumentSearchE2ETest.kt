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
package io.github.host4ideas.localwarmedge

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.host4ideas.localwarmedge.data.db.AppDatabase
import io.github.host4ideas.localwarmedge.data.db.DocumentChunk
import io.github.host4ideas.localwarmedge.data.db.Fts5Schema
import io.github.host4ideas.localwarmedge.data.repository.DocumentRepository
import io.github.host4ideas.localwarmedge.rag.LocalDocIndexer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device E2E of the actual Room + SQLite FTS5 pipeline, including the triggers that mirror
 * ordinary document chunks into the virtual table and the folder-prefix retrieval filter.
 */
@RunWith(AndroidJUnit4::class)
class DocumentSearchE2ETest {
    @Test
    fun fts5RetrievesAndFiltersByFolder() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = AppDatabase.buildInMemory(context)
        try {
            val dao = database.documentChunkDao()
            dao.chunkCount()
            assumeTrue(
                "This device's SQLite build does not expose FTS5",
                Fts5Schema.available,
            )
            dao.insertAll(
                listOf(
                    DocumentChunk(
                        documentUri = "content://docs/tree/Work/document/budget.md",
                        displayName = "budget.md",
                        mimeType = "text/markdown",
                        chunkIndex = 0,
                        content = "Quarterly pricing was approved by finance for the new plan.",
                        lastModified = 1L,
                    ),
                    DocumentChunk(
                        documentUri = "content://docs/tree/Home/document/garden.md",
                        displayName = "garden.md",
                        mimeType = "text/markdown",
                        chunkIndex = 0,
                        content = "Tomato planting starts after the last frost in the garden.",
                        lastModified = 2L,
                    ),
                ),
            )
            val indexer = LocalDocIndexer(context, DocumentRepository(dao))

            val all = indexer.retrieve("quarterly pricing", limit = 5)
            assertEquals(1, all.size)
            assertEquals("budget.md", all.first().displayName)
            assertTrue(all.first().snippet.contains("pricing", ignoreCase = true))

            val workOnly = indexer.retrieve(
                "quarterly",
                limit = 5,
                folderUri = "content://docs/tree/Work",
            )
            assertEquals(1, workOnly.size)
            assertEquals("budget.md", workOnly.first().displayName)

            val homeOnly = indexer.retrieve(
                "pricing",
                limit = 5,
                folderUri = "content://docs/tree/Home",
            )
            assertTrue(homeOnly.isEmpty())
        } finally {
            database.close()
        }
    }
}

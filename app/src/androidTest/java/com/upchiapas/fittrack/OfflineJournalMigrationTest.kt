package com.upchiapas.fittrack

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.upchiapas.fittrack.core.database.*
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class OfflineJournalMigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @get:Rule val migration = MigrationTestHelper(instrumentation, RoutineDatabase::class.java)

    @Test fun migrationPreservesCacheAndJournalSurvivesReopeningWithTheSameLease() = runBlocking {
        val context = instrumentation.targetContext
        val name = "qa-offline-${UUID.randomUUID()}.db"
        val expiration = System.currentTimeMillis() + 60_000
        val initial = TokenSnapshot("synthetic-a", expiration, 1, "athlete-a")
        val session = SessionSnapshot().apply { current = initial }
        fun open(): RoutineDatabase = Room.databaseBuilder(context, RoutineDatabase::class.java, name)
            .addMigrations(OFFLINE_MIGRATION).build()
        try {
            migration.createDatabase(name, 1).use { old ->
                old.execSQL("""
                    INSERT INTO routine_sync (ownerId, relationshipId, trainerId, syncedAt, relationshipPayload)
                    VALUES ('athlete-a', 'link', 'coach', 42, '{}')
                """)
            }
            migration.runMigrationsAndValidate(name, 2, true, OFFLINE_MIGRATION).close()
            val beforeRestart = open()
            try {
                val db = beforeRestart
                assertEquals("link", db.routines().metadata("athlete-a")?.relationshipId)
                val journal = OfflineWrites(db, session, context)
                journal.edit(initial, "habit-write", "day") { "water" to null }
                journal.edit(initial, "habit-write", "day") { "water-sleep" to null }
                journal.edit(initial, "exercise-write", "routine/exercise") { "exercise" to null }
            } finally { beforeRestart.close() }
            val restored = initial.copy(generation = 2)
            session.current = restored
            val afterRestart = open()
            try {
                val db = afterRestart
                val journal = OfflineWrites(db, session, context)
                assertEquals("water-sleep", journal.rows(restored, "habit-write").single().payload)
                assertEquals("exercise", journal.rows(restored, "exercise-write").single().payload)
                assertTrue(runCatching { journal.rows(initial, "habit-write") }.exceptionOrNull() is CancellationException)
                val another = TokenSnapshot("synthetic-b", expiration, 3, "athlete-b")
                session.current = another
                assertTrue(journal.rows(another, "habit-write").isEmpty())
                val newSession = initial.copy(token = "new-token", generation = 4)
                session.current = newSession
                assertTrue(journal.rows(newSession, "habit-write").isEmpty())
                journal.clear()
                session.current = restored
                assertTrue(journal.rows(restored, "habit-write").isEmpty())
            } finally { afterRestart.close() }
        } finally {
            context.deleteDatabase(name)
        }
    }
}

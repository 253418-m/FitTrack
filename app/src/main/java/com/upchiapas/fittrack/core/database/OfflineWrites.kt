package com.upchiapas.fittrack.core.database

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.work.*
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.TokenSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map

@Entity(tableName = "athlete_offline", primaryKeys = ["owner", "lease", "kind", "key"])
data class OfflineRow(val owner: String, val lease: String, val kind: String, val key: String,
    val payload: String, val error: String? = null)

@Dao
interface OfflineDao {
    @Query("SELECT * FROM athlete_offline WHERE owner=:owner AND lease=:lease AND kind=:kind ORDER BY `key`")
    suspend fun rows(owner: String, lease: String, kind: String): List<OfflineRow>
    @Query("SELECT * FROM athlete_offline WHERE owner=:owner AND lease=:lease AND kind=:kind ORDER BY `key`")
    fun observe(owner: String, lease: String, kind: String): kotlinx.coroutines.flow.Flow<List<OfflineRow>>
    @Upsert suspend fun put(row: OfflineRow)
    @Delete suspend fun remove(row: OfflineRow)
    @Query("DELETE FROM athlete_offline") suspend fun clear()
}

val OFFLINE_MIGRATION = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cached_exercises ADD COLUMN completedAt TEXT")
        db.execSQL("""CREATE TABLE athlete_offline (
            owner TEXT NOT NULL, lease TEXT NOT NULL, kind TEXT NOT NULL, `key` TEXT NOT NULL,
            payload TEXT NOT NULL, error TEXT, PRIMARY KEY(owner, lease, kind, `key`))""")
    }
}

@Singleton
class OfflineWrites @Inject constructor(
    private val db: RoutineDatabase, private val session: SessionSnapshot,
    @ApplicationContext private val context: Context
) {
    private val dao get() = db.offline()
    fun active(owner: String): TokenSnapshot =
        session.current?.takeIf { it.ownerId == owner && it.expiresAt > System.currentTimeMillis() }
            ?: throw CancellationException("Session changed")
    fun check(lease: TokenSnapshot) {
        if (lease != active(requireNotNull(lease.ownerId))) throw CancellationException("Session changed")
    }

    // Survives process recreation for the same stored JWT; never persist the JWT itself.
    private fun stamp(lease: TokenSnapshot) =
        MessageDigest.getInstance("SHA-256").digest(lease.token.toByteArray()).joinToString("") { "%02x".format(it) }
    fun observe(lease: TokenSnapshot, kind: String) =
        dao.observe(requireNotNull(lease.ownerId), stamp(lease), kind).map { check(lease); it }
    suspend fun rows(lease: TokenSnapshot, kind: String): List<OfflineRow> {
        check(lease)
        return dao.rows(requireNotNull(lease.ownerId), stamp(lease), kind).also { check(lease) }
    }

    suspend fun edit(lease: TokenSnapshot, kind: String, key: String,
        change: (OfflineRow?) -> Pair<String, String?>?) = db.withTransaction {
        check(lease)
        val owner = requireNotNull(lease.ownerId)
        val hash = stamp(lease)
        val previous = dao.rows(owner, hash, kind).firstOrNull { it.key == key }
        val next = change(previous)
        if (next != null) dao.put(OfflineRow(owner, hash, kind, key, next.first, next.second))
        else previous?.let { dao.remove(it) }
        check(lease)
    }

    suspend fun clear() = dao.clear()

    fun schedule(lease: TokenSnapshot) {
        check(lease)
        val request = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf("owner" to lease.ownerId, "lease" to stamp(lease)))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "athlete_offline:${lease.ownerId}", ExistingWorkPolicy.APPEND_OR_REPLACE, request
        )
    }
    fun matches(lease: TokenSnapshot, stamp: String?) = stamp(lease) == stamp
}

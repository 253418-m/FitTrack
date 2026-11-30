package com.upchiapas.fittrack.features.steps.data

import android.content.Context
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.features.steps.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** No sensor reference is persisted: reopening always establishes a fresh active interval. */
class StepPreferences(context: Context, private val session: SessionSnapshot) : StepPersistence {
    private val preferences = context.applicationContext.getSharedPreferences("private_steps", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    override suspend fun read(scope: StepScope): StoredSteps? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val lease = session.current
            if (lease?.ownerId != scope.accountId || lease.expiresAt <= System.currentTimeMillis()) return@withContext null
            if (preferences.getString("account", null) != scope.accountId ||
                preferences.getString("date", null) != scope.date.toString() ||
                preferences.getInt("generation", -1) != scope.resetGeneration) null
            else StoredSteps(scope, preferences.getInt("observed", 0),
                preferences.getBoolean("uncertain", false))
        }
    }
    override suspend fun write(record: StoredSteps) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val lease = session.current
            if (lease?.ownerId != record.scope.accountId || lease.expiresAt <= System.currentTimeMillis())
                throw kotlinx.coroutines.CancellationException("Session changed")
            check(preferences.edit().putString("account", record.scope.accountId)
                .putString("date", record.scope.date.toString())
                .putInt("generation", record.scope.resetGeneration)
                .putInt("observed", record.observed).putBoolean("uncertain", record.uncertain).commit())
            if (session.current != lease) {
                check(preferences.edit().clear().commit())
                throw kotlinx.coroutines.CancellationException("Session changed")
            }
        }
    }
    override suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) { check(preferences.edit().clear().commit()) }
    }
}

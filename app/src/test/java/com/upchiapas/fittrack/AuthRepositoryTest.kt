@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.upchiapas.fittrack

import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.core.session.*
import com.upchiapas.fittrack.features.auth.data.*
import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.biometrics.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AuthRepositoryTest {
    private val user = UserDto("00000000-0000-4000-8000-000000000001", "Ana", "ana", "ana@example.com", "ATHLETE", "2026-11-27T00:00:00Z")
    private inner class Api : AuthApi {
        var response = SessionDto("test-token", "bearer", 60, user)
        var gate: CompletableDeferred<Unit>? = null
        var failure: AuthError? = null
        var validate: suspend () -> Unit = {}
        override suspend fun login(body: LoginDto): SessionDto { gate?.await(); return response }
        override suspend fun validateRemembered(validation: SessionValidation): UserDto { validate(); return me() }
        override suspend fun me(): UserDto { failure?.let { throw AuthFailure(it) }; return response.user }
    }
    private class Store : SessionStore {
        var saved: StoredSession? = null
        var marker: StoredRemembered? = null
        var failWrite = false
        var failClear = false
        override suspend fun read(): StoredAccess? {
            check(saved == null || marker == null)
            return marker ?: saved
        }
        override suspend fun write(session: StoredSession) {
            if (failWrite) error("storage")
            marker = null
            saved = session
        }
        override suspend fun remember(recordId: String) {
            saved = null
            marker = StoredRemembered(recordId)
        }
        override suspend fun clear() {
            saved = null
            marker = null
            if (failClear) error("storage")
        }
    }
    private object Proof : BiometricOperation

    private class Vault : BiometricRepository {
        var record: RecoveredCredential? = null
        var invalidKey = false
        var failSeal = false
        var failOpen = false
        var corrupt = false
        override fun availability() = BiometricAvailability.Ready
        override fun remembered(): RememberedAccount? { check(!corrupt); return record?.account }
        override fun prepare(account: String, purpose: BiometricPurpose): BiometricOperation = Proof
        override fun seal(operation: BiometricOperation, account: String, token: String, expiresAt: Long) {
            check(!failSeal)
            record = RecoveredCredential(RememberedAccount(account, expiresAt, "sealed"), token)
        }
        override fun open(operation: BiometricOperation): RecoveredCredential {
            check(!failOpen)
            return checkNotNull(record)
        }
        override fun checkKey(account: RememberedAccount) { check(!invalidKey) }
        override fun forget() { record = null; corrupt = false }
    }

    @Test fun sportsRolesRestoreActiveAcrossRecreationAndRequireBiometricsOnlyAfterClose() = runTest {
        for (role in listOf(Role.ATHLETE, Role.TRAINER)) {
            val store = Store()
            val vault = Vault()
            val api = Api().apply { response = response.copy(user = user.copy(role = role.name)) }
            fun newProcess() = SessionSnapshot().let { snapshot ->
                snapshot to AuthRepositoryImpl(api, store, snapshot, Json, backgroundScope, biometrics = vault) {
                    testScheduler.currentTime
                }
            }
            val (firstSnapshot, firstRepo) = newProcess()
            firstRepo.login(LoginInput("ana@example.com", "fixture"))
            val active = firstRepo.state.value as SessionState.Authenticated
            firstRepo.enableBiometrics(active, Proof)
            firstRepo.restore() // New root host with the same repository.
            assertSame(active, firstRepo.state.value)
            assertEquals(active.expiresAt, store.saved?.expiresAt)
            assertNull(store.marker)
            assertNotNull(firstSnapshot.current)

            val (coldSnapshot, coldRepo) = newProcess()
            api.validate = { assertNull(coldSnapshot.current) }
            coldRepo.restore()
            assertEquals(role, (coldRepo.state.value as SessionState.Authenticated).user.role)
            coldRepo.closeAccess()
            assertTrue(coldRepo.state.value is SessionState.Remembered)
            assertNull(coldSnapshot.current)
            assertNull(store.saved)
            assertEquals(vault.record?.account?.recordId, store.marker?.recordId)

            val (rememberedSnapshot, rememberedRepo) = newProcess()
            api.validate = { error("A remembered session must not validate without biometrics") }
            rememberedRepo.restore()
            val remembered = rememberedRepo.state.value as SessionState.Remembered
            assertNull(rememberedSnapshot.current)
            vault.failOpen = true
            assertTrue(runCatching { rememberedRepo.recoverBiometrically(remembered, Proof) }.isFailure)
            assertSame(remembered, rememberedRepo.state.value)
            assertNull(rememberedSnapshot.current)
            vault.failOpen = false
            api.validate = {
                assertNull(rememberedSnapshot.current)
                assertSame(remembered, rememberedRepo.state.value)
                assertNull(store.saved)
            }
            advanceTimeBy(1_000)
            rememberedRepo.recoverBiometrically(remembered, Proof)
            val recovered = rememberedRepo.state.value as SessionState.Authenticated
            assertEquals(active.expiresAt, recovered.expiresAt)
            assertEquals(role, recovered.user.role)
            assertEquals(active.expiresAt, store.saved?.expiresAt)
            assertNull(store.marker)

            val (reopenedSnapshot, reopenedRepo) = newProcess()
            api.validate = { assertNull(reopenedSnapshot.current) }
            reopenedRepo.restore()
            assertEquals(role, (reopenedRepo.state.value as SessionState.Authenticated).user.role)
            reopenedRepo.logout()
            assertNull(store.saved)
            assertNull(store.marker)
            assertNull(vault.record)
            assertNull(reopenedSnapshot.current)
        }
    }

    @Test fun rememberedTemporaryFailureKeepsItBut401PurgesIt() = runTest {
        val snapshot = SessionSnapshot()
        val store = Store().apply { remember("sealed") }
        val vault = Vault().apply { seal(Proof, user.id, "test-token", 60000) }
        val api = Api()
        val repo = AuthRepositoryImpl(api, store, snapshot, Json, backgroundScope, biometrics = vault) { testScheduler.currentTime }
        repo.restore()
        assertNull(store.saved)
        assertNull(snapshot.current)
        api.failure = AuthError.Offline
        repo.recoverBiometrically(repo.state.value as SessionState.Remembered, Proof)
        assertEquals(AuthError.Offline, (repo.state.value as SessionState.Remembered).error)
        assertNull(snapshot.current)
        assertNull(snapshot.validation)
        assertNotNull(vault.record)
        api.failure = AuthError.Expired
        repo.recoverBiometrically(repo.state.value as SessionState.Remembered, Proof)
        assertEquals(SessionState.SignedOut(AuthError.Expired), repo.state.value)
        assertNull(vault.record)
        assertNull(snapshot.current)
    }

    @Test fun failedEnrollmentKeepsActiveSessionAndThenClosesDefinitively() = runTest {
        val snapshot = SessionSnapshot()
        val store = Store()
        val vault = Vault().apply { failSeal = true }
        val repo = AuthRepositoryImpl(Api(), store, snapshot, Json, backgroundScope, biometrics = vault) { testScheduler.currentTime }
        repo.login(LoginInput("ana@example.com", "fixture"))
        val enrollment = runCatching { repo.enableBiometrics(repo.state.value as SessionState.Authenticated, Proof) }
        assertTrue(enrollment.isFailure)
        assertNotNull(store.saved)
        assertNull(store.marker)
        assertNull(vault.record)
        repo.closeAccess()
        assertTrue(repo.state.value is SessionState.SignedOut)
        assertNull(snapshot.current)
    }

    @Test fun rememberedExpiryAndPasswordReplacementKeepOneSession() = runTest {
        val snapshot = SessionSnapshot()
        val store = Store().apply { remember("sealed") }
        val vault = Vault().apply { seal(Proof, "previous-account", "test-token", 2) }
        val repo = AuthRepositoryImpl(Api(), store, snapshot, Json, backgroundScope, biometrics = vault) { testScheduler.currentTime }
        repo.restore()
        val expired = repo.state.value as SessionState.Remembered
        advanceTimeBy(3)
        runCurrent()
        assertEquals(SessionState.SignedOut(AuthError.Expired), repo.state.value)
        assertNull(vault.record)
        vault.seal(Proof, "previous-account", "test-token", 60000)
        store.remember("sealed")
        repo.restore()
        repo.login(LoginInput("ana@example.com", "fixture"))
        repo.recoverBiometrically(expired, Proof)
        assertNull(vault.record)
        assertEquals(user.id, snapshot.current?.ownerId)
        assertEquals(60003L, store.saved?.expiresAt)
    }

    @Test fun interruptedCloseOrRestoreNeverUsesAnAmbiguousDiskState() = runTest {
        for (mode in 0..2) {
            val snapshot = SessionSnapshot()
            val vault = Vault().apply { seal(Proof, user.id, "protected-fixture", 60_000) }
            val store = Store().apply {
                // Key lost before committing close, conflicting records, or a mismatched marker.
                if (mode == 1) saved = StoredSession("residual", 60_000, user.id)
                if (mode != 0) marker = StoredRemembered("different-record")
            }
            val api = Api().apply { validate = { error("Inconsistent data must never reach users/me") } }
            val repo = AuthRepositoryImpl(api, store, snapshot, Json, backgroundScope, biometrics = vault) { 0 }
            repo.restore()
            assertEquals(SessionState.SignedOut(AuthError.Storage), repo.state.value)
            assertNull(snapshot.current)
            assertNull(store.saved)
            assertNull(store.marker)
            assertNull(vault.record)
        }
    }

    @Test fun failedRememberedRecoveryWriteDoesNotAuthorizeTheSession() = runTest {
        val snapshot = SessionSnapshot()
        val vault = Vault().apply { seal(Proof, user.id, "protected-fixture", 60_000) }
        val store = Store().apply { remember("sealed"); failWrite = true }
        val repo = AuthRepositoryImpl(Api(), store, snapshot, Json, backgroundScope, biometrics = vault) { 0 }
        repo.restore()
        repo.recoverBiometrically(repo.state.value as SessionState.Remembered, Proof)
        assertFalse(repo.state.value is SessionState.Authenticated)
        assertNull(snapshot.current)
        assertNull(store.saved)
    }

    @Test fun corruptVaultDoesNotFallBackToOrdinaryDiskSession() = runTest {
        val snapshot = SessionSnapshot()
        val store = Store().apply { saved = StoredSession("old-disk-fixture", 60000) }
        val vault = Vault().apply { corrupt = true }
        val repo = AuthRepositoryImpl(Api(), store, snapshot, Json, backgroundScope, biometrics = vault) { testScheduler.currentTime }
        repo.restore()
        assertEquals(SessionState.SignedOut(AuthError.Storage), repo.state.value)
        assertNull(store.saved)
        assertNull(snapshot.current)
    }

    @Test fun loginAndExpiry() = runTest {
        val snapshot = SessionSnapshot()
        val repo = AuthRepositoryImpl(Api(), Store(), snapshot, Json, backgroundScope) { testScheduler.currentTime }
        repo.login(LoginInput("ana@example.com", "exact"))
        assertTrue(repo.state.value is SessionState.Authenticated)
        advanceTimeBy(60001); runCurrent()
        assertTrue(repo.state.value is SessionState.SignedOut)
        assertNull(snapshot.current)
    }
    @Test fun restoresOnlyAfterMeAndRetainsSessionOnNetworkFailure() = runTest {
        val api = Api().apply { failure = AuthError.Offline }
        val store = Store().apply { saved = StoredSession("token", 60000) }
        val repo = AuthRepositoryImpl(api, store, SessionSnapshot(), Json, backgroundScope) { testScheduler.currentTime }
        repo.restore()
        assertEquals(SessionState.Recovery(AuthError.Offline), repo.state.value)
        assertNotNull(store.saved)
        api.failure = null
        repo.restore()
        assertTrue(repo.state.value is SessionState.Authenticated)
    }
    @Test fun protected401ClearsBut403DoesNot() = runTest {
        for (error in listOf(AuthError.Expired, AuthError.Forbidden)) {
            val store = Store().apply { saved = StoredSession("token", 60000) }
            val repo = AuthRepositoryImpl(Api().apply { failure = error }, store, SessionSnapshot(), Json, backgroundScope) { 0 }
            repo.restore()
            if (error == AuthError.Expired) assertNull(store.saved) else assertNotNull(store.saved)
        }
    }
    @Test fun logoutOfflineRejectsLateLogin() = runTest {
        val api = Api().apply { gate = CompletableDeferred() }
        val store = Store()
        val repo = AuthRepositoryImpl(api, store, SessionSnapshot(), Json, backgroundScope) { 0 }
        val login = launch { repo.login(LoginInput("a@example.com", "password")) }
        runCurrent()
        repo.logout()
        api.gate!!.complete(Unit); login.join()
        assertTrue(repo.state.value is SessionState.SignedOut)
        assertNull(store.saved)
    }
    @Test fun old401CannotClearNewSession() = runTest {
        val snapshot = SessionSnapshot()
        val repo = AuthRepositoryImpl(Api(), Store(), snapshot, Json, backgroundScope) { 0 }
        repo.login(LoginInput("a@example.com", "password"))
        val old = snapshot.current!!.generation
        repo.logout()
        repo.login(LoginInput("a@example.com", "password"))
        snapshot.unauthorized(old); runCurrent()
        assertTrue(repo.state.value is SessionState.Authenticated)
    }
    @Test fun storageFailureNeverGrantsAccess() = runTest {
        val store = Store().apply { failWrite = true }
        val repo = AuthRepositoryImpl(Api(), store, SessionSnapshot(), Json, backgroundScope) { 0 }
        try { repo.login(LoginInput("a@example.com", "password")); fail() } catch (e: AuthFailure) { assertEquals(AuthError.Storage, e.reason) }
        assertFalse(repo.state.value is SessionState.Authenticated)
        store.failClear = true
        repo.logout()
        assertEquals(SessionState.Recovery(AuthError.Storage), repo.state.value)
    }
    @Test fun adminBiometricsValidateOnlineAndForgettingClearsOnlyLocalAccess() = runTest {
        val api = Api().apply { response = response.copy(user = user.copy(role = "ADMIN")) }
        val store = Store()
        val original = AuthRepositoryImpl(api, store, SessionSnapshot(), Json, backgroundScope) { 0 }
        original.login(LoginInput("ana@example.com", "password"))
        assertEquals(Role.ADMIN, (original.state.value as SessionState.Authenticated).user.role)
        val snapshot = SessionSnapshot()
        var sportsUnlink = false
        val vault = Vault()
        val restored = AuthRepositoryImpl(api, store, snapshot, Json, backgroundScope,
            biometrics = vault, beforeExplicitExit = { sportsUnlink = true }) { 0 }
        restored.restore()
        val state = restored.state.value as SessionState.Authenticated
        assertEquals(Role.ADMIN, state.user.role)
        restored.enableBiometrics(state, Proof)
        restored.closeAccess()
        val remembered = restored.state.value as SessionState.Remembered
        assertNull(snapshot.current)
        restored.recoverBiometrically(remembered, Proof)
        assertEquals(Role.ADMIN, (restored.state.value as SessionState.Authenticated).user.role)
        restored.closeAccess()
        val forgotten = restored.state.value as SessionState.Remembered
        restored.logout()
        assertNull(vault.record)
        assertNull(store.marker)
        restored.recoverBiometrically(forgotten, Proof)
        assertTrue(restored.state.value is SessionState.SignedOut)
        assertNull(snapshot.current)
        assertNull(store.saved)
        assertFalse(sportsUnlink)
    }

    @Test fun revokedAdminBiometricsRequirePasswordAgain() = runTest {
        val api = Api().apply { response = response.copy(user = user.copy(role = "ADMIN")) }
        val vault = Vault()
        val repo = AuthRepositoryImpl(api, Store(), SessionSnapshot(), Json, backgroundScope, biometrics = vault) { 0 }
        repo.login(LoginInput("ana@example.com", "password"))
        repo.enableBiometrics(repo.state.value as SessionState.Authenticated, Proof)
        repo.closeAccess()
        api.failure = AuthError.Expired
        repo.recoverBiometrically(repo.state.value as SessionState.Remembered, Proof)
        assertEquals(SessionState.SignedOut(AuthError.Expired), repo.state.value)
        assertNull(vault.record)
    }

    @Test fun rejectsInvalidTokenOrRole() = runTest {
        val api = Api()
        val repo = AuthRepositoryImpl(api, Store(), SessionSnapshot(), Json, backgroundScope) { 0 }
        for (response in listOf(api.response.copy(access_token = ""), api.response.copy(user = user.copy(role = "UNKNOWN_ROLE")), api.response.copy(expires_in = 0))) {
            api.response = response
            try { repo.login(LoginInput("a@example.com", "password")); fail() } catch (e: AuthFailure) { assertEquals(AuthError.InvalidResponse, e.reason) }
        }
    }

    @Test fun expiredStoredSessionNeverCallsMe() = runTest {
        val store = Store().apply { saved = StoredSession("token", 1) }
        val repo = AuthRepositoryImpl(Api().apply { failure = AuthError.Unexpected }, store, SessionSnapshot(), Json, backgroundScope) { 2 }
        repo.restore()
        assertEquals(SessionState.SignedOut(AuthError.Expired), repo.state.value)
        assertNull(store.saved)
    }
    @Test fun readFailureIsClearedAndBlocked() = runTest {
        val store = object : SessionStore {
            override suspend fun read(): StoredSession? = error("damaged ciphertext")
            override suspend fun write(session: StoredSession) = Unit
            override suspend fun remember(recordId: String) = Unit
            override suspend fun clear() = Unit
        }
        val repo = AuthRepositoryImpl(Api(), store, SessionSnapshot(), Json, backgroundScope) { 0 }
        repo.restore()
        assertEquals(SessionState.SignedOut(AuthError.Storage), repo.state.value)
    }
    @Test fun cleanupFailureCannotBeRestored() = runTest {
        val store = Store().apply { failClear = true; saved = StoredSession("token", 60000) }
        val repo = AuthRepositoryImpl(Api(), store, SessionSnapshot(), Json, backgroundScope) { 0 }
        repo.logout()
        store.saved = StoredSession("residual", 60000)
        repo.restore()
        assertEquals(SessionState.Recovery(AuthError.Storage), repo.state.value)
    }
}

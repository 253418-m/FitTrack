package com.upchiapas.fittrack.features.auth.data

import com.upchiapas.fittrack.core.network.*
import com.upchiapas.fittrack.core.session.*
import com.upchiapas.fittrack.features.auth.domain.*
import kotlinx.coroutines.*
import com.upchiapas.fittrack.features.biometrics.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val store: SessionStore,
    private val snapshot: SessionSnapshot,
    private val json: Json,
    private val scope: CoroutineScope,
    private val clearPrivateCache: suspend () -> Unit = {},
    private val biometrics: BiometricRepository? = null,
    private val clearRememberedCache: suspend () -> Unit = {},
    private val beforeExplicitExit: suspend (TokenSnapshot) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis
) : AuthRepository, SessionRepository {
    private val mutex = Mutex()
    private var generation = 0L
    private var protectedGeneration: Long? = null
    private var cleanupRequired = false
    private var expiry: Job? = null
    private val mutable = MutableStateFlow<SessionState>(SessionState.Restoring)
    override val state: StateFlow<SessionState> = mutable.asStateFlow()
    init { snapshot.unauthorized = { id -> scope.launch { mutex.withLock { if (id == generation) clear(AuthError.Expired) } } } }

    private suspend fun clear(reason: AuthError? = null) {
        val owner = (mutable.value as? SessionState.Authenticated)?.user?.id
            ?: (mutable.value as? SessionState.Remembered)?.account?.accountId
        generation++
        protectedGeneration = null
        snapshot.current = null
        snapshot.validation = null
        expiry?.cancel()
        mutable.value = SessionState.SignedOut(reason)
        withContext(NonCancellable) {
            val steps = listOf<suspend () -> Unit>(
                { store.clear() },
                { biometrics?.forget() },
                { if (owner != null) biometrics?.forgetLegacy(owner) },
                { clearPrivateCache() }
            )
            cleanupRequired = steps.map { task -> runCatching { task() }.isFailure }.any { it }
            if (cleanupRequired) mutable.value = SessionState.Recovery(AuthError.Storage)
        }
    }

    override suspend fun logout() { mutex.withLock { unlinkBeforeExit(); clear() } }

    private suspend fun unlinkBeforeExit() {
        if ((mutable.value as? SessionState.Authenticated)?.user?.role == Role.ADMIN) return
        val active = snapshot.current ?: return
        if (active.expiresAt > now()) withContext(NonCancellable) {
            runCatching { beforeExplicitExit(active) }
        }
    }

    private fun schedule(at: Long, id: Long) {
        expiry?.cancel()
        expiry = scope.launch {
            delay((at - now()).coerceAtLeast(0))
            mutex.withLock { if (generation == id) clear(AuthError.Expired) }
        }
    }

    override suspend fun closeAccess() = mutex.withLock {
        val active = mutable.value as? SessionState.Authenticated ?: return@withLock
        unlinkBeforeExit()
        rememberOrClear(active)
    }

    private suspend fun rememberOrClear(active: SessionState.Authenticated) {
        val account = if (protectedGeneration == generation && active.expiresAt > now()) runCatching {
            val bio = checkNotNull(biometrics)
            check(bio.availability() == BiometricAvailability.Ready)
            checkNotNull(bio.remembered()).also {
                check(it.accountId == active.user.id && it.expiresAt == active.expiresAt)
                bio.checkKey(it)
            }
        }.getOrNull() else null
        if (account == null) {
            clear(if (active.expiresAt <= now()) AuthError.Expired else null)
            return
        }
        generation++
        snapshot.current = null
        snapshot.validation = null
        protectedGeneration = null
        mutable.value = SessionState.Restoring
        withContext(NonCancellable) {
            try {
                store.remember(account.recordId)
                clearRememberedCache()
                if (account.expiresAt <= now()) clear(AuthError.Expired)
                else {
                    mutable.value = SessionState.Remembered(account, generation)
                    schedule(account.expiresAt, generation)
                }
            } catch (_: Exception) { clear(AuthError.Storage) }
        }
    }

    override suspend fun enableBiometrics(session: SessionState.Authenticated, operation: BiometricOperation) {
        mutex.withLock {
            check(session.user.role != Role.ADMIN && mutable.value === session && protectedGeneration != generation && session.expiresAt > now())
            val active = checkNotNull(snapshot.current)
            check(active.generation == session.generation && active.ownerId == session.user.id)
            val bio = checkNotNull(biometrics)
            withContext(NonCancellable) {
                try {
                    store.write(StoredSession(active.token, active.expiresAt, session.user.id))
                    bio.forgetLegacy(session.user.id)
                    bio.seal(operation, session.user.id, active.token, active.expiresAt)
                    protectedGeneration = generation
                } catch (e: Exception) {
                    runCatching { bio.forget() }.onFailure { clear(AuthError.Storage) }
                    throw e
                }
            }
        }
    }

    override suspend fun disableBiometrics(session: SessionState.Authenticated) {
        mutex.withLock {
            check(mutable.value === session && protectedGeneration == generation && session.expiresAt > now())
            val active = checkNotNull(snapshot.current)
            check(active.generation == session.generation && active.ownerId == session.user.id)
            withContext(NonCancellable) {
                try {
                    checkNotNull(biometrics).forget()
                    protectedGeneration = null
                } catch (e: Exception) {
                    clear(AuthError.Storage)
                    throw e
                }
            }
        }
    }

    override suspend fun recoverBiometrically(session: SessionState.Remembered, operation: BiometricOperation) {
        val validation = mutex.withLock {
            if (mutable.value !== session || generation != session.generation || snapshot.validation != null) return
            if (session.account.expiresAt <= now()) { clear(AuthError.Expired); return }
            val recovered = checkNotNull(biometrics).open(operation)
            check(recovered.account == session.account && recovered.token.isNotBlank())
            SessionValidation(recovered.token, recovered.account.expiresAt).also { snapshot.validation = it }
        }
        try {
            val user = safeApi(json) { api.validateRemembered(validation).toDomain() }
            mutex.withLock {
                if (generation != session.generation || snapshot.validation !== validation) return
                if (session.account.expiresAt <= now()) clear(AuthError.Expired)
                else if (user.id != session.account.accountId || user.role == Role.ADMIN) clear(AuthError.InvalidResponse)
                else {
                    withContext(NonCancellable) {
                        try {
                            store.write(StoredSession(validation.token, validation.expiresAt, user.id))
                            if (validation.expiresAt <= now()) clear(AuthError.Expired)
                            else publishActive(user, validation, biometricEnabled = true)
                        } catch (_: Exception) { clear(AuthError.Storage) }
                    }
                }
            }
        } catch (e: AuthFailure) {
            mutex.withLock {
                if (generation == session.generation && snapshot.validation === validation) {
                    if (e.reason in setOf(AuthError.Expired, AuthError.InvalidResponse, AuthError.Forbidden)) clear(e.reason)
                    else mutable.value = session.copy(error = e.reason)
                }
            }
        } finally {
            withContext(NonCancellable) {
                mutex.withLock { if (snapshot.validation === validation) snapshot.validation = null }
            }
        }
    }

    override suspend fun restore() {
        val (saved, validation, biometricEnabled) = mutex.withLock {
            if (cleanupRequired) { clear(AuthError.Storage); return }
            when (val existing = mutable.value) {
                is SessionState.Authenticated -> {
                    if (existing.expiresAt <= now()) clear(AuthError.Expired)
                    return
                }
                is SessionState.Remembered -> {
                    if (existing.account.expiresAt <= now()) clear(AuthError.Expired)
                    return
                }
                else -> Unit
            }
            if (snapshot.validation != null) return

            val stored = try { store.read() } catch (e: CancellationException) { throw e
            } catch (_: Exception) { clear(AuthError.Storage); return }
            val record = try { biometrics?.remembered() } catch (_: Exception) { clear(AuthError.Storage); return }
            when (stored) {
                null -> { clear(if (record == null) null else AuthError.Storage); return }
                is StoredRemembered -> {
                    when {
                        record == null || record.recordId != stored.recordId -> clear(AuthError.Storage)
                        record.expiresAt <= now() -> clear(AuthError.Expired)
                        else -> {
                            generation++
                            try {
                                clearRememberedCache()
                                if (record.expiresAt <= now()) clear(AuthError.Expired)
                                else {
                                    mutable.value = SessionState.Remembered(record, generation)
                                    schedule(record.expiresAt, generation)
                                }
                            } catch (e: CancellationException) { throw e
                            } catch (_: Exception) { clear(AuthError.Storage) }
                        }
                    }
                    return
                }
                is StoredSession -> {
                    if (stored.expiresAt <= now()) { clear(AuthError.Expired); return }
                    if (record != null && (record.expiresAt != stored.expiresAt || record.accountId != stored.ownerId)) {
                        clear(AuthError.Storage)
                        return
                    }
                    generation++
                    mutable.value = SessionState.Restoring
                    val permit = SessionValidation(stored.token, stored.expiresAt)
                    snapshot.validation = permit
                    Triple(stored, permit, record != null)
                }
            }
        }

        try {
            val user = safeApi(json) { api.validateRemembered(validation).toDomain() }
            mutex.withLock {
                if (snapshot.validation !== validation) return
                when {
                    saved.expiresAt <= now() -> clear(AuthError.Expired)
                    saved.ownerId != null && saved.ownerId != user.id -> clear(AuthError.InvalidResponse)
                    biometricEnabled && user.role == Role.ADMIN -> clear(AuthError.InvalidResponse)
                    else -> publishActive(user, validation, biometricEnabled)
                }
            }
        } catch (e: AuthFailure) {
            mutex.withLock {
                if (snapshot.validation !== validation) return
                if (e.reason == AuthError.Expired || e.reason == AuthError.InvalidResponse) clear(e.reason)
                else mutable.value = SessionState.Recovery(e.reason)
            }
        } finally {
            withContext(NonCancellable) {
                mutex.withLock { if (snapshot.validation === validation) snapshot.validation = null }
            }
        }
    }

    private fun publishActive(user: User, validation: SessionValidation, biometricEnabled: Boolean) {
        generation++
        snapshot.validation = null
        snapshot.current = TokenSnapshot(validation.token, validation.expiresAt, generation, user.id)
        protectedGeneration = generation.takeIf { biometricEnabled }
        mutable.value = SessionState.Authenticated(user, validation.expiresAt, generation)
        schedule(validation.expiresAt, generation)
    }
    override suspend fun login(input: LoginInput) = authenticate { api.login(LoginDto(input.email, input.password)) }
    override suspend fun register(input: RegisterInput) = authenticate {
        api.register(RegisterDto(input.name, input.username, input.email, input.password, input.confirmation, input.invitationCode))
    }
    private suspend fun authenticate(call: suspend () -> SessionDto) {
        val id = mutex.withLock { generation }
        val started = now()
        val result = safeApi(json, login = true, block = call)
        val user = result.user.toDomain()
        if (result.access_token.isBlank() || result.access_token.any { it.isWhitespace() } || result.token_type != "bearer" || result.expires_in !in 1..Int.MAX_VALUE.toLong())
            throw AuthFailure(AuthError.InvalidResponse)
        val until = started + result.expires_in * 1000
        mutex.withLock {
            if (id != generation) throw CancellationException("Session changed")
            if (until <= now()) throw AuthFailure(AuthError.Expired)
            try {
                if (mutable.value is SessionState.Remembered) clearPrivateCache()
                biometrics?.forget()
                biometrics?.forgetLegacy(user.id)
                store.write(StoredSession(result.access_token, until, user.id))
            }
            catch (e: CancellationException) { withContext(NonCancellable) { clear(AuthError.Storage) }; throw e }
            catch (_: Exception) { clear(AuthError.Storage); throw AuthFailure(AuthError.Storage) }
            generation++
            snapshot.validation = null
            protectedGeneration = null
            snapshot.current = TokenSnapshot(result.access_token, until, generation, user.id)
            mutable.value = SessionState.Authenticated(user, until, generation = generation, interactive = true)
            schedule(until, generation)
        }
    }
}

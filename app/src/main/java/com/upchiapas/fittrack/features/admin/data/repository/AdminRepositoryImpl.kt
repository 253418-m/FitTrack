package com.upchiapas.fittrack.features.admin.data.repository

import com.upchiapas.fittrack.core.network.AuthorizedSession
import com.upchiapas.fittrack.core.network.SessionSnapshot
import com.upchiapas.fittrack.core.network.safeApi
import com.upchiapas.fittrack.features.admin.data.remote.*
import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.AuthFailure
import com.upchiapas.fittrack.features.auth.domain.Role
import com.upchiapas.fittrack.features.auth.domain.SessionRepository
import com.upchiapas.fittrack.features.auth.domain.SessionState
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

class AdminRepositoryImpl @Inject constructor(
    private val api: AdminApi, private val json: Json, private val snapshot: SessionSnapshot,
    private val sessions: SessionRepository
) : AdminRepository {
    private suspend fun <T> call(session: AdminSession, request: suspend (AuthorizedSession) -> T): T {
        val active = snapshot.current?.takeIf { it.ownerId == session.ownerId && it.generation == session.generation }
            ?: throw AuthFailure(AuthError.Expired)
        val state = sessions.state.value as? SessionState.Authenticated ?: throw AuthFailure(AuthError.Expired)
        if (state.user.id != session.ownerId || state.generation != session.generation || state.user.role != Role.ADMIN)
            throw AuthFailure(AuthError.Forbidden)
        return try {
            safeApi(json, httpFailure = { error, code ->
                when {
                    code == "IDEMPOTENCY_CONFLICT" -> AdminFailure(AdminError.IdempotencyConflict)
                    error.code() == 404 -> AdminFailure(AdminError.Missing)
                    error.code() == 429 -> AdminFailure(AdminError.RateLimited, error.response()?.headers()?.get("Retry-After")?.toLongOrNull())
                    error.code() == 409 && code !in setOf("EMAIL_CONFLICT", "GYM_CAPACITY_REACHED") ->
                        AdminFailure(AdminError.Conflict)
                    else -> null
                }
            }) { request(AuthorizedSession(active)) }
        } finally {
            if (snapshot.current != active) throw CancellationException("Administrative session changed")
        }
    }

    override suspend fun summary(session: AdminSession) = call(session) { api.summary(it).domain() }
    override suspend fun users(session: AdminSession, filter: UserFilter, offset: Int) = call(session) {
        api.users(it, filter.query.ifBlank { null }, filter.role?.name, filter.status?.name, 20, offset).domain()
    }
    override suspend fun detail(session: AdminSession, id: UUID) = call(session) { api.detail(it, id.toString()).detail() }
    override suspend fun register(session: AdminSession, input: Registration, key: UUID) = call(session) {
        api.register(it, key.toString(), RegistrationDto(input.name, input.email, requireNotNull(input.role).name)).domain()
    }
    override suspend fun resend(session: AdminSession, id: UUID, key: UUID) = call(session) {
        api.resend(it, id.toString(), key.toString()).domain()
    }
    override suspend fun deactivate(session: AdminSession, id: UUID, reason: String, key: UUID) = call(session) {
        api.deactivate(it, id.toString(), key.toString(), ReasonDto(reason)).domain()
    }
    override suspend fun reactivate(session: AdminSession, id: UUID, reason: String, key: UUID) = call(session) {
        api.reactivate(it, id.toString(), key.toString(), ReasonDto(reason)).domain()
    }
}

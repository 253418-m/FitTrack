package com.upchiapas.fittrack.features.admin.domain

import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.AuthFailure
import com.upchiapas.fittrack.features.auth.domain.AuthValidation
import java.util.UUID
import javax.inject.Inject

class GetAdminSummary @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession) = repository.summary(session)
}

class ListAdminUsers @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, filter: UserFilter, offset: Int) =
        repository.users(session, filter.copy(query = filter.query.trim()), offset)
}

class GetAdminUser @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, id: UUID) = repository.detail(session, id)
}

class RegisterAdminUser @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, input: Registration, key: UUID): AccountReceipt {
        if (AdminValidation.registration(input).isNotEmpty()) throw AuthFailure(AuthError.Validation)
        return repository.register(session, input.copy(name = input.name.trim(), email = AuthValidation.email(input.email)), key)
    }
}

class ResendAdminActivation @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, id: UUID, key: UUID) = repository.resend(session, id, key)
}

class DeactivateAdminUser @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt {
        if (!AdminValidation.validReason(reason)) throw AuthFailure(AuthError.Validation)
        return repository.deactivate(session, id, reason.trim(), key)
    }
}

class ReactivateAdminUser @Inject constructor(private val repository: AdminRepository) {
    suspend operator fun invoke(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt {
        if (!AdminValidation.validReason(reason)) throw AuthFailure(AuthError.Validation)
        return repository.reactivate(session, id, reason.trim(), key)
    }
}

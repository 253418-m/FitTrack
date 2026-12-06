package com.upchiapas.fittrack.features.admin.domain

import java.util.UUID

interface AdminRepository {
    suspend fun summary(session: AdminSession): AdminSummary
    suspend fun users(session: AdminSession, filter: UserFilter, offset: Int): UserPage
    suspend fun detail(session: AdminSession, id: UUID): UserDetail
    suspend fun register(session: AdminSession, input: Registration, key: UUID): AccountReceipt
    suspend fun resend(session: AdminSession, id: UUID, key: UUID): AccountReceipt
    suspend fun deactivate(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt
    suspend fun reactivate(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt
}

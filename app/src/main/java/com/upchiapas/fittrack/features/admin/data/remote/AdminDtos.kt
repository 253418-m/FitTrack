package com.upchiapas.fittrack.features.admin.data.remote

import com.upchiapas.fittrack.features.admin.domain.*
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class CapacityDto(
    val limit: Int, val occupied: Int, @SerialName("legacy_reserved") val legacyReserved: Int,
    @SerialName("operational_available") val operationalAvailable: Int,
    @SerialName("target_available") val targetAvailable: Int
) {
    internal fun domain(): Capacity {
        require(limit > 0 && listOf(occupied, legacyReserved, operationalAvailable, targetAvailable).all { it >= 0 })
        return Capacity(limit, occupied, legacyReserved, operationalAvailable, targetAvailable)
    }
}

@Serializable data class RecentDto(
    val id: String, val name: String, val role: String, @SerialName("account_status") val status: String
) {
    internal fun domain() = RecentUser(UUID.fromString(id), name, SportRole.valueOf(role), AccountStatus.valueOf(status))
}

@Serializable data class SummaryDto(
    @SerialName("registered_athletes") val athletes: Int, @SerialName("registered_trainers") val trainers: Int,
    val active: Int, @SerialName("pending_activation") val pending: Int, val inactive: Int,
    @SerialName("capacity_by_role") val capacity: Map<String, CapacityDto>,
    @SerialName("recent_users") val recent: List<RecentDto>
) {
    internal fun domain() = AdminSummary(
        athletes, trainers, active, pending, inactive,
        SportRole.entries.associateWith { role -> requireNotNull(capacity[role.name]).domain() },
        recent.map(RecentDto::domain)
    )
}

@Serializable data class MailDto(val status: String) {
    internal fun domain() = MailStatus.valueOf(status)
}

@Serializable data class UserDto(
    val id: String, val name: String, val email: String, val username: String?, val folio: String,
    val role: String, @SerialName("account_status") val status: String,
    @SerialName("last_email_attempt") val lastEmailAttempt: MailDto? = null
) {
    internal fun domain() = ManagedUser(RecentDto(id, name, role, status).domain(), email, username, folio)
    internal fun detail() = UserDetail(domain(), lastEmailAttempt?.domain())
}

@Serializable data class PageDto(val items: List<UserDto>, val total: Int) {
    internal fun domain() = UserPage(items.map(UserDto::domain), total)
}

@Serializable data class RegistrationDto(val name: String, val email: String, val role: String)
@Serializable data class ReasonDto(val reason: String)
@Serializable data class ReceiptDto(
    @SerialName("user_id") val userId: String, val folio: String, @SerialName("account_status") val status: String,
    @SerialName("email_attempt") val emailAttempt: MailDto?
) {
    internal fun domain() = AccountReceipt(UUID.fromString(userId), folio, AccountStatus.valueOf(status), emailAttempt?.domain())
}

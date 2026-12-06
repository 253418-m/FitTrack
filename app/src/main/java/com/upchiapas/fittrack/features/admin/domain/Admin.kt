package com.upchiapas.fittrack.features.admin.domain

import com.upchiapas.fittrack.features.auth.domain.AuthValidation
import java.util.UUID

enum class SportRole(val label: String) { ATHLETE("Atleta"), TRAINER("Entrenador") }
enum class AccountStatus(val label: String) {
    ACTIVE("Activa"), PENDING_ACTIVATION("Pendiente"), INACTIVE("Inactiva")
}
enum class MailStatus { PENDING, ACCEPTED, FAILED, UNKNOWN }

data class AdminSession(val ownerId: String, val generation: Long)
data class Capacity(val limit: Int, val occupied: Int, val legacyReserved: Int,
                    val operationalAvailable: Int, val targetAvailable: Int)
data class RecentUser(val id: UUID, val name: String, val role: SportRole, val status: AccountStatus)
data class AdminSummary(
    val athletes: Int, val trainers: Int, val active: Int, val pending: Int, val inactive: Int,
    val capacity: Map<SportRole, Capacity>, val recent: List<RecentUser>
)
data class ManagedUser(val account: RecentUser, val email: String, val username: String?, val folio: String)
data class UserDetail(val user: ManagedUser, val mail: MailStatus?)
data class UserPage(val items: List<ManagedUser>, val total: Int)
data class UserFilter(val query: String = "", val role: SportRole? = null, val status: AccountStatus? = null)
data class Registration(val name: String = "", val email: String = "", val role: SportRole? = null)
data class AccountReceipt(val userId: UUID, val folio: String, val status: AccountStatus, val mail: MailStatus?)
enum class AccountAction { Resend, Deactivate, Reactivate }
enum class AdminError { Missing, Conflict, IdempotencyConflict, RateLimited }
class AdminFailure(val error: AdminError, val retryAfter: Long? = null) : Exception(error.name)

object AdminValidation {
    fun registration(input: Registration): Map<String, String> = buildMap {
        if (!validText(input.name, 100)) put("name", "Introduce un nombre de 1 a 100 caracteres, sin caracteres de control.")
        if (!AuthValidation.validEmail(input.email)) put("email", "Introduce un correo electrónico válido.")
        if (input.role == null) put("role", "Selecciona un tipo de usuario.")
    }

    fun validReason(value: String) = validText(value, 500)

    private fun validText(value: String, max: Int): Boolean =
        value.trim().let { it.codePointCount(0, it.length) in 1..max } &&
            value.none { it.category in setOf(CharCategory.CONTROL, CharCategory.FORMAT) }
}

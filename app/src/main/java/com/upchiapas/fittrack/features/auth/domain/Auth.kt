package com.upchiapas.fittrack.features.auth.domain

import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class Role { ATHLETE, TRAINER, ADMIN }
data class User(val id: String, val name: String, val username: String, val email: String, val role: Role)
enum class AuthError { CapacityReached, InvalidCredentials, Expired, UsernameConflict, EmailConflict, Validation, Forbidden, RateLimited, Offline, Timeout, Unavailable, InvalidResponse, Storage, Unexpected }
class AuthFailure(val reason: AuthError) : Exception(reason.name)
data class LoginInput(val email: String = "", val password: String = "")
object AuthValidation {
    fun email(value: String) = value.trim().lowercase(Locale.ROOT)
    fun validEmail(value: String) = email(value).let { it.length <= 254 && Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(it) }
    fun valid(input: LoginInput) = validEmail(input.email) && input.password.length in 1..128

}
sealed interface SessionState {
    data object Restoring : SessionState
    data class SignedOut(val error: AuthError? = null) : SessionState
    data class Authenticated(val user: User, val expiresAt: Long, val generation: Long = 0, val interactive: Boolean = false) : SessionState
    data class Recovery(val error: AuthError) : SessionState
    data class Remembered(val account: com.upchiapas.fittrack.features.biometrics.domain.RememberedAccount,
                          val generation: Long, val error: AuthError? = null) : SessionState
}
interface SessionRepository {
    val state: StateFlow<SessionState>
    suspend fun restore()
    suspend fun logout()
    suspend fun closeAccess() = logout()
    suspend fun enableBiometrics(session: SessionState.Authenticated, operation: com.upchiapas.fittrack.features.biometrics.domain.BiometricOperation): Unit = error("Unavailable")
    suspend fun disableBiometrics(session: SessionState.Authenticated): Unit = error("Unavailable")
    suspend fun recoverBiometrically(session: SessionState.Remembered, operation: com.upchiapas.fittrack.features.biometrics.domain.BiometricOperation): Unit = error("Unavailable")
}
interface AuthRepository {
    suspend fun login(input: LoginInput)
}
class LoginUseCase(private val repository: AuthRepository) {
    suspend operator fun invoke(input: LoginInput) {
        if (!AuthValidation.valid(input)) throw AuthFailure(AuthError.Validation)
        repository.login(input.copy(email = AuthValidation.email(input.email)))
    }
}
class ObserveSession(private val repository: SessionRepository) { operator fun invoke() = repository.state }
class RestoreSession(private val repository: SessionRepository) { suspend operator fun invoke() = repository.restore() }
class CloseAccess(private val repository: SessionRepository) { suspend operator fun invoke() = repository.closeAccess() }
class Logout(private val repository: SessionRepository) { suspend operator fun invoke() = repository.logout() }

package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.auth.presentation.message
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AuthUseCasesTest {
    private class Fake : AuthRepository {
        var login: LoginInput? = null
        override suspend fun login(input: LoginInput) { login = input }
    }
    @Test fun normalizesEmailWithoutChangingPassword() = runTest {
        val fake = Fake()
        LoginUseCase(fake)(LoginInput(" Test@Example.COM ", "  exact  "))
        assertEquals(LoginInput("test@example.com", "  exact  "), fake.login)
    }
    @Test fun rejectsInvalidLoginInputs() {
        val valid = LoginInput("ana@example.com", "password")
        assertTrue(AuthValidation.valid(valid))
        assertFalse(AuthValidation.valid(valid.copy(email = "invalid")))
        assertFalse(AuthValidation.valid(valid.copy(password = "x".repeat(129))))
    }
    @Test fun userFacingAuthErrorsAvoidTechnicalDetails() {
        assertEquals("Correo o contraseña incorrectos.", AuthError.InvalidCredentials.message())
        assertEquals("Tu sesión ha terminado. Inicia sesión nuevamente.", AuthError.Expired.message())
        assertEquals("No pudimos conectarnos. Inténtalo de nuevo.", AuthError.Offline.message())
        assertEquals("Demasiados intentos. Espera un momento e inténtalo de nuevo.", AuthError.RateLimited.message())
        assertEquals("Algo salió mal. Inténtalo de nuevo.", AuthError.InvalidResponse.message())
    }
    @Test fun loginPasswordHasDifferentMinimum() {
        assertTrue(AuthValidation.valid(LoginInput("a@example.com", " ")))
        assertFalse(AuthValidation.valid(LoginInput("a@example.com", "")))
    }
    @Test fun invalidInputDoesNotCallRepository() = runTest {
        val fake = Fake()
        try { LoginUseCase(fake)(LoginInput()); fail() } catch (e: AuthFailure) { assertEquals(AuthError.Validation, e.reason) }
        assertNull(fake.login)
    }
}

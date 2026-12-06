package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.auth.domain.*
import com.upchiapas.fittrack.features.biometrics.domain.*
import com.upchiapas.fittrack.features.biometrics.presentation.BiometricViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.security.InvalidKeyException

@OptIn(ExperimentalCoroutinesApi::class)
class BiometricAccessTest {
    private object Operation : BiometricOperation

    private class Repository : BiometricRepository, SessionRepository {
        override val state = MutableStateFlow<SessionState>(SessionState.Restoring)
        var stored: RememberedAccount? = null
        var hardware = BiometricAvailability.Ready
        var invalidKey = false
        var seals = 0
        var recoveries = 0
        var cryptoOk = true
        override fun remembered() = stored
        override fun availability() = hardware
        override fun prepare(account: String, purpose: BiometricPurpose): BiometricOperation {
            if (invalidKey) throw InvalidKeyException()
            return Operation
        }
        override fun seal(operation: BiometricOperation, account: String, token: String, expiresAt: Long) {
            seals++
            check(cryptoOk)
            stored = RememberedAccount(account, expiresAt, "record")
        }
        override fun open(operation: BiometricOperation): RecoveredCredential {
            recoveries++
            check(cryptoOk)
            return RecoveredCredential(checkNotNull(stored), "test-token")
        }
        override fun checkKey(account: RememberedAccount) = Unit
        override fun forget() { stored = null }
        override suspend fun restore() = Unit
        override suspend fun logout() { forget(); state.value = SessionState.SignedOut() }
        override suspend fun enableBiometrics(session: SessionState.Authenticated, operation: BiometricOperation) {
            seal(operation, session.user.id, "test-token", session.expiresAt)
        }
        override suspend fun disableBiometrics(session: SessionState.Authenticated) = forget()
        override suspend fun recoverBiometrically(session: SessionState.Remembered, operation: BiometricOperation) {
            val credential = open(operation)
            state.value = active(credential.account.accountId, generation = session.generation + 1)
        }
    }

    private fun exercise(block: TestScope.(Repository, BiometricViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repo = Repository()
            val vm = BiometricViewModel(ObserveSession(repo), ManageBiometricSession(repo), BiometricAccess(repo))
            runCurrent()
            block(repo, vm)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun enrollmentRequiresProofAndCanBeDisabled() = exercise { repo, vm ->
        repo.state.value = active()
        runCurrent()
        assertFalse(vm.state.value.enabled)
        vm.request(BiometricPurpose.Enable)
        val cancelled = vm.state.value.request!!
        vm.cancelPrompt()
        vm.complete(cancelled)
        assertEquals(0, repo.seals)
        vm.request(BiometricPurpose.Enable)
        repo.cryptoOk = false
        vm.complete(vm.state.value.request!!)
        runCurrent()
        assertFalse(vm.state.value.enabled)
        repo.cryptoOk = true
        vm.request(BiometricPurpose.Enable)
        val verified = vm.state.value.request!!
        vm.complete(verified)
        vm.complete(verified)
        runCurrent()
        assertEquals(2, repo.seals)
        assertTrue(vm.state.value.enabled)
        vm.disable()
        runCurrent()
        assertNull(repo.stored)
        assertTrue(repo.state.value is SessionState.Authenticated)
    }

    @Test fun pauseOnlyCancelsPromptAndPreservesActiveAccessForBothRoles() = exercise { repo, vm ->
        for (role in listOf(Role.ATHLETE, Role.TRAINER)) {
            val session = active(role = role)
            repo.stored = RememberedAccount("a", session.expiresAt, "record")
            repo.state.value = session
            runCurrent()
            vm.cancelPrompt()
            vm.refreshAvailability()
            assertSame(session, repo.state.value)
            assertTrue(vm.state.value.enabled)
            vm.request(BiometricPurpose.Unlock)
            assertNull(vm.state.value.request)
        }
    }

    @Test fun adminCannotStartBiometricEnrollment() = exercise { repo, vm ->
        val admin = active(role = Role.ADMIN)
        repo.stored = RememberedAccount(admin.user.id, admin.expiresAt, "record")
        repo.state.value = admin
        runCurrent()
        assertFalse(vm.state.value.enabled)
        vm.request(BiometricPurpose.Enable)
        assertNull(vm.state.value.request)
        assertEquals(0, repo.seals)
    }

    @Test fun staleAndDuplicateCallbacksCannotRestoreAnotherSession() = exercise { repo, vm ->
        val account = RememberedAccount("a", Long.MAX_VALUE, "record")
        repo.stored = account
        repo.state.value = SessionState.Remembered(account, 1)
        runCurrent()
        vm.request(BiometricPurpose.Unlock)
        val old = vm.state.value.request!!
        repo.state.value = active("b", generation = 2)
        vm.complete(old)
        runCurrent()
        assertEquals(0, repo.recoveries)
        assertFalse(vm.state.value.enabled)
        repo.state.value = SessionState.Remembered(account, 3)
        runCurrent()
        vm.request(BiometricPurpose.Unlock)
        val current = vm.state.value.request!!
        vm.complete(current)
        vm.complete(current)
        runCurrent()
        assertEquals(1, repo.recoveries)
    }

    @Test fun unavailableHardwareAndInvalidKeyLeaveAccountRemembered() = exercise { repo, vm ->
        val account = RememberedAccount("a", Long.MAX_VALUE, "record")
        val remembered = SessionState.Remembered(account, 1)
        repo.state.value = remembered
        runCurrent()
        for (availability in BiometricAvailability.entries - BiometricAvailability.Ready) {
            repo.hardware = availability
            vm.request(BiometricPurpose.Unlock)
            assertEquals(availability, vm.state.value.availability)
            assertNull(vm.state.value.request)
        }
        repo.hardware = BiometricAvailability.Ready
        repo.invalidKey = true
        vm.request(BiometricPurpose.Unlock)
        assertEquals(BiometricFailure.InvalidKey, vm.state.value.failure)
        assertSame(remembered, repo.state.value)
    }

    @Test fun absentOrExpiredRecordCannotStartBiometricLogin() = exercise { repo, vm ->
        repo.state.value = SessionState.SignedOut()
        runCurrent()
        vm.request(BiometricPurpose.Unlock)
        assertNull(vm.state.value.request)
        repo.state.value = SessionState.Remembered(RememberedAccount("a", 1, "record"), 1)
        runCurrent()
        vm.request(BiometricPurpose.Unlock)
        assertNull(vm.state.value.request)
    }

    companion object {
        private fun active(id: String = "a", role: Role = Role.ATHLETE, generation: Long = 1) =
            SessionState.Authenticated(User(id, "Persona", "persona", "test@example.invalid", role),
                Long.MAX_VALUE, generation, interactive = true)
    }
}

@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.upchiapas.fittrack

import com.upchiapas.fittrack.features.admin.domain.*
import com.upchiapas.fittrack.features.admin.presentation.*
import com.upchiapas.fittrack.features.auth.domain.AuthError
import com.upchiapas.fittrack.features.auth.domain.AuthFailure
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class AdminWorkflowTest {
    private val session = AdminSession("admin-synthetic", 1)

    @After fun resetMainDispatcher() = Dispatchers.resetMain()

    @Test fun obsoleteSearchCannotReplaceCurrentResultsAndPaginationKeepsOrder() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        val obsolete = CompletableDeferred<Unit>()
        repo.query = { filter, offset ->
            if (filter.query == "old") withContext(NonCancellable) { obsolete.await() }
            UserPage(listOf(person(if (filter.query == "old") "old" else "current-$offset")), 2)
        }
        vm.filter(session, UserFilter("old"))
        advanceTimeBy(301)
        vm.filter(session, UserFilter("new", SportRole.TRAINER, AccountStatus.ACTIVE))
        advanceTimeBy(301)
        obsolete.complete(Unit)
        runCurrent()
        assertEquals("current-0", vm.users.value.items.single().account.name)
        vm.more(session)
        runCurrent()
        assertEquals(listOf("current-0", "current-1"), vm.users.value.items.map { it.account.name })
        assertEquals(2, vm.users.value.offset)
    }

    @Test fun dashboardReportsOfflineAndCanReloadFromTheServer() = runTest {
        val repo = SpyRepository().apply { summaryAvailable = false }
        val vm = viewModel(repo)
        vm.loadSummary(session)
        runCurrent()
        assertTrue(vm.summary.value.error.orEmpty().contains("No hay conexión"))
        assertNull(vm.summary.value.data)

        repo.summaryAvailable = true
        vm.loadSummary(session)
        runCurrent()
        assertNotNull(vm.summary.value.data)
        assertNull(vm.summary.value.error)
        assertFalse(vm.summary.value.loading)
    }

    @Test fun registrationRetriesSameLogicalRequestAndKeepsAccountSuccessWithFailedMail() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        vm.register(session)
        assertTrue(vm.registration.value.fields.containsKey("email"))
        vm.editRegistration(Registration(" Ana ", "ANA@example.com", SportRole.ATHLETE))
        vm.register(session)
        vm.register(session)
        runCurrent()
        assertEquals(1, repo.registrationKeys.size)
        assertTrue(vm.registration.value.error.orEmpty().contains("tardó"))
        vm.register(session)
        runCurrent()
        assertEquals(1, repo.registrationKeys.distinct().size)
        assertEquals(2, repo.registrationKeys.size)
        assertEquals("ana@example.com", repo.lastRegistration?.email)
        assertEquals(MailStatus.FAILED, vm.registration.value.receipt?.mail)
        assertEquals(AccountStatus.PENDING_ACTIVATION, vm.registration.value.receipt?.status)
    }

    @Test fun registrationPulsesOnceAfterConfirmedCreationForEachRole() = runTest {
        for (role in SportRole.entries) {
            val played = mutableListOf<String>()
            val haptics = object : com.upchiapas.fittrack.features.haptics.domain.Haptics {
                override val preference = kotlinx.coroutines.flow.MutableStateFlow(
                    com.upchiapas.fittrack.features.haptics.domain.VibrationPreference())
                override suspend fun setEnabled(owner: String, enabled: Boolean) = Unit
                override fun confirm(owner: String) { played.add(owner) }
            }
            val repo = SpyRepository().apply { registeredId = UUID.randomUUID() }
            val vm = viewModel(repo, com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic(haptics))
            vm.register(session)
            assertTrue(played.isEmpty())
            val data = Registration("Ana", "ana@example.com", role)
            vm.editRegistration(data)
            vm.register(session)
            runCurrent()
            assertTrue(played.isEmpty())
            vm.register(session)
            vm.register(session)
            runCurrent()
            assertEquals(listOf(session.ownerId), played)
            vm.editRegistration(data)
            vm.register(session)
            runCurrent()
            assertEquals(listOf(session.ownerId), played)
        }
    }

    @Test fun stateActionsValidateReasonAndDisplayBothReactivationOutcomes() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        val id = person("Ana").account.id
        repo.status = AccountStatus.INACTIVE
        vm.loadDetail(session, id)
        runCurrent()
        assertEquals(listOf(AccountAction.Reactivate), vm.detail.value.data?.user?.account?.status?.actions())
        vm.showAction(AccountAction.Reactivate)
        vm.confirmAction(session)
        assertEquals(0, repo.actionCalls)
        assertNotNull(vm.detail.value.dialog?.error)
        vm.reason(" Solicitud confirmada ")
        vm.confirmAction(session)
        runCurrent()
        assertEquals("Solicitud confirmada", repo.reason)
        assertEquals(AccountStatus.PENDING_ACTIVATION, vm.detail.value.data?.user?.account?.status)
        assertEquals(listOf(AccountAction.Resend, AccountAction.Deactivate), repo.status.actions())

        vm.showAction(AccountAction.Resend)
        vm.confirmAction(session)
        runCurrent()
        assertTrue(vm.detail.value.dialog?.error.orEmpty().contains("12 segundos"))
        vm.dismissAction()
        vm.showAction(AccountAction.Deactivate)
        vm.reason("Baja del usuario")
        vm.confirmAction(session)
        runCurrent()
        assertEquals(AccountStatus.INACTIVE, repo.status)

        repo.reactivatedStatus = AccountStatus.ACTIVE
        vm.showAction(AccountAction.Reactivate)
        vm.reason("Nueva revisión")
        vm.confirmAction(session)
        runCurrent()
        assertEquals(AccountStatus.ACTIVE, repo.status)
        assertEquals(listOf(AccountAction.Deactivate), repo.status.actions())
    }

    @Test fun summaryRefreshDeduplicatesAndRetainsLastResultOnOfflineError() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        vm.loadSummary(session)
        runCurrent()
        val cached = vm.summary.value.data
        val release = CompletableDeferred<Unit>()
        var calls = 0
        repo.readSummary = {
            calls++
            release.await()
            throw AuthFailure(AuthError.Offline)
        }
        vm.refreshSummary(session)
        vm.refreshSummary(session)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(vm.summary.value.refreshing)
        release.complete(Unit)
        runCurrent()
        assertFalse(vm.summary.value.refreshing)
        assertEquals(cached, vm.summary.value.data)
        assertNotNull(vm.summary.value.error)
        repo.readSummary = { cached!!.copy(active = 2) }
        vm.refreshSummary(session)
        runCurrent()
        assertEquals(2, vm.summary.value.data?.active)
        assertFalse(vm.summary.value.refreshing)
    }

    @Test fun userRefreshKeepsFiltersReplacesPagesAndRetainsDataOnError() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        val filter = UserFilter("Ana", SportRole.ATHLETE, AccountStatus.ACTIVE)
        repo.query = { _, offset -> UserPage(listOf(person("old-$offset")), 3) }
        vm.loadUsers(session, filter)
        runCurrent()
        vm.more(session)
        runCurrent()
        assertEquals(2, vm.users.value.offset)

        val requests = mutableListOf<Pair<UserFilter, Int>>()
        val release = CompletableDeferred<Unit>()
        repo.query = { selected, offset ->
            requests += selected to offset
            release.await()
            UserPage(listOf(person("fresh")), 2)
        }
        vm.refreshUsers(session)
        vm.refreshUsers(session)
        vm.more(session)
        runCurrent()
        assertEquals(listOf(filter to 0), requests)
        assertEquals(2, vm.users.value.items.size)
        assertTrue(vm.users.value.refreshing)
        release.complete(Unit)
        runCurrent()
        assertEquals(filter, vm.users.value.filter)
        assertEquals("fresh", vm.users.value.items.single().account.name)
        assertEquals(1, vm.users.value.offset)
        assertFalse(vm.users.value.refreshing)

        repo.query = { _, _ -> throw AuthFailure(AuthError.Offline) }
        vm.refreshUsers(session)
        runCurrent()
        assertEquals("fresh", vm.users.value.items.single().account.name)
        assertFalse(vm.users.value.refreshing)
        assertNotNull(vm.users.value.error)
    }

    @Test fun detailRefreshIsReadOnlyAndPreservesLastStateOnError() = runTest {
        val repo = SpyRepository()
        val vm = viewModel(repo)
        val id = person("Ana").account.id
        vm.loadDetail(session, id)
        runCurrent()
        val current = vm.detail.value.data!!
        val release = CompletableDeferred<Unit>()
        var calls = 0
        repo.readDetail = {
            calls++
            release.await()
            current.copy(user = current.user.copy(
                account = current.user.account.copy(status = AccountStatus.INACTIVE)
            ))
        }
        vm.refreshDetail(session, id)
        vm.refreshDetail(session, id)
        vm.showAction(AccountAction.Deactivate)
        vm.confirmAction(session)
        runCurrent()
        assertEquals(1, calls)
        assertTrue(vm.detail.value.refreshing)
        assertNull(vm.detail.value.dialog)
        release.complete(Unit)
        runCurrent()
        assertEquals(AccountStatus.INACTIVE, vm.detail.value.data?.user?.account?.status)
        assertFalse(vm.detail.value.refreshing)
        assertEquals(AccountStatus.ACTIVE, repo.status)
        assertEquals(0, repo.actionCalls)
        assertTrue(repo.registrationKeys.isEmpty())

        val cached = vm.detail.value.data
        repo.readDetail = { throw AuthFailure(AuthError.Offline) }
        vm.refreshDetail(session, id)
        runCurrent()
        assertEquals(cached, vm.detail.value.data)
        assertFalse(vm.detail.value.refreshing)
        assertNotNull(vm.detail.value.error)
    }

    private fun TestScope.viewModel(repo: SpyRepository, haptic: com.upchiapas.fittrack.features.haptics.domain.ConfirmHaptic? = null): AdminViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return AdminViewModel(GetAdminSummary(repo), ListAdminUsers(repo), GetAdminUser(repo),
            RegisterAdminUser(repo), ResendAdminActivation(repo), DeactivateAdminUser(repo), ReactivateAdminUser(repo), haptic)
    }

    private class SpyRepository : AdminRepository {
        var status = AccountStatus.ACTIVE
        var reactivatedStatus = AccountStatus.PENDING_ACTIVATION
        var actionCalls = 0
        var reason: String? = null
        val registrationKeys = mutableListOf<UUID>()
        var registeredId: UUID? = null
        var lastRegistration: Registration? = null
        var query: suspend (UserFilter, Int) -> UserPage = { _, _ -> UserPage(emptyList(), 0) }
        var summaryAvailable = true
        var readSummary: (suspend () -> AdminSummary)? = null
        var readDetail: (suspend () -> UserDetail)? = null
        override suspend fun summary(session: AdminSession): AdminSummary {
            readSummary?.let { return it() }
            if (!summaryAvailable) throw AuthFailure(AuthError.Offline)
            return AdminSummary(0, 0, 0, 0, 0, emptyMap(), emptyList())
        }
        override suspend fun users(session: AdminSession, filter: UserFilter, offset: Int) = query(filter, offset)
        override suspend fun detail(session: AdminSession, id: UUID): UserDetail {
            readDetail?.let { return it() }
            val user = person("Ana")
            return UserDetail(user.copy(account = user.account.copy(id = id, status = status)), null)
        }
        override suspend fun register(session: AdminSession, input: Registration, key: UUID): AccountReceipt {
            registrationKeys.add(key)
            lastRegistration = input
            if (registrationKeys.size == 1) throw AuthFailure(AuthError.Timeout)
            return AccountReceipt(registeredId ?: UUID.randomUUID(), "MEM-01", AccountStatus.PENDING_ACTIVATION, MailStatus.FAILED)
        }
        override suspend fun resend(session: AdminSession, id: UUID, key: UUID): AccountReceipt =
            throw AdminFailure(AdminError.RateLimited, 12)
        override suspend fun deactivate(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt {
            status = AccountStatus.INACTIVE
            return AccountReceipt(id, "MEM-01", status, null)
        }
        override suspend fun reactivate(session: AdminSession, id: UUID, reason: String, key: UUID): AccountReceipt {
            actionCalls++
            this.reason = reason
            status = reactivatedStatus
            return AccountReceipt(id, "MEM-01", status, null)
        }
    }

    companion object {
        private fun person(name: String): ManagedUser = ManagedUser(
            RecentUser(UUID.nameUUIDFromBytes(name.toByteArray()), name, SportRole.ATHLETE, AccountStatus.ACTIVE),
            "synthetic@example.com", "ana", "MEM-01"
        )
    }
}

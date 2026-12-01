package com.upchiapas.fittrack.features.biometrics.domain

import javax.inject.Inject

enum class BiometricAvailability { Ready, NoHardware, Unavailable, NotEnrolled, Unsupported, SecurityUpdate, Unknown }
enum class BiometricPurpose { Enable, Unlock }
enum class BiometricFailure { Cancelled, LockedOut, InvalidKey, Failed }

data class RememberedAccount(val accountId: String, val expiresAt: Long, val recordId: String)
class RecoveredCredential(val account: RememberedAccount, val token: String)
interface BiometricOperation

interface BiometricRepository {
    fun availability(): BiometricAvailability
    fun remembered(): RememberedAccount?
    fun prepare(account: String, purpose: BiometricPurpose): BiometricOperation
    fun seal(operation: BiometricOperation, account: String, token: String, expiresAt: Long)
    fun open(operation: BiometricOperation): RecoveredCredential
    fun checkKey(account: RememberedAccount)
    fun forget()
    fun legacyEnabled(account: String): Boolean = false
    fun forgetLegacy(account: String) = Unit
}

class BiometricAccess @Inject constructor(private val repository: BiometricRepository) {
    fun availability() = repository.availability()
    fun enabled(account: String, expiresAt: Long) = repository.remembered()?.let {
        it.accountId == account && it.expiresAt == expiresAt
    } == true
    fun prepare(account: String, purpose: BiometricPurpose) = repository.prepare(account, purpose)
}

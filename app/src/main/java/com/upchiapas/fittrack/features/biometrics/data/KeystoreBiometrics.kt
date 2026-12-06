package com.upchiapas.fittrack.features.biometrics.data

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.biometric.BiometricManager
import com.upchiapas.fittrack.features.biometrics.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject

internal class KeystoreOperation(
    val account: String,
    val purpose: BiometricPurpose,
    val cipher: Cipher,
    val stored: SealedRecord? = null
) : BiometricOperation

internal class SealedRecord(val account: RememberedAccount, val iv: ByteArray, val ciphertext: ByteArray)

internal class KeystoreBiometricRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : BiometricRepository {
    private val alias = "fittrack_remembered_session_v2"
    private val record = AtomicFile(File(context.noBackupFilesDir, alias))

    override fun availability() = when (BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
        BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Ready
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NoHardware
        BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.Unavailable
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NotEnrolled
        BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricAvailability.Unsupported
        BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricAvailability.SecurityUpdate
        else -> BiometricAvailability.Unknown
    }


    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun key(): SecretKey = keyStore().getKey(alias, null) as? SecretKey
        ?: throw java.security.InvalidKeyException()

    private fun legacyAlias(account: String) = "fittrack_biometric_v1_" +
        MessageDigest.getInstance("SHA-256").digest(account.encodeToByteArray()).joinToString("") { "%02x".format(it) }
    private fun legacyRecord(account: String) = AtomicFile(File(context.noBackupFilesDir, legacyAlias(account)))
    override fun legacyEnabled(account: String) = legacyRecord(account).baseFile.exists()
    override fun forgetLegacy(account: String) {
        keyStore().deleteEntry(legacyAlias(account))
        val old = legacyRecord(account)
        old.delete()
        check(!old.baseFile.exists())
    }

    private fun read(): SealedRecord? {
        if (!record.baseFile.exists()) return null
        check(record.baseFile.length() in 32..65536)
        return DataInputStream(ByteArrayInputStream(record.readFully())).use { data ->
            check(data.readUnsignedByte() == 2)
            val account = RememberedAccount(data.readUTF(), data.readLong(), data.readUTF())
            check(account.accountId.isNotBlank() && account.expiresAt > 0)
            UUID.fromString(account.recordId)
            val iv = ByteArray(12).also(data::readFully)
            val ciphertext = data.readBytes()
            check(ciphertext.size > 16)
            SealedRecord(account, iv, ciphertext)
        }
    }

    override fun remembered() = read()?.account

    @Suppress("DEPRECATION")
    private fun newKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= 30) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            spec.setUserAuthenticationValidityDurationSeconds(-1)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(spec.build())
            generateKey()
        }
    }

    override fun prepare(account: String, purpose: BiometricPurpose): BiometricOperation {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val stored = when (purpose) {
            BiometricPurpose.Enable -> {
                check(!record.baseFile.exists())
                cipher.init(Cipher.ENCRYPT_MODE, newKey())
                null
            }
            BiometricPurpose.Unlock -> {
                val sealed = checkNotNull(read())
                check(sealed.account.accountId == account)
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed.iv))
                sealed
            }
        }
        return KeystoreOperation(account, purpose, cipher, stored)
    }

    private fun metadata(account: RememberedAccount): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.writeByte(2)
            it.writeUTF(account.accountId)
            it.writeLong(account.expiresAt)
            it.writeUTF(account.recordId)
        }
        return bytes.toByteArray()
    }

    override fun seal(operation: BiometricOperation, account: String, token: String, expiresAt: Long) {
        val request = operation as KeystoreOperation
        check(request.account == account && request.purpose == BiometricPurpose.Enable && !record.baseFile.exists())
        val header = metadata(RememberedAccount(account, expiresAt, UUID.randomUUID().toString()))
        request.cipher.updateAAD(header)
        val plain = token.encodeToByteArray()
        val ciphertext = try { request.cipher.doFinal(plain) } finally { plain.fill(0) }
        val iv = request.cipher.iv
        check(iv.size == 12)
        val bytes = header + iv + ciphertext
        val out = record.startWrite()
        try {
            out.write(bytes)
            record.finishWrite(out)
        } catch (e: Exception) {
            record.failWrite(out)
            throw e
        }
        check(MessageDigest.isEqual(bytes, record.readFully()))
    }

    override fun open(operation: BiometricOperation): RecoveredCredential {
        val request = operation as KeystoreOperation
        check(request.purpose == BiometricPurpose.Unlock)
        val stored = checkNotNull(request.stored)
        check(remembered() == stored.account)
        request.cipher.updateAAD(metadata(stored.account))
        val plain = request.cipher.doFinal(stored.ciphertext)
        return try { RecoveredCredential(stored.account, plain.decodeToString()) } finally { plain.fill(0) }
    }

    override fun checkKey(account: RememberedAccount) {
        // Initializing the operation detects invalidated enrollment without decrypting anything.
        check(remembered() == account)
        prepare(account.accountId, BiometricPurpose.Unlock)
    }

    override fun forget() {
        keyStore().deleteEntry(alias)
        record.delete()
        check(!record.baseFile.exists())
    }
}

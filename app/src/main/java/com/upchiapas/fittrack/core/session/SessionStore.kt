package com.upchiapas.fittrack.core.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.sessionDataStore by preferencesDataStore("protected_session")
interface SessionStore {
    suspend fun read(): StoredAccess?
    suspend fun write(session: StoredSession)
    suspend fun remember(recordId: String)
    suspend fun clear()
}
sealed interface StoredAccess
data class StoredSession(val token: String, val expiresAt: Long, val ownerId: String? = null) : StoredAccess
data class StoredRemembered(val recordId: String) : StoredAccess
class SessionCipher {
    private val alias = "fittrack_session_v1"
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    fun encrypt(value: String): String = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.ENCRYPT_MODE, key())
        Base64.encodeToString(iv + doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }
    fun decrypt(value: String): String = Cipher.getInstance("AES/GCM/NoPadding").run {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        require(bytes.size > 28)
        init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        doFinal(bytes.copyOfRange(12, bytes.size)).toString(Charsets.UTF_8)
    }
    fun invalidate() { KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) } }
}
class ProtectedSessionStore(context: Context, private val cipher: SessionCipher) : SessionStore {
    private val store = context.sessionDataStore
    private val value = stringPreferencesKey("encrypted")
    private val remembered = stringPreferencesKey("remembered_record")

    override suspend fun read(): StoredAccess? = withContext(Dispatchers.IO) {
        val preferences = store.data.first()
        val active = preferences[value]
        val recordId = preferences[remembered]
        check(active == null || recordId == null)
        when {
            recordId != null -> StoredRemembered(recordId)
            active != null -> {
                val parts = cipher.decrypt(active).split('\n')
                check(parts.size in 2..3 && parts[1].isNotBlank())
                StoredSession(parts[1], parts[0].toLong(), parts.getOrNull(2))
            }
            else -> null
        }
    }

    override suspend fun write(session: StoredSession): Unit = withContext(Dispatchers.IO) {
        val credential = listOfNotNull(session.expiresAt.toString(), session.token, session.ownerId).joinToString("\n")
        val encrypted = cipher.encrypt(credential)
        store.edit {
            it.remove(remembered)
            it[value] = encrypted
        }
        Unit
    }

    override suspend fun remember(recordId: String): Unit = withContext(Dispatchers.IO) {
        // An interruption after key deletion cannot restore the old active ciphertext.
        cipher.invalidate()
        store.edit {
            it.remove(value)
            it[remembered] = recordId
        }
        Unit
    }
    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        // Key deletion first makes any residual ciphertext unusable if DataStore deletion fails.
        cipher.invalidate()
        store.edit { it.clear() }
        Unit
    }
}

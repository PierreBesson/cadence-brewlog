package com.brewledger.app.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
enum class SyncStatus {
    DISABLED,
    IDLE,
    SYNCING,
    OFFLINE_QUEUED,
    REAUTH_REQUIRED,
    SPREADSHEET_MISSING,
    ERROR
}

@Serializable
data class SyncConfigState(
    val isAutoSyncEnabled: Boolean = false,
    val accountEmail: String? = null,
    val spreadsheetId: String? = null,
    val spreadsheetUrl: String? = null,
    val spreadsheetTitle: String? = null,
    val lastSyncedAtMillis: Long? = null,
    val lastSyncSummary: String? = null,
    val syncStatus: SyncStatus = SyncStatus.DISABLED,
    val lastErrorMessage: String? = null,
    val lastStateHashes: Map<String, String> = emptyMap()
)

interface SyncConfigStore {
    val state: StateFlow<SyncConfigState>
    fun update(transform: (SyncConfigState) -> SyncConfigState)
    fun clearConnection()
}

/**
 * Stores Google Sheets sync configuration encrypted at rest with an Android Keystore
 * AES-256-GCM key. The backing preferences file is excluded from Android Auto Backup
 * and device transfer via backup_rules.xml / data_extraction_rules.xml.
 */
class SecureSyncPreferences(context: Context) : SyncConfigStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(loadState())
    override val state: StateFlow<SyncConfigState> = _state.asStateFlow()

    override fun update(transform: (SyncConfigState) -> SyncConfigState) {
        synchronized(this) {
            val next = transform(_state.value)
            _state.value = next
            saveState(next)
        }
    }

    override fun clearConnection() {
        update {
            SyncConfigState(
                isAutoSyncEnabled = false,
                syncStatus = SyncStatus.DISABLED
            )
        }
    }

    private fun loadState(): SyncConfigState {
        val encoded = prefs.getString(KEY_ENCRYPTED_PAYLOAD, null) ?: return SyncConfigState()
        return try {
            val decrypted = decrypt(encoded)
            json.decodeFromString<SyncConfigState>(decrypted)
        } catch (_: Exception) {
            // If keystore entry was invalidated (e.g. lock screen reset), fail closed.
            prefs.edit().remove(KEY_ENCRYPTED_PAYLOAD).apply()
            SyncConfigState()
        }
    }

    private fun saveState(config: SyncConfigState) {
        val plaintext = json.encodeToString(config)
        val encrypted = encrypt(plaintext)
        prefs.edit().putString(KEY_ENCRYPTED_PAYLOAD, encrypted).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivSize = combined[0].toInt() and 0xFF
        val iv = combined.copyOfRange(1, 1 + ivSize)
        val ciphertext = combined.copyOfRange(1 + ivSize, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    companion object {
        const val PREFS_FILE = "brew_ledger_sync_secure"
        private const val KEY_ENCRYPTED_PAYLOAD = "sync_config_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "brew_ledger_sync_aes_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

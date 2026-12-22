package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.model.SavedCredential
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local encrypted password manager backed by Android Keystore AES-256-GCM.
 * Passwords are never stored or logged in plaintext on disk.
 */
class PasswordVault(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)

    private val _credentials = MutableStateFlow<List<SavedCredential>>(emptyList())
    val credentials: StateFlow<List<SavedCredential>> = _credentials.asStateFlow()

    private val _neverSaveHosts = MutableStateFlow<Set<String>>(emptySet())
    val neverSaveHosts: StateFlow<Set<String>> = _neverSaveHosts.asStateFlow()

    init {
        _neverSaveHosts.value = prefs.getStringSet(KEY_NEVER_SAVE, emptySet())?.toSet() ?: emptySet()
        _credentials.value = loadAllDecrypted()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$ivB64:$dataB64"
    }

    private fun decrypt(payload: String): String? {
        return try {
            val parts = payload.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadAllDecrypted(): List<SavedCredential> {
        val encryptedBlob = prefs.getString(KEY_VAULT_DATA, null) ?: return emptyList()
        val jsonText = decrypt(encryptedBlob) ?: return emptyList()
        return try {
            val arr = JSONArray(jsonText)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        SavedCredential(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            host = obj.optString("host"),
                            username = obj.optString("username"),
                            password = obj.optString("password"),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persist(list: List<SavedCredential>) {
        val arr = JSONArray()
        list.forEach { cred ->
            arr.put(
                JSONObject().apply {
                    put("id", cred.id)
                    put("host", cred.host)
                    put("username", cred.username)
                    put("password", cred.password)
                    put("updatedAt", cred.updatedAt)
                }
            )
        }
        val encrypted = encrypt(arr.toString())
        prefs.edit().putString(KEY_VAULT_DATA, encrypted).apply()
        _credentials.value = list.sortedByDescending { it.updatedAt }
    }

    fun saveCredential(host: String, username: String, password: String) {
        val normalizedHost = normalizeHost(host)
        if (normalizedHost.isBlank() || password.isBlank()) return

        val current = _credentials.value.toMutableList()
        val existingIndex = current.indexOfFirst {
            it.host.equals(normalizedHost, ignoreCase = true) &&
                it.username.equals(username.trim(), ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        if (existingIndex >= 0) {
            val old = current[existingIndex]
            current[existingIndex] = old.copy(
                password = password,
                updatedAt = now
            )
        } else {
            current.add(
                SavedCredential(
                    id = UUID.randomUUID().toString(),
                    host = normalizedHost,
                    username = username.trim(),
                    password = password,
                    updatedAt = now
                )
            )
        }
        // If user explicitly saves a credential for a site, remove it from never-save list
        if (_neverSaveHosts.value.contains(normalizedHost)) {
            removeNeverSaveHost(normalizedHost)
        }
        persist(current)
    }

    fun deleteCredential(id: String) {
        persist(_credentials.value.filterNot { it.id == id })
    }

    fun clearAllCredentials() {
        prefs.edit().remove(KEY_VAULT_DATA).apply()
        _credentials.value = emptyList()
    }

    fun findCredentialsForHost(host: String): List<SavedCredential> {
        val normalized = normalizeHost(host)
        if (normalized.isBlank()) return emptyList()
        return _credentials.value.filter {
            it.host.equals(normalized, ignoreCase = true) ||
                normalized.endsWith(".${it.host}", ignoreCase = true)
        }
    }

    fun hasExactCredential(host: String, username: String, password: String): Boolean {
        val normalized = normalizeHost(host)
        return _credentials.value.any {
            it.host.equals(normalized, ignoreCase = true) &&
                it.username.equals(username.trim(), ignoreCase = true) &&
                it.password == password
        }
    }

    fun hasDifferentPasswordForAccount(host: String, username: String, password: String): Boolean {
        val normalized = normalizeHost(host)
        return _credentials.value.any {
            it.host.equals(normalized, ignoreCase = true) &&
                it.username.equals(username.trim(), ignoreCase = true) &&
                it.password != password
        }
    }

    fun addNeverSaveHost(host: String) {
        val normalized = normalizeHost(host)
        if (normalized.isBlank()) return
        val updated = _neverSaveHosts.value + normalized
        prefs.edit().putStringSet(KEY_NEVER_SAVE, updated).apply()
        _neverSaveHosts.value = updated
    }

    fun removeNeverSaveHost(host: String) {
        val normalized = normalizeHost(host)
        val updated = _neverSaveHosts.value - normalized
        prefs.edit().putStringSet(KEY_NEVER_SAVE, updated).apply()
        _neverSaveHosts.value = updated
    }

    fun isNeverSaveHost(host: String): Boolean {
        val normalized = normalizeHost(host)
        return _neverSaveHosts.value.any { it.equals(normalized, ignoreCase = true) }
    }

    private fun normalizeHost(raw: String): String =
        raw.trim().lowercase().removePrefix("www.")

    companion object {
        private const val VAULT_PREFS = "aurora_password_vault"
        private const val KEY_VAULT_DATA = "encrypted_credentials"
        private const val KEY_NEVER_SAVE = "never_save_hosts"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "aurora_browser_vault_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

package com.zhelearn.csustplanet.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
internal class AccountCredentials(val username: String, val password: String)

@Serializable
internal data class SavedCookie(val origin: String, val setCookie: String) {
    override fun toString(): String = "SavedCookie([redacted])"
}

@Serializable
internal class SavedSession(
    val credentials: AccountCredentials?,
    val cookies: List<SavedCookie>,
    val campusCardToken: String? = null,
)

internal interface SessionStore {
    suspend fun read(): SavedSession?
    suspend fun write(session: SavedSession)
    suspend fun clear()
}

internal class SessionStorageException : Exception()

internal class EncryptedSessionStore(
    context: Context,
    private val fileName: String = "sso_session.preferences_pb",
    private val keyAlias: String = "csustplanet.sso.session",
) : SessionStore {
    private val directory = context.applicationContext.noBackupFilesDir
    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(directory, fileName) },
    )

    override suspend fun read(): SavedSession? = access {
        val encrypted = dataStore.data.first()[sessionKey] ?: return@access null
        val plaintext = decrypt(encrypted)
        try {
            Json.decodeFromString<SavedSession>(plaintext.decodeToString())
        } finally {
            plaintext.fill(0)
        }
    }

    override suspend fun write(session: SavedSession) = access {
        val plaintext = Json.encodeToString(session).encodeToByteArray()
        try {
            dataStore.edit { preferences ->
                val cipher = Cipher.getInstance(transformation)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
                preferences[sessionKey] = byteArrayOf(formatVersion) + cipher.iv + cipher.doFinal(plaintext)
            }
        } finally {
            plaintext.fill(0)
        }
        Unit
    }

    override suspend fun clear() = access {
        dataStore.edit { it.remove(sessionKey) }
        Unit
    }

    private fun decrypt(encrypted: ByteArray): ByteArray {
        val ciphertextOffset = 1 + ivSize
        if (encrypted.size < ciphertextOffset + tagSizeBits / 8 || encrypted[0] != formatVersion) {
            throw SessionStorageException()
        }
        val key = loadKeyStore().getKey(keyAlias, null) as? SecretKey ?: throw SessionStorageException()
        val parameters = GCMParameterSpec(tagSizeBits, encrypted, 1, ivSize)
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.DECRYPT_MODE, key, parameters)
        return cipher.doFinal(encrypted, ciphertextOffset, encrypted.size - ciphertextOffset)
    }

    private fun getOrCreateKey(): SecretKey {
        val existing = loadKeyStore().getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, keyStoreProvider).run {
            init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private fun loadKeyStore(): KeyStore = KeyStore.getInstance(keyStoreProvider).apply { load(null) }

    private suspend fun <T> access(block: suspend () -> T): T {
        try {
            return block()
        } catch (_: IOException) {
            throw SessionStorageException()
        } catch (_: GeneralSecurityException) {
            throw SessionStorageException()
        } catch (_: SerializationException) {
            throw SessionStorageException()
        } catch (_: ProviderException) {
            throw SessionStorageException()
        }
    }

    private companion object {
        val sessionKey = byteArrayPreferencesKey("encrypted_session")
        const val keyStoreProvider = "AndroidKeyStore"
        const val transformation = "AES/GCM/NoPadding"
        const val formatVersion: Byte = 1
        const val ivSize = 12
        const val tagSizeBits = 128
    }
}

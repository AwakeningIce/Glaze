package com.snuff.glaze.sync

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 云同步加密与口令工具：
 * - 本机敏感凭证通过 Android Keystore（AES/GCM/NoPadding）加密落盘；
 * - 账号密码使用 PBKDF2WithHmacSHA256 加盐哈希校验；
 * - 跨设备登录口令使用用户账号密码派生的 AES-256-GCM 密钥封装。
 */
object SyncCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "glaze_sync_ks_v1"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val PBKDF2_ALG = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 12_000
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val SALT_LEN = 16
    const val TRANSFER_PREFIX = "GLAZE-AUTH-V1:"

    private val random = SecureRandom()

    private fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    /** 使用 Android Keystore 加密本机敏感字段（失败时安全返回空串）。 */
    fun encryptLocal(plain: String): String {
        if (plain.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault("")
    }

    /** 解密 Android Keystore 加密的本机敏感字段（失败时安全返回空串）。 */
    fun decryptLocal(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LEN) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LEN)
            val encrypted = combined.copyOfRange(GCM_IV_LEN, combined.size)
            val cipher = Cipher.getInstance(AES_GCM)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }

    /** 生成加盐 PBKDF2 密码哈希，返回 `saltBase64 to hashBase64`。 */
    fun hashPassword(password: String, saltBase64: String? = null): Pair<String, String> {
        val salt = if (saltBase64.isNullOrBlank()) {
            ByteArray(SALT_LEN).also { random.nextBytes(it) }
        } else {
            Base64.decode(saltBase64, Base64.NO_WRAP)
        }
        val hashBytes = deriveKeyBytes(password, salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP) to
            Base64.encodeToString(hashBytes, Base64.NO_WRAP)
    }

    /** 恒定时间校验密码哈希。 */
    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return runCatching {
            val (_, actualHash) = hashPassword(password, saltBase64)
            MessageDigest.isEqual(
                Base64.decode(actualHash, Base64.NO_WRAP),
                Base64.decode(expectedHashBase64, Base64.NO_WRAP),
            )
        }.getOrDefault(false)
    }

    /** 使用账号密码加密生成跨设备登录口令串 `GLAZE-AUTH-V1:...`。 */
    fun encodeTransferCode(payloadJson: String, password: String): String {
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val key = SecretKeySpec(deriveKeyBytes(password, salt), "AES")
        val cipher = Cipher.getInstance(AES_GCM)
        val iv = ByteArray(GCM_IV_LEN).also { random.nextBytes(it) }
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(payloadJson.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(salt.size + iv.size + encrypted.size)
        System.arraycopy(salt, 0, combined, 0, salt.size)
        System.arraycopy(iv, 0, combined, salt.size, iv.size)
        System.arraycopy(encrypted, 0, combined, salt.size + iv.size, encrypted.size)

        val body = Base64.encodeToString(
            combined,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return TRANSFER_PREFIX + body
    }

    /** 使用账号密码解密跨设备登录口令串。 */
    fun decodeTransferCode(code: String, password: String): String {
        val trimmed = code.trim().replace("\n", "").replace("\r", "").replace(" ", "")
        require(trimmed.startsWith(TRANSFER_PREFIX)) { "口令格式不正确，请确认以 $TRANSFER_PREFIX 开头" }
        val body = trimmed.removePrefix(TRANSFER_PREFIX)
        val combined = runCatching {
            Base64.decode(body, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrElse {
            throw IllegalArgumentException("口令内容损坏，无法解码")
        }
        require(combined.size > SALT_LEN + GCM_IV_LEN + 16) { "口令长度无效" }
        val salt = combined.copyOfRange(0, SALT_LEN)
        val iv = combined.copyOfRange(SALT_LEN, SALT_LEN + GCM_IV_LEN)
        val encrypted = combined.copyOfRange(SALT_LEN + GCM_IV_LEN, combined.size)

        val key = SecretKeySpec(deriveKeyBytes(password, salt), "AES")
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val plain = runCatching {
            cipher.doFinal(encrypted)
        }.getOrElse {
            throw IllegalArgumentException("口令解密失败，请检查账号密码是否正确")
        }
        return String(plain, Charsets.UTF_8)
    }

    private fun deriveKeyBytes(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        return SecretKeyFactory.getInstance(PBKDF2_ALG).generateSecret(spec).encoded
    }
}

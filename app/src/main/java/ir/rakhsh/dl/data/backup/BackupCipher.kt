package ir.rakhsh.dl.data.backup

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-based encryption for the backup file.
 *
 * The backup lists every link the user downloaded, so leaving it in clear text means anyone
 * who reads the file — or the WebDAV server it sat on — learns all of it. AES-GCM with a key
 * derived from the password fixes that, and the random salt and IV mean the same password
 * never produces the same ciphertext twice.
 */
object BackupCipher {

    private const val MAGIC = "RAKHSH-ENC1"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12

    /** True when the file was written with a password and needs one to open. */
    fun isEncrypted(text: String): Boolean = text.trimStart().startsWith(MAGIC)

    fun encrypt(plain: String, password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = derive(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        return listOf(
            MAGIC,
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(encrypted),
        ).joinToString("\n")
    }

    /** @throws IllegalArgumentException when the password is wrong or the file is damaged. */
    fun decrypt(text: String, password: String): String {
        val lines = text.trim().lines().filter { it.isNotBlank() }
        require(lines.size >= 4 && lines[0].trim() == MAGIC) { "Not an encrypted backup" }
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(lines[1].trim())
        val iv = decoder.decode(lines[2].trim())
        val body = decoder.decode(lines[3].trim())

        val key = derive(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return runCatching { String(cipher.doFinal(body), Charsets.UTF_8) }
            .getOrElse { throw IllegalArgumentException("Wrong password", it) }
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

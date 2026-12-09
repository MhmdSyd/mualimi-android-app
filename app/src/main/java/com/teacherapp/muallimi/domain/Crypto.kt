package com.teacherapp.muallimi.domain

import org.json.JSONObject
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/* Password hashing + backup encryption. Byte-for-byte compatible with the JS app (WebCrypto PBKDF2-SHA256 / AES-256-GCM). */
object Crypto {
    const val PBKDF2_ITER = 310000
    private val rnd = SecureRandom()

    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
    fun hex(b: ByteArray) = b.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    fun randBytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }
    fun randHex(n: Int) = hex(randBytes(n))

    /** PBKDF2-HMAC-SHA256, 32-byte key (one block). */
    fun pbkdf2(password: ByteArray, salt: ByteArray, iter: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(if (password.isEmpty()) ByteArray(1) else password, "HmacSHA256"))
        // an empty password cannot be an HMAC key in some providers; PBKDF2 treats it as an empty key (== zero padded), a single 0 byte is equivalent
        var u = mac.doFinal(salt + byteArrayOf(0, 0, 0, 1))
        val t = u.copyOf()
        for (i in 1 until iter) {
            u = mac.doFinal(u)
            for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
        return t
    }

    fun hashPw(pw: String, saltHex: String): String = hex(pbkdf2(pw.toByteArray(Charsets.UTF_8), unhex(saltHex), 100000))

    /** Backup key derived from the backup password (NFKC-normalised, like the JS version). */
    fun deriveRaw(password: String, salt: ByteArray, iter: Int): ByteArray =
        pbkdf2(Normalizer.normalize(password, Normalizer.Form.NFKC).toByteArray(Charsets.UTF_8), salt, iter)

    fun newKey(password: String): KeyRec {
        val salt = randBytes(16)
        return KeyRec(b64(salt), PBKDF2_ITER, b64(deriveRaw(password, salt, PBKDF2_ITER)))
    }

    fun encryptWith(rec: KeyRec, text: String): String {
        val iv = randBytes(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(unb64(rec.key), "AES"), GCMParameterSpec(128, iv))
        val ct = c.doFinal(text.toByteArray(Charsets.UTF_8))
        return JSONObject().put("app", "muallimi").put("v", 2).put("enc", "AES-256-GCM").put("kdf", "PBKDF2-SHA256")
            .put("iter", rec.iter).put("salt", rec.salt).put("iv", b64(iv)).put("data", b64(ct)).toString()
    }

    class Decrypted(val text: String, val rec: KeyRec)

    fun decryptEnvelope(env: JSONObject, password: String): Decrypted {
        val iter = env.optInt("iter", 0)
        if (env.optString("enc") != "AES-256-GCM" || env.optString("salt").isEmpty() || env.optString("iv").isEmpty() ||
            env.optString("data").isEmpty() || iter !in 1000..2000000) fail(400, "ملف النسخة الاحتياطية غير صالح")
        val raw = deriveRaw(password, unb64(env.getString("salt")), iter)
        val pt = try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(raw, "AES"), GCMParameterSpec(128, unb64(env.getString("iv"))))
            c.doFinal(unb64(env.getString("data")))
        } catch (e: Exception) { fail(400, "كلمة السر غير صحيحة", "BAD_PASSWORD") }
        return Decrypted(String(pt, Charsets.UTF_8), KeyRec(env.getString("salt"), iter, b64(raw)))
    }
}

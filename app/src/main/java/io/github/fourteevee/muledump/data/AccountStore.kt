package io.github.fourteevee.muledump.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedAccount(
    val id: String,
    val email: String,
    /** nickname shown instead of the in-game name, optional */
    val label: String = "",
    val enabled: Boolean = true,
)

/**
 * Saved accounts. Emails and labels are stored in app-private storage; passwords are encrypted with
 * an AES-GCM key held in the Android Keystore, which never leaves the device's secure hardware.
 * App data is excluded from backups (see the manifest).
 */
class AccountStore(context: Context) {

    private val file = File(context.filesDir, "accounts.json")

    @Synchronized
    fun load(): List<SavedAccount> = readJson().let { root ->
        val arr = root.optJSONArray("accounts") ?: JSONArray()
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SavedAccount(o.getString("id"), o.getString("email"), o.optString("label"), o.optBoolean("enabled", true))
        }
    }

    @Synchronized
    fun password(id: String): String? {
        val o = findJson(id) ?: return null
        val blob = o.optString("password").takeIf { it.isNotEmpty() } ?: return null
        return try {
            decrypt(blob)
        } catch (e: Exception) {
            null
        }
    }

    /** Adds or updates an account. A null [password] keeps the saved one. */
    @Synchronized
    fun save(account: SavedAccount, password: String?): SavedAccount {
        val root = readJson()
        val arr = root.optJSONArray("accounts") ?: JSONArray()
        var existing: JSONObject? = null
        for (i in 0 until arr.length()) if (arr.getJSONObject(i).getString("id") == account.id) existing = arr.getJSONObject(i)
        val o = existing ?: JSONObject().also { arr.put(it) }
        o.put("id", account.id)
        o.put("email", account.email)
        o.put("label", account.label)
        o.put("enabled", account.enabled)
        if (password != null) o.put("password", encrypt(password))
        root.put("accounts", arr)
        writeJson(root)
        return account
    }

    @Synchronized
    fun delete(id: String) {
        val root = readJson()
        val arr = root.optJSONArray("accounts") ?: return
        val kept = JSONArray()
        for (i in 0 until arr.length()) if (arr.getJSONObject(i).getString("id") != id) kept.put(arr.getJSONObject(i))
        root.put("accounts", kept)
        writeJson(root)
    }

    @Synchronized
    fun move(id: String, delta: Int) {
        val root = readJson()
        val arr = root.optJSONArray("accounts") ?: return
        val list = MutableList(arr.length()) { arr.getJSONObject(it) }
        val i = list.indexOfFirst { it.getString("id") == id }
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        root.put("accounts", JSONArray(list))
        writeJson(root)
    }

    /** A random token identifying this install to RotMG, like the game client's. */
    @Synchronized
    fun clientToken(): String {
        val root = readJson()
        root.optString("clientToken").takeIf { it.isNotEmpty() }?.let { return it }
        val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val token = bytes.joinToString("") { "%02x".format(it) }
        root.put("clientToken", token)
        writeJson(root)
        return token
    }

    fun newId(): String = UUID.randomUUID().toString()

    private fun findJson(id: String): JSONObject? {
        val arr = readJson().optJSONArray("accounts") ?: return null
        for (i in 0 until arr.length()) if (arr.getJSONObject(i).getString("id") == id) return arr.getJSONObject(i)
        return null
    }

    private fun readJson(): JSONObject = try {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    private fun writeJson(root: JSONObject) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString())
            tmp.delete()
        }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ct, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String): String {
        val raw = Base64.decode(blob, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, IV_BYTES))
        return String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
    }

    companion object {
        private const val KEY_ALIAS = "muledump-accounts"
        private const val TRANSFORM = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
    }
}

/** The last char/list response for each account, so accounts show instantly and offline. */
class CharListCache(context: Context) {
    private val dir = File(context.filesDir, "charlists").apply { mkdirs() }

    fun read(id: String): Pair<String, Long>? {
        val f = file(id)
        return if (f.exists()) f.readText() to f.lastModified() else null
    }

    fun write(id: String, xml: String) {
        val tmp = File(dir, "$id.tmp")
        tmp.writeText(xml)
        if (!tmp.renameTo(file(id))) {
            file(id).writeText(xml)
            tmp.delete()
        }
    }

    fun delete(id: String) {
        file(id).delete()
    }

    private fun file(id: String) = File(dir, id.filter { it.isLetterOrDigit() || it == '-' } + ".xml")
}

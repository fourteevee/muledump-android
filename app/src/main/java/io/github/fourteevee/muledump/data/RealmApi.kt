package io.github.fourteevee.muledump.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.random.Random

/**
 * RotMG's account web API, as Muledump uses it: account/verify for an access token, then char/list.
 * Only https://www.realmofthemadgod.com is ever contacted.
 */
class RealmApi(private val clientToken: String) {

    /** Logs in and returns the raw char/list XML (vault and storages included). */
    @Throws(IOException::class, RealmError::class)
    fun fetchCharList(email: String, password: String): String {
        val verify = post(
            "account/verify",
            UNITY + mapOf("guid" to email, "password" to password, "clientToken" to clientToken),
        )
        CharListParser.error(verify)?.let { throw RealmError(friendly(it)) }
        val token = CharListParser.accessToken(verify) ?: throw RealmError("RotMG didn't return an access token")
        val list = post("char/list", UNITY + mapOf("do_login" to "true", "accessToken" to token))
        CharListParser.error(list)?.let { throw RealmError(friendly(it)) }
        return list
    }

    private fun post(path: String, params: Map<String, String>): String {
        val body = (params + mapOf("muleDump" to "true", "ignore" to Random.nextInt(1000, 10000).toString()))
            .entries.joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }
            .toByteArray()
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setFixedLengthStreamingMode(body.size)
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code == 429 || code == 503) throw RealmError("RotMG is rate limiting requests. Try again in a few minutes.")
            val stream = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?: throw IOException("HTTP $code")
            val text = stream.use { readCapped(it.buffered()) }
            if (code !in 200..299 && CharListParser.error(text) == null) throw IOException("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun readCapped(input: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > MAX_RESPONSE) throw IOException("Response too large")
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    companion object {
        private const val BASE = "https://www.realmofthemadgod.com/"
        private const val MAX_RESPONSE = 32 * 1024 * 1024
        private const val USER_AGENT = "UnityPlayer/2021.3.16f1 (UnityWebRequest/1.0, libcurl/7.84.0-DEV)"
        private val UNITY = mapOf("game_net" to "Unity", "play_platform" to "Unity", "game_net_user_id" to "")

        fun friendly(error: String): String = when {
            error.contains("PasswordError", true) || error.contains("credentials", true) ->
                "Wrong email or password"
            error.contains("TryAgainLater", true) || error.contains("Internal error", true) ->
                "RotMG asked to try again later"
            error.contains("Account in use", true) -> "This account is logged in elsewhere. $error"
            error.contains("LostPassword", true) -> "RotMG requires a password reset for this account"
            else -> error
        }
    }
}

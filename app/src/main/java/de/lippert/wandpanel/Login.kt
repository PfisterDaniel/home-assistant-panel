package de.lippert.wandpanel

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Zugangsdaten, verschluesselt mit einem Schluessel aus dem Android-Keystore. */
class Credentials(context: Context) {
    private val p = context.getSharedPreferences("login", Context.MODE_PRIVATE)

    val user: String? get() = load()?.first

    fun load(): Pair<String, String>? = try {
        p.getString("data", null)?.let {
            val raw = Base64.decode(it, Base64.NO_WRAP)
            val c = Cipher.getInstance(MODE)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
            val o = JSONObject(String(c.doFinal(raw, 12, raw.size - 12)))
            o.getString("u") to o.getString("p")
        }
    } catch (e: Exception) {
        Log.w("Wandpanel", "Zugangsdaten nicht lesbar: ${e.javaClass.simpleName}")
        null
    }

    fun save(user: String, password: String) {
        val c = Cipher.getInstance(MODE)
        c.init(Cipher.ENCRYPT_MODE, key())
        val data = c.iv + c.doFinal(JSONObject().put("u", user).put("p", password).toString().toByteArray())
        p.edit().putString("data", Base64.encodeToString(data, Base64.NO_WRAP)).commit()
    }

    fun clear() { p.edit().clear().commit() }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    private companion object {
        const val MODE = "AES/GCM/NoPadding"
        const val ALIAS = "wandpanel-login"
    }
}

/**
 * Meldet sich an, sobald das Frontend die Anmeldeseite oeffnet. Ein gekoppelter Rahmen bekommt den Zugang
 * von der Integration. Kennt sie das noch nicht (vor 3.3), gelten frueher gespeicherte Zugangsdaten.
 */
class Login(private val credentials: Credentials, private val prefs: Prefs) {
    /** url: dorthin wechseln, session: Sitzung in dieser Seite ablegen, sonst error. */
    class Result(val url: String? = null, val session: String? = null, val error: String? = null)

    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var blocked = false
    private var last = 0L

    /** Nach geaenderten Zugangsdaten wieder erlauben. */
    fun reset() { blocked = false; last = 0 }

    /** true, wenn die Anmeldung uebernommen wird. Ergebnis: Adresse zum Laden oder Fehlertext. */
    fun handle(page: String, dashboard: String, done: (Result) -> Unit): Boolean {
        val u = Uri.parse(page)
        if (u.path != "/auth/authorize" || !sameOrigin(u, Uri.parse(dashboard))) return false
        val clientId = u.getQueryParameter("client_id") ?: return false
        val redirect = u.getQueryParameter("redirect_uri") ?: return false
        if (!sameOrigin(Uri.parse(redirect), u)) return false
        val now = android.os.SystemClock.elapsedRealtime()
        if (blocked || (last != 0L && now - last < 30_000)) return false
        val token = prefs.token?.takeIf { mine(u) }
        if (token == null && credentials.user == null) return false
        last = now
        worker.execute {
            var url: String? = null
            var error: String? = null
            try {
                if (token != null) {
                    val origin = "${u.scheme}://${u.encodedAuthority}"
                    val answer = post("$origin/api/wandpanel/frame/login", JSONObject().put("client_id", clientId), token)
                    if (answer != null) {
                        credentials.clear()
                        // Schon abgelaufen, damit sich das Frontend sofort selbst ein Zugriffstoken holt
                        val session = JSONObject().put("hassUrl", origin).put("clientId", clientId).put("token_type", "Bearer")
                            .put("refresh_token", answer.getString("refresh_token")).put("access_token", "").put("expires_in", 0).put("expires", 0)
                        Log.i("Wandpanel", "Über die Kopplung bei Home Assistant angemeldet")
                        ui.post { done(Result(session = session.toString())) }
                        return@execute
                    }
                }
                val (user, password) = credentials.load() ?: throw IOException(L("Bitte die Integration in Home Assistant aktualisieren", "Please update the integration in Home Assistant"))
                val start = JSONObject().put("client_id", clientId).put("redirect_uri", redirect)
                    .put("handler", JSONArray().put("homeassistant").put(JSONObject.NULL))
                for (k in listOf("code_challenge", "code_challenge_method"))
                    u.getQueryParameter(k)?.let { start.put(k, it) }
                val base = "${u.scheme}://${u.encodedAuthority}/auth/login_flow"
                val flow = post(base, start).getString("flow_id")
                val r = post("$base/${Uri.encode(flow)}", JSONObject().put("client_id", clientId)
                    .put("username", user).put("password", password))
                if (r.optString("type") == "create_entry") {
                    val b = Uri.parse(redirect).buildUpon().appendQueryParameter("code", r.getString("result"))
                    u.getQueryParameter("state")?.let { b.appendQueryParameter("state", it) }
                    url = b.appendQueryParameter("storeToken", "true").build().toString()
                } else {
                    blocked = true // nicht wiederholen, sonst sperrt Home Assistant die IP-Adresse
                    error = if (r.optString("step_id") == "mfa")
                        L("Automatische Anmeldung geht nicht mit Zwei-Faktor-Anmeldung", "Automatic sign-in does not work with two-factor authentication")
                    else L("Benutzername oder Passwort falsch", "Wrong user name or password")
                }
            } catch (e: Exception) {
                error = L("Automatische Anmeldung fehlgeschlagen: ${e.message}", "Automatic sign-in failed: ${e.message}")
            }
            Log.i("Wandpanel", error ?: "Bei Home Assistant angemeldet")
            ui.post { done(Result(url, null, error)) }
        }
        return true
    }

    /** Das Home Assistant, mit dem der Rahmen gekoppelt ist. Nur dorthin geht das Token. */
    fun mine(u: Uri) = prefs.token != null && prefs.api?.let { sameOrigin(Uri.parse(it), u) } == true

    companion object {
        private fun post(url: String, body: JSONObject) = post(url, body, null) ?: throw IOException("HTTP 404")

        /** null, wenn es die Adresse nicht gibt. */
        private fun post(url: String, body: JSONObject, token: String?): JSONObject? {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            c.instanceFollowRedirects = false
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            if (token != null) c.setRequestProperty("X-Wandpanel-Token", token)
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            if (c.responseCode == 404) return null
            if (c.responseCode == 403 && token != null) throw IOException(L("Der Rahmen ist nicht mehr gekoppelt", "The frame is no longer paired"))
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        }

        fun sameOrigin(a: Uri, b: Uri) = a.scheme == b.scheme && a.host == b.host && port(a) == port(b)
        private fun port(u: Uri) = if (u.port != -1) u.port else if (u.scheme == "https") 443 else 80
    }
}

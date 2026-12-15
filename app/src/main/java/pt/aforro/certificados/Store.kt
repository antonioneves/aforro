package pt.aforro.certificados

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Everything stays on the device: data in prefs, credentials encrypted with an Android Keystore key. */
object Store {
    data class Creds(val user: String, val pass: String, val nif: String)
    data class Movement(val t: Long, val text: String)

    private fun prefs(c: Context) = c.getSharedPreferences("aforro", Context.MODE_PRIVATE)

    // --- certificates ----------------------------------------------------------------------------

    fun igcp(c: Context) = loadRows(c, "igcp")
    fun manual(c: Context) = loadRows(c, "manual")
    fun all(c: Context) = igcp(c) + manual(c)
    fun info(c: Context): Map<String, String> =
        JSONObject(prefs(c).getString("info", "{}")!!).let { o -> o.keys().asSequence().associateWith(o::getString) }
    fun updated(c: Context) = prefs(c).getLong("updated", 0)

    /** Saves an import, records history and movements; returns the new movements (none on the first import). */
    fun applyImport(c: Context, rows: List<Map<String, String>>, info: Map<String, String>): List<String> {
        val old = igcp(c)
        val now = System.currentTimeMillis()
        val moves = if (old.isEmpty()) emptyList() else Certs.movements(Certs.series(old), Certs.series(rows))
        val hist = JSONArray(prefs(c).getString("history", "[]"))
        val snap = Certs.snap(now, rows)
        hist.put(JSONObject().put("t", snap.t).put("s", JSONObject(snap.series)))
        val movesJson = JSONArray(prefs(c).getString("moves", "[]"))
        moves.forEach { movesJson.put(JSONObject().put("t", now).put("x", it)) }
        prefs(c).edit()
            .putString("igcp", toJson(rows))
            .putString("info", JSONObject(info).toString())
            .putLong("updated", now)
            .putString("history", tail(hist, 500).toString())
            .putString("moves", tail(movesJson, 200).toString())
            .putInt("unread", prefs(c).getInt("unread", 0) + moves.size)
            .putBoolean("authFailed", false)
            .apply()
        return moves
    }

    fun history(c: Context): List<Certs.Snap> {
        val a = JSONArray(prefs(c).getString("history", "[]"))
        return (0 until a.length()).map { i ->
            a.getJSONObject(i).let { o -> o.getJSONObject("s").let { s -> Certs.Snap(o.getLong("t"), s.keys().asSequence().associateWith(s::getDouble)) } }
        }
    }

    fun movements(c: Context): List<Movement> {
        val a = JSONArray(prefs(c).getString("moves", "[]"))
        return (0 until a.length()).map { i -> a.getJSONObject(i).let { Movement(it.getLong("t"), it.getString("x")) } }.reversed()
    }

    fun unread(c: Context) = prefs(c).getInt("unread", 0)
    fun clearUnread(c: Context) = prefs(c).edit().putInt("unread", 0).apply()

    fun extracts(c: Context) = prefs(c).getString("extracts", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
    /** Saves whichever part was read (null = keep the cached one), each with today as its refresh day. */
    fun saveExtracts(c: Context, daily: String?, months: String?) {
        val o = extracts(c) ?: JSONObject()
        val today = java.time.LocalDate.now().toString()
        if (daily != null) o.put("daily", daily).put("day", today)
        if (months != null) o.put("months", months).put("monthsDay", today)
        prefs(c).edit().putString("extracts", o.toString()).apply()
    }

    /** The daily extract read during an import (same page, same login): counts as today's refresh of it. */
    fun saveDaily(c: Context, daily: String) = saveExtracts(c, daily, null)

    /**
     * What date-based estimates use: each subscription from the saved daily extract (the balance has no dates), plus the
     * balance rows of other series and the manual rows. Just the balance rows until an extract has been read.
     */
    fun subscriptions(c: Context): List<Map<String, String>> {
        val subs = runCatching {
            val a = JSONArray(extracts(c)!!.getString("daily"))
            Certs.subscriptionRows((0 until a.length()).map { i -> a.getJSONObject(i) }
                .filterNot { "movimentos" in it.optString("title").lowercase() } // movement rows also start with a date
                .map { o -> o.getJSONArray("rows").let { rs -> (0 until rs.length()).map { r -> rs.getJSONArray(r).let { x -> (0 until x.length()).map(x::getString) } } } })
        }.getOrDefault(emptyList())
        if (subs.isEmpty()) return all(c)
        // by letter: Rules holds a lambda, so two Rules are never equal
        val covered = subs.map { Certs.seriesLetter(Certs.seriesName(it)) }.toSet()
        return subs + igcp(c).filter { Certs.seriesLetter(Certs.seriesName(it)) !in covered } + manual(c)
    }

    fun text(c: Context, key: String): String? = prefs(c).getString(key, null)
    fun setText(c: Context, key: String, v: String) = prefs(c).edit().putString(key, v).apply()

    fun forecast(c: Context): Euribor.Forecast = text(c, "forecast")?.let { s -> runCatching {
        val o = JSONObject(s); val a = o.getJSONArray("p")
        Euribor.Forecast((0 until a.length()).map { i -> a.getJSONArray(i).let { java.time.LocalDate.parse(it.getString(0)) to it.getDouble(1) } }, o.getString("s"))
    }.getOrNull() } ?: Euribor.SNAPSHOT
    fun saveForecast(c: Context, f: Euribor.Forecast) = setText(c, "forecast",
        JSONObject().put("s", f.source).put("p", JSONArray(f.points.map { JSONArray().put(it.first.toString()).put(it.second) })).toString())

    /** Forgets the linked AforroNet account and everything imported from it; manual certificates and settings stay. */
    fun removeAccount(c: Context) = prefs(c).edit().apply {
        listOf("creds", "igcp", "info", "updated", "history", "moves", "unread", "extracts", "authFailed").forEach(::remove)
    }.apply()

    fun saveIgcpRows(c: Context, rows: List<Map<String, String>>) = prefs(c).edit().putString("igcp", toJson(rows)).apply()
    fun saveManual(c: Context, rows: List<Map<String, String>>) = prefs(c).edit().putString("manual", toJson(rows)).apply()

    // --- settings --------------------------------------------------------------------------------

    fun flag(c: Context, name: String, default: Boolean = false) = prefs(c).getBoolean(name, default)
    fun setFlag(c: Context, name: String, v: Boolean) = prefs(c).edit().putBoolean(name, v).apply()
    fun color(c: Context) = prefs(c).getInt("color", 0)
    fun setColor(c: Context, i: Int) = prefs(c).edit().putInt("color", i).apply()
    fun euribor(c: Context) = prefs(c).getString("euribor", null)?.split('|')?.takeIf { it.size == 3 }
        ?.let { Euribor.Quote(it[0].toDouble(), it[1], it[2]) }
    fun saveEuribor(c: Context, q: Euribor.Quote) = prefs(c).edit().putString("euribor", "${q.rate}|${q.date}|${q.source}").apply()

    // --- credentials -----------------------------------------------------------------------------

    fun creds(c: Context): Creds? = prefs(c).getString("creds", null)?.let {
        runCatching { JSONObject(decrypt(it)).run { Creds(getString("u"), getString("p"), getString("n")) } }.getOrNull()
    }

    fun saveCreds(c: Context, cr: Creds?) = prefs(c).edit().apply {
        if (cr == null) remove("creds")
        else putString("creds", encrypt(JSONObject().put("u", cr.user).put("p", cr.pass).put("n", cr.nif).toString()))
    }.apply()

    // --- helpers ---------------------------------------------------------------------------------

    private fun loadRows(c: Context, key: String): List<Map<String, String>> {
        val a = JSONArray(prefs(c).getString(key, "[]"))
        return (0 until a.length()).map { i -> a.getJSONObject(i).let { o -> o.keys().asSequence().associateWith(o::getString) } }
    }

    private fun toJson(rows: List<Map<String, String>>) = JSONArray(rows.map { JSONObject(it) }).toString()
    private fun tail(a: JSONArray, n: Int) = JSONArray((maxOf(0, a.length() - n) until a.length()).map(a::get))

    private const val KEY = "creds-unlocked"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY, null) as? SecretKey)?.let { return it }
        ks.deleteEntry("creds") // earlier key without the unlock requirement; its saved details must be re-entered
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setUnlockedDeviceRequired(true) // unusable while the phone is locked; background checks then skip
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    private fun encrypt(s: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(c.iv + c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    }

    private fun decrypt(s: String): String {
        val b = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
        return String(c.doFinal(b, 12, b.size - 12))
    }
}

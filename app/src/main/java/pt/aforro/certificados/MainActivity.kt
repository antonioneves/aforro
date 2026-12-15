package pt.aforro.certificados

import android.Manifest
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.content.ClipData
import android.content.ClipboardManager
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ExtractSection(val title: String, val rows: List<List<String>>)
data class Msg(val date: String, val subject: String, val unread: Boolean, val index: Int, val page: Int)

/** UI state, refreshed from [Store] on every resume. */
class AppState {
    var rows by mutableStateOf(emptyList<Map<String, String>>())
    var manual by mutableStateOf(emptyList<Map<String, String>>())
    var info by mutableStateOf(emptyMap<String, String>())
    var history by mutableStateOf(emptyList<Certs.Snap>())
    var moves by mutableStateOf(emptyList<Store.Movement>())
    var updated by mutableLongStateOf(0L)
    var unread by mutableIntStateOf(0)
    var showImages by mutableStateOf(true)
    var alerts by mutableStateOf(false)
    var payAlerts by mutableStateOf(false)
    var subs by mutableStateOf<List<Map<String, String>>>(emptyList()) // one row per subscription, with its date
    var biometric by mutableStateOf(false)
    var creds by mutableStateOf<Store.Creds?>(null)
    var remember by mutableStateOf(false)
    var screen by mutableStateOf("home")
    private val trail = mutableListOf<String>() // screens to go back to; the drawer starts afresh from home
    fun open(to: String) { trail += screen; screen = to }
    fun goBack() { screen = trail.removeLastOrNull() ?: "home" }
    fun openFromDrawer(to: String) { trail.clear(); screen = to }
    var snack by mutableStateOf<String?>(null)
    var locked by mutableStateOf(false)
    var confirmImport by mutableStateOf(false)
    var importing by mutableStateOf(false)
    var about by mutableStateOf(false)
    var messages by mutableStateOf<List<Msg>?>(null)
    var msgLoading by mutableStateOf(false)
    var msgDeleting by mutableStateOf<Msg?>(null)
    var msgMore by mutableStateOf(false) // the site has a next page
    var msgOpen by mutableStateOf<Msg?>(null)
    var msgAskDelete by mutableStateOf(false)
    var msgSelected by mutableStateOf(emptySet<Msg>()) // on the list, chosen to delete together
    var msgBody by mutableStateOf<String?>(null) // null while loading
    var daily by mutableStateOf<List<ExtractSection>?>(null)
    var months by mutableStateOf<List<String>?>(null)
    var extLoading by mutableStateOf(false)
    var pdfTitle by mutableStateOf<String?>(null) // a monthly extract is open
    var euribor by mutableStateOf<Euribor.Quote?>(null) // last known; refreshed when the simulator opens
    var forecast by mutableStateOf(Euribor.SNAPSHOT) // last downloaded, refreshed once a day
    var rateHistory by mutableStateOf<List<Pair<LocalDate, Double>>?>(null) // monthly Euribor; empty = failed
    var editing by mutableStateOf<Int?>(null) // index into manual rows; -1 = new
}

/** Biometric lock on return from the background: counts this app's visible activities (main + web). */
object AppLock {
    private var visible = 0
    var away = false; private set
    fun started() { visible++ }
    /** Arms the lock when the last visible activity stops; [skip] for rotation and while the unlock prompt itself is showing. */
    fun stopped(c: android.content.Context, skip: Boolean) { if (--visible == 0 && !skip && Store.flag(c, "biometric")) away = true }
    fun consume() = away.also { away = false }
}

/** Body shown for a cached message the site no longer has. */
const val DELETED = "Esta mensagem foi eliminada no site AforroNet."

class MainActivity : ComponentActivity() {
    val state = AppState()
    private var sessionCreds: Store.Creds? = null // when "Lembrar" is off
    private var autoWeb: WebView? = null // daily headless import in progress
    /** Timers for the hidden WebViews: they are never attached to a window, so their own postDelayed never runs. */
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private var msgWeb: WebView? = null
    /** Requests made while [msgWeb] is still logging in: run once it is in (driving it mid-login would break the login). */
    private var msgWaiting: MutableList<Pair<() -> Unit, (WebView) -> Unit>>? = null
    private var extWeb: WebView? = null // logged-in off-screen session while the extracts screen is open // logged-in off-screen session while the messages screen is open

    private val webLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) state.snack = "Fenomenal! A sua informação foi obtida com sucesso."
        r.data?.let { d ->
            if (d.getBooleanExtra("auth", false)) sessionCreds = null
            d.getStringExtra("error")?.let { state.snack = "Opps! $it" }
        }
        reload()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent.getStringExtra("screen")?.let { state.screen = it }
        setContent { App(this) }
        java.io.File(filesDir, "extratos").deleteRecursively() // extracts saved by earlier versions
        if (Store.flag(this, "biometric") && savedInstanceState == null) lock()
        if (Build.VERSION.SDK_INT >= 33) splashScreen.setSplashScreenTheme(0) // drop the per-colour splash older versions saved
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("screen")?.let { state.screen = it }
    }

    override fun onResume() { super.onResume(); reload(); autoImport() }
    override fun onStart() { super.onStart(); AppLock.started(); if (AppLock.consume() && !state.locked) lock() }
    override fun onStop() { super.onStop(); AppLock.stopped(this, isChangingConfigurations || state.locked) }

    /** Once per calendar day, on opening: refresh from IGCP in the background (only after a first manual import). */
    private fun autoImport() {
        val c = Store.creds(this) ?: sessionCreds ?: return
        val last = Store.updated(this)
        if (last == 0L || Store.flag(this, "authFailed") ||
            Instant.ofEpochMilli(last).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()) return
        headlessImport(c, manual = false)
    }

    /** Logs in, reads the balance and logs out in an off-screen WebView. */
    private fun headlessImport(c: Store.Creds, manual: Boolean) {
        if (autoWeb != null) return
        state.importing = true
        val w = WebView(this).also { autoWeb = it }
        Scraper(w, c, Scraper.SALDO, true, diagnose = manual) { rows, info, err ->
            autoWeb = null
            state.importing = false
            Store.extracts(this)?.let { state.daily = parseDaily(it.optString("daily")) } // refreshed by the import, with reload()
            if (rows != null) Store.applyImport(this, rows, info).let { moves ->
                if (moves.isNotEmpty()) state.snack = moves.joinToString("\n")
                else if (manual) state.snack = "Fenomenal! A sua informação foi obtida com sucesso."
            }
            if (err == Scraper.AUTH_FAILED) { Store.setFlag(this, "authFailed", true); sessionCreds = null }
            if (err != null && (manual || err == Scraper.AUTH_FAILED)) state.snack = "Opps! $err"
            reload()
            ui.postDelayed({ w.destroy() }, 3000) // let the logout request go out
        }
    }

    fun reload() = with(state) {
        val c = this@MainActivity
        rows = Store.all(c); subs = Store.subscriptions(c); manual = Store.manual(c); info = Store.info(c); history = Store.history(c)
        moves = Store.movements(c); updated = Store.updated(c); unread = Store.unread(c)
        showImages = Store.flag(c, "images", true); alerts = Store.flag(c, "alerts"); payAlerts = Store.flag(c, "payAlerts"); biometric = Store.flag(c, "biometric")
        remember = Store.creds(c) != null; creds = Store.creds(c) ?: sessionCreds
        daily = Store.extracts(c)?.let { parseDaily(it.optString("daily")) } // Movimentos shows its movements section too
    }

    // --- actions ---------------------------------------------------------------------------------

    fun import() = when {
        !Store.flag(this, "importInfoSeen") -> state.confirmImport = true
        else -> importNow()
    }

    fun importNow() {
        val c = Store.creds(this) ?: sessionCreds
        if (c == null) {
            state.snack = "Por favor atualize os dados de acesso."
            state.screen = "edit"
        } else headlessImport(c, manual = true)
    }

    // --- messages: titles listed on opening the screen, contents fetched when one is opened ----------

    /** Shows the cached list; logs in to refresh it once a day, or always when [force]d (session expired, after a delete). */
    fun loadMessages(force: Boolean = false) {
        val cached = runCatching { JSONObject(Store.text(this, "messages")!!) }.getOrNull()
        if (cached != null && state.messages == null) {
            val a = cached.getJSONArray("items")
            state.messages = (0 until a.length()).map { i -> a.getJSONObject(i).let {
                Msg(it.getString("date"), it.getString("subject"), it.getBoolean("unread"), it.getInt("index"), it.getInt("page")) } }
            state.msgMore = cached.optBoolean("more")
        }
        if (!force && cached != null && Store.text(this, "messagesDay") == LocalDate.now().toString()) return
        closeMessages()
        state.msgLoading = true
        session({ state.msgLoading = false }) { readList(it, 0) }
    }

    private fun reloadMessages() = loadMessages(true)

    /** The logged-in messages session, started on first need (the list may come from the cache). */
    private fun session(fail: () -> Unit, then: (WebView) -> Unit) {
        msgWaiting?.let { it += fail to then; return }
        msgWeb?.let { return then(it) }
        val c = Store.creds(this) ?: sessionCreds
        if (c == null) { fail(); state.snack = "Por favor atualize os dados de acesso."; state.screen = "edit"; return }
        val w = WebView(this).also { msgWeb = it }
        val waiting = mutableListOf(fail to then).also { msgWaiting = it }
        Scraper(w, c, Scraper.MESSAGES, false) { _, _, err ->
            if (msgWeb != w) return@Scraper // closed meanwhile
            msgWaiting = null
            if (err == null) waiting.forEach { it.second(w) }
            else {
                msgWeb = null; w.destroy() // the next request logs in again
                waiting.forEach { it.first() }; state.snack = "Opps! $err"
                if (err == Scraper.AUTH_FAILED) { Store.setFlag(this, "authFailed", true); sessionCreds = null }
            }
        }
    }

    private fun saveMessages() = Store.setText(this, "messages", JSONObject()
        .put("more", state.msgMore)
        .put("items", JSONArray(state.messages.orEmpty().map { m ->
            JSONObject().put("date", m.date).put("subject", m.subject).put("unread", m.unread).put("index", m.index).put("page", m.page) }))
        .toString())

    /** Next page of the site's list, appended below. */
    fun loadMoreMessages() {
        val page = (state.messages?.maxOfOrNull { it.page } ?: -1) + 1
        state.msgLoading = true
        session({ state.msgLoading = false }) { w -> goToPage(w, page, { state.msgLoading = false }) { readList(it, page) } }
    }

    private fun readList(w: WebView, page: Int) = w.evaluateJavascript(Scraper.MSG_LIST_JS) { json ->
        w.evaluateJavascript(Scraper.MSG_DIAG_JS) { android.util.Log.i("AforroWeb", "msgs page: $it") } // shortcut: paging layout unknown, remove once load-more works
        val o = runCatching { JSONObject(json) }.getOrNull()
        val a = o?.optJSONArray("items")
        val got = (0 until (a?.length() ?: 0)).map { i ->
            a!!.getJSONObject(i).let { Msg(it.getString("date"), it.getString("subject"), it.getBoolean("unread"), i, page) }
        }
        state.msgLoading = false
        if (got.isEmpty()) return@evaluateJavascript copyDiagnostic(w, "Não foi possível ler as mensagens.") // keep the cached list
        state.messages = (if (page == 0) emptyList() else state.messages.orEmpty().filter { it.page < page }) + got
        state.msgMore = o?.optBoolean("more") == true
        saveMessages()
        if (page == 0) Store.setText(this, "messagesDay", LocalDate.now().toString())
    }

    /**
     * Loads the list, follows the site's "next page" link [page] times, then calls [then].
     * Each step waits for the page to load; [fail] runs if the session expired or a step never loads.
     */
    private fun goToPage(w: WebView, page: Int, fail: () -> Unit, then: (WebView) -> Unit) {
        var steps = 0
        val timeout = Runnable { w.webViewClient = WebViewClient(); fail() }
        ui.postDelayed(timeout, 30_000)
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                if (url.contains("Login.aspx", true)) { ui.removeCallbacks(timeout); v.webViewClient = WebViewClient(); fail(); reloadMessages(); return } // session expired
                if (steps++ < page) { v.evaluateJavascript(Scraper.MSG_NEXT_JS, null); return }
                ui.removeCallbacks(timeout); v.webViewClient = WebViewClient(); then(v)
            }
        }
        w.loadUrl(Scraper.MESSAGES)
    }

    /** Opens message [m] on its list page and reads the page it leads to. */
    fun openMessage(m: Msg) {
        state.msgOpen = m; state.msgBody = null
        val fail = { if (state.msgOpen == m) state.msgBody = "" }
        session(fail) { w -> goToPage(w, m.page, fail) { v ->
            v.evaluateJavascript(Scraper.msgOpenJs(m.index, m.date, m.subject)) { ok ->
                if (ok != "true") { // only in the cached list: deleted on the site. Say so, and refresh the list behind it
                    if (state.msgOpen == m) state.msgBody = DELETED
                    state.messages = state.messages?.filter { it != m }; saveMessages()
                    state.msgLoading = true
                    return@evaluateJavascript goToPage(v, 0, { state.msgLoading = false }) { readList(it, 0) }
                }
                goToPageLoaded(v, fail) {
                    v.evaluateJavascript(Scraper.DIAG_JS) { android.util.Log.i("AforroWeb", "msg page: $it") } // shortcut: remove once message text reads right
                    v.evaluateJavascript(Scraper.msgBodyJs(m.subject)) { json ->
                        val text = runCatching { JSONArray("[$json]").getString(0) }.getOrDefault("")
                        if (state.msgOpen == m) state.msgBody = text
                        if (text.isEmpty()) copyDiagnostic(v, "Não foi possível ler a mensagem.")
                        state.messages = state.messages?.map { if (it == m) it.copy(unread = false) else it }
                        saveMessages()
                    }
                }
            }
        } }
    }

    /** Deletes [m] on the site, then reloads the list from its first page (later messages shift up). */
    /** Deletes [ms] one by one, [done] of them already gone; the list reloads at the end. */
    fun deleteMessages(ms: Collection<Msg>, done: Int = 0) {
        state.msgSelected = emptySet()
        val m = ms.maxWith(compareBy({ it.page }, { it.index })) // from the end: deleting it moves none of the others
        state.msgDeleting = m
        val fail = { if (state.msgDeleting == m) {
            state.msgDeleting = null; state.snack = "Não foi possível eliminar a mensagem."
            if (done > 0) reloadMessages() // some are gone: the cached list is out of date
        } }
        session(fail) { w -> deleteOnSite(w, m, fail) {
            val rest = ms - m
            if (rest.isNotEmpty()) return@deleteOnSite deleteMessages(rest, done + 1)
            state.msgDeleting = null; state.msgOpen = null; state.messages = null
            state.snack = if (done == 0) "Mensagem eliminada." else "${done + 1} mensagens eliminadas."
            state.msgLoading = true
            goToPage(w, 0, { state.msgLoading = false }) { readList(it, 0) }
        } }
        ui.postDelayed(fail, 90_000) // never leave it "deleting" if a step never answers
    }

    private fun deleteOnSite(w: WebView, m: Msg, fail: () -> Unit, deleted: () -> Unit) {
        val same = { list: List<Pair<String, String>> -> list.count { it == m.date to m.subject } }
        val before = same(state.messages.orEmpty().filter { it.page == m.page }.map { it.date to it.subject })
        goToPage(w, m.page, fail) { v ->
            v.evaluateJavascript(Scraper.msgDeleteJs(m.index, m.date, m.subject)) { ok ->
                if (ok != "true") { // not on its page any more: refresh the list so it can be found again
                    fail(); return@evaluateJavascript reloadMessages()
                }
                // The site may ask again in its own pop-up, or delete without loading a page:
                // keep confirming for a while, then judge by the list itself, not by a page load.
                var left = 10
                var checked = false
                val confirm = object : Runnable {
                    override fun run() {
                        if (checked || left-- <= 0) return
                        v.evaluateJavascript(Scraper.MSG_CONFIRM_JS) { android.util.Log.i("AforroWeb", "delete confirm: $it") }
                        ui.postDelayed(this, 1000)
                    }
                }
                val check = {
                    if (!checked) {
                        checked = true; ui.removeCallbacks(confirm); v.webViewClient = WebViewClient()
                        goToPage(w, m.page, fail) { p ->
                            p.evaluateJavascript(Scraper.MSG_LIST_JS) { json ->
                                val a = runCatching { JSONObject(json).getJSONArray("items") }.getOrNull()
                                val now = (0 until (a?.length() ?: 0)).map { i -> a!!.getJSONObject(i).let { it.getString("date") to it.getString("subject") } }
                                if (a == null || same(now) >= before) { fail(); copyDiagnostic(p, "Não foi possível eliminar a mensagem.") }
                                else deleted()
                            }
                        }
                    }
                }
                v.webViewClient = object : WebViewClient() {
                    // a new page may itself be the confirmation: press it and wait for the next load; otherwise check
                    override fun onPageFinished(view: WebView, url: String) {
                        if (!checked) view.evaluateJavascript(Scraper.MSG_CONFIRM_JS) { r ->
                            android.util.Log.i("AforroWeb", "delete page confirm: $r")
                            if (r.trim('"').startsWith("none")) check()
                        }
                    }
                }
                ui.postDelayed(confirm, 500)
                ui.postDelayed({ check() }, 12_000)
            }
        }
    }

    /** Waits for the next page load (after a click), then calls [then]. */
    private fun goToPageLoaded(w: WebView, fail: () -> Unit, relogin: () -> Unit = ::reloadMessages, then: () -> Unit) {
        val timeout = Runnable { w.webViewClient = WebViewClient(); fail() }
        ui.postDelayed(timeout, 30_000)
        w.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) {
                ui.removeCallbacks(timeout); v.webViewClient = WebViewClient()
                if (url.contains("Login.aspx", true)) { fail(); relogin() } else then()
            }
        }
    }

    // --- extracts: the daily one read from Saldo.aspx, the monthly ones listed and fetched as PDFs ----------

    /** Shows the cached extracts; logs in to refresh them only once a day, or when [force]d. */
    fun loadExtracts(force: Boolean = false) {
        val cache = Store.extracts(this)
        if (cache != null) { state.daily = parseDaily(cache.optString("daily")); state.months = parseMonths(cache.optString("months")) }
        val today = LocalDate.now().toString()
        // logs in only when a part is missing or older than today (an import refreshes the daily part for free)
        if (force || cache?.optString("day") != today || cache.optString("monthsDay") != today) startExtractSession()
    }

    private fun parseDaily(json: String): List<ExtractSection>? = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val rs = o.getJSONArray("rows")
            ExtractSection(o.getString("title"), (0 until rs.length()).map { r -> rs.getJSONArray(r).let { c -> (0 until c.length()).map(c::getString) } })
        }
    }.getOrNull()

    private fun parseMonths(json: String): List<String>? = runCatching { JSONArray(json).let { a -> (0 until a.length()).map(a::getString) } }.getOrNull()

    private var pendingMonth: Int? = null // tapped before the session was ready
    private var monthsUrl: String? = null // the monthly list page, to come back to after a PDF

    private fun startExtractSession() {
        val c = Store.creds(this) ?: sessionCreds
        if (c == null) { state.snack = "Por favor atualize os dados de acesso."; state.screen = "edit"; return }
        closeExtracts()
        state.extLoading = true
        val w = WebView(this).also { extWeb = it }
        w.settings.javaScriptCanOpenWindowsAutomatically = true // the extract page's script opens the PDF itself
        w.setDownloadListener { url, ua, _, mime, _ -> fetchPdf(url, ua, mime) }
        val fail = { state.extLoading = false; if (pendingMonth != null) { pendingMonth = null; showPdf(ByteArray(0), "session failed") } }
        Scraper(w, c, Scraper.SALDO, false) { _, _, err ->
            if (err != null) {
                fail(); state.snack = "Opps! $err"
                if (err == Scraper.AUTH_FAILED) { Store.setFlag(this, "authFailed", true); sessionCreds = null }
                return@Scraper
            }
            w.evaluateJavascript(Scraper.DAILY_JS) { daily ->
                val sections = parseDaily(daily).orEmpty()
                if (sections.isEmpty()) copyDiagnostic(w, "Não foi possível ler o extrato diário.")
                else { state.daily = sections; Store.saveExtracts(this, daily, null); reload() }
                goToPageLoaded(w, fail, ::startExtractSession) {
                    w.evaluateJavascript(Scraper.MONTHS_JS) { months ->
                        val ms = parseMonths(months).orEmpty()
                        if (ms.isNotEmpty()) { state.months = ms; Store.saveExtracts(this, null, months) }
                        monthsUrl = w.url
                        state.extLoading = false
                        pendingMonth?.let { pendingMonth = null; openMonth(it) }
                    }
                }
                w.evaluateJavascript(Scraper.TO_MONTHLY_JS, null)
            }
        }
    }

    fun openMonth(i: Int) {
        val label = state.months?.getOrNull(i) ?: return
        state.pdfTitle = label
        val w = extWeb
        if (w == null || state.extLoading) { pendingMonth = i; if (w == null) startExtractSession(); return }
        // The click opens the extract page (window.open lands in this WebView); it either downloads the PDF or embeds it.
        w.webViewClient = object : WebViewClient() {
            // The site's script opens Extracto.aspx?label=<month><year>, which serves the PDF: fetch it ourselves.
            override fun shouldOverrideUrlLoading(v: WebView, req: android.webkit.WebResourceRequest): Boolean {
                val u = req.url.toString()
                if (!Regex("Extracto\\.aspx\\?label=\\d+", RegexOption.IGNORE_CASE).containsMatchIn(u)) return false
                fetchPdf(u, v.settings.userAgentString, "label"); return true
            }
            override fun onPageFinished(v: WebView, url: String) {
                android.util.Log.i("AforroWeb", "month page $url") // shortcut: diagnose until a real extract opens
                if (url == monthsUrl) return
                v.evaluateJavascript(Scraper.EMBED_JS) { src -> src.trim('"').takeIf { it.startsWith("http") }?.let { fetchPdf(it, v.settings.userAgentString, "embed") } }
            }
        }
        w.evaluateJavascript(Scraper.monthClickJs(i), null)
        ui.postDelayed({ if (state.pdfTitle == label) showPdf(ByteArray(0), "timeout at ${w.url}") }, 30_000)
    }

    /** Downloads the PDF the site opened, with the session's cookies. */
    private fun fetchPdf(url: String, ua: String, mime: String) = Thread {
        val bytes = runCatching {
            (java.net.URL(url).openConnection() as java.net.HttpURLConnection).run {
                setRequestProperty("Cookie", android.webkit.CookieManager.getInstance().getCookie(url).orEmpty())
                setRequestProperty("User-Agent", ua)
                inputStream.use { it.readBytes() }
            }
        }.getOrDefault(ByteArray(0))
        runOnUiThread { showPdf(bytes, "$mime $url") }
    }.start()

    private fun showPdf(bytes: ByteArray, info: String) {
        val label = state.pdfTitle
        if (label == null) return
        extWeb?.let { w -> w.webViewClient = WebViewClient(); if (monthsUrl != null && w.url != monthsUrl) w.loadUrl(monthsUrl!!) }
        if (bytes.size <= 4 || String(bytes, 0, 4) != "%PDF") {
            android.util.Log.i("AforroWeb", "monthly pdf failed: $info ${bytes.size}B ${String(bytes.copyOf(minOf(bytes.size, 300))).replace(Regex("\\s+"), " ")}") // shortcut: diagnose until a real extract opens
            state.pdfTitle = null; state.snack = "Não foi possível obter o extrato."
            return
        }
        state.pdfTitle = null
        // a temporary file only for handing to the system viewer; overwritten by the next extract, never kept as a copy
        val f = java.io.File(cacheDir, "extrato.pdf").apply { writeBytes(bytes) }
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", f)
        try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: android.content.ActivityNotFoundException) {
            state.snack = "Instale um leitor de PDF para abrir o extrato."
        }
    }

    fun closeExtracts() {
        extWeb?.let { w -> w.webViewClient = WebViewClient(); w.loadUrl(Scraper.LOGOUT); ui.postDelayed({ w.destroy() }, 3000) }
        extWeb = null
        state.pdfTitle = null
    }

    fun closeMessages() {
        msgWeb?.let { w -> w.webViewClient = WebViewClient(); w.loadUrl(Scraper.LOGOUT); ui.postDelayed({ w.destroy() }, 3000) }
        msgWeb = null; msgWaiting = null
        state.msgOpen = null; state.msgDeleting = null; state.msgSelected = emptySet()
    }

    private fun copyDiagnostic(w: WebView, what: String) = w.evaluateJavascript(Scraper.DIAG_JS) { d ->
        getSystemService(ClipboardManager::class.java).setPrimaryClip(
            ClipData.newPlainText("AforroNet", runCatching { JSONArray("[$d]").getString(0) }.getOrDefault(d)))
        state.snack = "$what Diagnóstico (sem valores) copiado."
    }

    fun web(target: String, parse: Boolean, page: Int = 0, click: Int = -1) {
        val c = Store.creds(this) ?: sessionCreds
        if (c == null) {
            state.snack = "Por favor atualize os dados de acesso no ecrã de edição."
            state.screen = "edit"
            return
        }
        webLauncher.launch(Intent(this, WebActivity::class.java)
            .putExtra("target", target).putExtra("parse", parse).putExtra("page", page).putExtra("click", click)
            .putExtra("user", c.user).putExtra("pass", c.pass).putExtra("nif", c.nif))
    }

    fun removeAccount() {
        Store.removeAccount(this)
        sessionCreds = null
        state.daily = null
        setAlerts(false) // the daily update needs the account
        state.snack = "Conta removida, com os certificados importados."
        reload()
    }

    fun saveCreds(c: Store.Creds, remember: Boolean) {
        Store.setFlag(this, "authFailed", false)
        if (remember) Store.saveCreds(this, c) else { Store.saveCreds(this, null); sessionCreds = c; setAlerts(false) }
        state.snack = "Informação gravada com sucesso!"
        reload()
    }

    fun setAlerts(on: Boolean) {
        if (on && Store.creds(this) == null) {
            state.snack = "Ative \"Lembrar entre utilizações\" no ecrã de edição para receber alertas."
            return
        }
        if (on && Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        Store.setFlag(this, "alerts", on)
        UpdateJob.schedule(this)
        reload()
    }

    fun setPayAlerts(on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        Store.setFlag(this, "payAlerts", on)
        UpdateJob.schedule(this)
        reload()
    }

    fun setFlag(name: String, v: Boolean) { Store.setFlag(this, name, v); reload() }
    fun saveManualRow(index: Int, row: Map<String, String>) {
        val rows = Store.manual(this).toMutableList()
        if (index < 0) rows.add(row) else rows[index] = row
        Store.saveManual(this, rows)
        reload()
    }

    /** Deletes a row of [AppState.rows]: imported rows come first, then manual ones. */
    fun deleteRow(pos: Int) {
        val igcp = Store.igcp(this)
        if (pos < igcp.size) Store.saveIgcpRows(this, igcp.filterIndexed { i, _ -> i != pos })
        else Store.saveManual(this, Store.manual(this).filterIndexed { i, _ -> i != pos - igcp.size })
        reload()
    }

    fun clearUnread() { Store.clearUnread(this); state.unread = 0 }

    fun fetchEuribor() {
        if (state.euribor == null) state.euribor = Store.euribor(this)
        state.forecast = Store.forecast(this)
        val day = LocalDate.now()
        val fresh = state.euribor != null && Store.text(this, "euriborDay") == day.toString() // fetched once a day
        Thread {
            val q = if (fresh) null else Euribor.latest()
            val f = if (Store.text(this, "forecastDay") == day.toString()) null else Euribor.latestForecast()
                ?.let { it.copy(source = it.source + ", " + day.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))) }
            runOnUiThread {
                if (f != null) { Store.saveForecast(this, f); Store.setText(this, "forecastDay", day.toString()); state.forecast = f }
                if (q != null) { Store.saveEuribor(this, q); Store.setText(this, "euriborDay", day.toString()); state.euribor = q }
                else if (state.euribor == null) state.snack = "Não foi possível obter a Euribor atual. Indique um valor."
            }
        }.start()
    }

    fun fetchRateHistory() {
        if (!state.rateHistory.isNullOrEmpty()) return
        // cached as "date=rate;..."; downloaded again once a day, the cache stays shown meanwhile and on failure
        val cached = Store.text(this, "rateHistory").orEmpty().split(';').mapNotNull { e ->
            e.split('=').takeIf { it.size == 2 }?.let { runCatching { LocalDate.parse(it[0]) to it[1].toDouble() }.getOrNull() }
        }
        state.rateHistory = cached.ifEmpty { null }
        val day = LocalDate.now().toString()
        if (cached.isNotEmpty() && Store.text(this, "rateHistoryDay") == day) return
        Thread {
            val h = Euribor.history().orEmpty()
            runOnUiThread {
                if (h.isNotEmpty()) {
                    Store.setText(this, "rateHistory", h.joinToString(";") { "${it.first}=${it.second}" })
                    Store.setText(this, "rateHistoryDay", day)
                }
                state.rateHistory = h.ifEmpty { cached }
            }
        }.start()
    }

    private fun lock() {
        state.locked = true
        BiometricPrompt.Builder(this).setTitle("Aforro")
            .setSubtitle("Por favor autentique para aceder à aplicação.")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build()
            .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { state.locked = false }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = finish()
            })
    }
}

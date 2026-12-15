package pt.aforro.certificados

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Message
import android.util.Log
import android.view.Gravity
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar

/** Visible WebView: imports the balance (parse=true) or opens the logged-in AforroNet site at a page. */
class WebActivity : Activity() {
    private lateinit var web: WebView
    private var home = Int.MAX_VALUE // history index of the page we opened; back from there closes the screen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this).apply {
            visibility = android.view.View.INVISIBLE // the login steps run hidden; shown once the page is ready
            settings.setSupportMultipleWindows(true); settings.javaScriptCanOpenWindowsAutomatically = true
            webChromeClient = Chrome() // the site's alert()/confirm() dialogs and pop-up windows
            settings.useWideViewPort = true; settings.loadWithOverviewMode = true // desktop-only layout: fit to screen
            settings.builtInZoomControls = true; settings.displayZoomControls = false
        }
        val spinner = ProgressBar(this)
        setContentView(FrameLayout(this).apply {
            fitsSystemWindows = true // keep the page below the status bar
            addView(web)
            addView(spinner, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        })
        val parse = intent.getBooleanExtra("parse", false)
        val creds = Store.Creds(
            intent.getStringExtra("user")!!, intent.getStringExtra("pass")!!, intent.getStringExtra("nif")!!)
        Scraper(web, creds, intent.getStringExtra("target")!!, parse) { rows, info, err ->
            if (rows != null) {
                Store.applyImport(this, rows, info)
                setResult(RESULT_OK)
                web.postDelayed(::finish, 1500) // let the logout request go out
            } else if (err == null) {
                val reveal = {
                    web.webViewClient = WebViewClient()
                    home = web.copyBackForwardList().currentIndex
                    spinner.visibility = android.view.View.GONE; web.visibility = android.view.View.VISIBLE
                }
                val click = intent.getIntExtra("click", -1)
                if (click < 0) reveal() else openMessage(intent.getIntExtra("page", 0), click, reveal)
            } else {
                setResult(RESULT_CANCELED, Intent().putExtra("error", err).putExtra("auth", err == Scraper.AUTH_FAILED))
                finish()
            }
        }
        if (Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(0) { back() }
    }

    /** On the messages list: follows "next page" [page] times, clicks message [index], and reveals once it loads. */
    private fun openMessage(page: Int, index: Int, reveal: () -> Unit) {
        var left = page
        val step = { if (left-- > 0) web.evaluateJavascript(Scraper.MSG_NEXT_JS, null) else web.evaluateJavascript(Scraper.msgOpenJs(index), null) }
        web.postDelayed({ if (web.visibility != android.view.View.VISIBLE) reveal() }, 30_000) // show whatever loaded
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView, url: String) { if (left >= 0) step() else reveal() }
        }
        step()
    }

    private inner class Chrome : WebChromeClient() {
        // Messages open in a pop-up window: load its address in this WebView instead.
        override fun onCreateWindow(view: WebView, dialog: Boolean, userGesture: Boolean, resultMsg: Message): Boolean {
            val popup = WebView(this@WebActivity).apply {
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                        web.loadUrl(req.url.toString()); v.destroy(); return true
                    }
                }
            }
            (resultMsg.obj as WebView.WebViewTransport).webView = popup
            resultMsg.sendToTarget()
            return true
        }

        override fun onConsoleMessage(m: ConsoleMessage): Boolean {
            Log.w("AforroWeb", "${m.message()} @${m.sourceId()}:${m.lineNumber()}") // for diagnosing site changes
            return true
        }
    }

    // Going back past the opened page would replay the login steps, which just lands here again.
    private fun back() { if (web.copyBackForwardList().currentIndex > home) web.goBack() else finish() }

    @Deprecated("Pre-Android 13 path; 13+ uses OnBackInvokedCallback")
    override fun onBackPressed() = back()

    // back from the background with the lock on: close the logged-in site; the main screen behind asks to unlock
    override fun onStart() { super.onStart(); AppLock.started(); if (AppLock.away) finish() }
    override fun onStop() { super.onStop(); AppLock.stopped(this, isChangingConfigurations) }

    override fun onDestroy() { web.destroy(); super.onDestroy() }
}

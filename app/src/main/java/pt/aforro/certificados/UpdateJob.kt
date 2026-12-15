package pt.aforro.certificados

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.webkit.WebView

/**
 * Daily: warns of interest payments and maturities ahead ("payAlerts"), then a headless import that notifies when the
 * balance changed ("alerts"). An import missed while locked is retried soon after unlock.
 */
class UpdateJob : JobService() {
    private var web: WebView? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (Store.flag(this, "payAlerts")) runCatching { notifyAhead(this, java.time.LocalDate.now()) }
        if (!Store.flag(this, "alerts")) return false
        // the credentials key only works unlocked (Store.key); apps can't listen for unlock in the background, so poll
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked) { retry(this); return false }
        val creds = Store.creds(this) ?: return false
        if (Store.flag(this, "authFailed")) return false // don't hammer the login with bad credentials
        val w = WebView(applicationContext).also { web = it }
        Scraper(w, creds, Scraper.SALDO, true) { rows, info, err ->
            if (rows != null) Store.applyImport(this, rows, info).takeIf { it.isNotEmpty() }?.let { notifyChange(this, it) }
            if (err == Scraper.AUTH_FAILED) Store.setFlag(this, "authFailed", true)
            w.postDelayed({ w.destroy(); jobFinished(params, false) }, 3000) // let the logout request go out
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean { web?.destroy(); return true }

    companion object {
        private const val ID = 1
        private const val RETRY_ID = 2
        private const val CHANNEL = "changes"
        private val DMY = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")

        /** Runs while either alert setting is on. */
        fun schedule(c: Context) {
            val js = c.getSystemService(JobScheduler::class.java)
            if (!Store.flag(c, "alerts") && !Store.flag(c, "payAlerts")) { js.cancel(RETRY_ID); return js.cancel(ID) }
            js.schedule(JobInfo.Builder(ID, ComponentName(c, UpdateJob::class.java))
                .setPeriodic(24 * 3600_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true).build())
        }

        /** One-off re-check in ~15 min (a cheap lock test until the phone is unlocked). */
        private fun retry(c: Context) {
            c.getSystemService(JobScheduler::class.java).schedule(JobInfo.Builder(RETRY_ID, ComponentName(c, UpdateJob::class.java))
                .setMinimumLatency(15 * 60_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true).build())
        }

        /**
         * Payments in the next 2 days (the daily run time drifts) and maturities in the next 30, each notified once:
         * the last date notified is kept per kind.
         */
        fun notifyAhead(c: Context, today: java.time.LocalDate) {
            val rows = Store.subscriptions(c)
            val euribor = Store.euribor(c)?.rate ?: Euribor.forecast(Store.forecast(c), today)
            Certs.payments(rows, { euribor }, today).firstOrNull { it.first.isAfter(today) && !it.first.isAfter(today.plusDays(2)) }
                ?.takeIf { it.first.toString() > Store.text(c, "paidNotified").orEmpty() }?.let { (d, v) ->
                    notifyEvent(c, 2, "Pagamento de juros a ${d.format(DMY)}", "Estimativa: +${Certs.euro(v)} líquidos (IRS ${Certs.euro(Certs.tax(v))}).")
                    Store.setText(c, "paidNotified", d.toString())
                }
            Certs.agenda(rows, today).firstOrNull { it.title == "Fim do prazo" && !it.date.isAfter(today.plusDays(30)) }
                ?.takeIf { it.date.toString() > Store.text(c, "maturityNotified").orEmpty() }?.let { e ->
                    notifyEvent(c, 3, "Fim do prazo a ${e.date.format(DMY)}", e.text)
                    Store.setText(c, "maturityNotified", e.date.toString())
                }
        }

        private fun notifyEvent(c: Context, id: Int, title: String, text: String) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("events", "Juros e fim do prazo", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java).putExtra("screen", "agenda"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(id, Notification.Builder(c, "events").setSmallIcon(R.drawable.ic_cert)
                .setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true).build())
        }

        fun notifyChange(c: Context, moves: List<String>) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Alterações", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("screen", "moves"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(1, Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_cert)
                .setContentTitle(c.getString(R.string.app_name))
                .setContentText(c.getString(R.string.alert_body))
                .setStyle(Notification.BigTextStyle().bigText(c.getString(R.string.alert_body) + "\n" + moves.joinToString("\n")))
                .setNumber(Store.unread(c))
                .setContentIntent(open).setAutoCancel(true).build())
        }
    }
}

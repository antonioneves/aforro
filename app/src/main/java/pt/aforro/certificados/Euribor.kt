package pt.aforro.certificados

import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/** Latest 3-month Euribor. Network calls: run off the main thread. */
object Euribor {
    data class Quote(val rate: Double, val date: String, val source: String)

    data class Forecast(val points: List<Pair<LocalDate, Double>>, val source: String)

    /** Used until the first download: market-implied (futures, Sept 2026; swaps, Oct 2026). */
    val SNAPSHOT = Forecast(listOf(
        LocalDate.of(2026, 12, 1) to 2.97, LocalDate.of(2027, 6, 1) to 3.37,
        LocalDate.of(2027, 11, 1) to 3.54, LocalDate.of(2028, 11, 1) to 3.35,
    ), "futuros e swaps de set./out. 2026")

    /** Linear between the points, flat before the first and after the last. */
    fun forecast(f: Forecast, d: LocalDate): Double {
        val pts = f.points
        if (!d.isAfter(pts.first().first)) return pts.first().second
        val (b, i) = pts.withIndex().firstOrNull { it.value.first.isAfter(d) }?.let { it.value to it.index } ?: return pts.last().second
        val a = pts[i - 1]
        val t = java.time.temporal.ChronoUnit.DAYS.between(a.first, d).toDouble() / java.time.temporal.ChronoUnit.DAYS.between(a.first, b.first)
        return a.second + (b.second - a.second) * t
    }

    private const val DAILY = "https://www.euribor-rates.eu/en/current-euribor-rates/2/euribor-rate-3-months/"
    private const val ECB = "https://data-api.ecb.europa.eu/service/data/FM/M.U2.EUR.RT.MM.EURIBOR3MD_.HSTA?lastNObservations=1&format=csvdata"
    private const val ECB_HISTORY = "https://data-api.ecb.europa.eu/service/data/FM/M.U2.EUR.RT.MM.EURIBOR3MD_.HSTA?lastNObservations=120&format=csvdata"
    private const val FORECAST_URL = "https://longforecast.com/euribor-3m"

    fun latestForecast(): Forecast? = runCatching { parseForecast(get(FORECAST_URL)) }.getOrNull()

    /** Monthly 3M Euribor averages of the last 10 years (ECB), oldest first. */
    fun history(): List<Pair<LocalDate, Double>>? = runCatching { parseEcbSeries(get(ECB_HISTORY)) }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** longforecast.com's monthly table: a year row ("2027") then rows "Jan | low-high | rate | change". */
    fun parseForecast(html: String): Forecast? {
        val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        var year = 0
        val pts = Regex("<tr[^>]*>(.*?)</tr>", RegexOption.DOT_MATCHES_ALL).findAll(html).mapNotNull { m ->
            val t = m.groupValues[1].replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
            Regex("^(\\d{4})$").find(t)?.let { year = it.groupValues[1].toInt(); return@mapNotNull null }
            val r = Regex("^([A-Za-z]{3}) [0-9.]+-[0-9.]+ (-?[0-9.]+)").find(t) ?: return@mapNotNull null
            val mo = months.indexOf(r.groupValues[1].lowercase()) + 1
            if (year == 0 || mo == 0) null else LocalDate.of(year, mo, 1) to r.groupValues[2].toDouble()
        }.toList()
        return if (pts.size >= 3) Forecast(pts, "longforecast.com") else null
    }

    fun parseEcbSeries(csv: String): List<Pair<LocalDate, Double>> {
        val lines = csv.trim().lines()
        val split = { l: String -> l.split(Regex(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")).map { it.trim('"') } }
        val head = split(lines.first())
        val t = head.indexOf("TIME_PERIOD"); val v = head.indexOf("OBS_VALUE")
        return lines.drop(1).mapNotNull { l -> val r = split(l)
            val d = runCatching { LocalDate.parse(r[t] + "-01") }.getOrNull(); val x = r.getOrNull(v)?.toDoubleOrNull()
            if (d != null && x != null) d to x else null
        }.sortedBy { it.first }
    }

    /** Latest daily fixing; falls back to the ECB monthly average when the daily page can't be read. */
    fun latest(): Quote? = runCatching { parseDaily(get(DAILY)) }.getOrNull() ?: runCatching { parseEcb(get(ECB)) }.getOrNull()

    /** The page lists the most recent fixing first, as "dd/MM/yyyy</td><td ...>2.843 %". */
    fun parseDaily(html: String) = Regex("(\\d{1,2}/\\d{1,2}/\\d{4})</td>\\s*<td[^>]*>\\s*(-?[0-9.]+)\\s*%").find(html)
        ?.let { Quote(it.groupValues[2].toDouble(), it.groupValues[1], "euribor-rates.eu") }

    fun parseEcb(csv: String): Quote? {
        val lines = csv.trim().lines()
        if (lines.size < 2) return null
        val split = { l: String -> l.split(Regex(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")).map { it.trim('"') } }
        val head = split(lines[0])
        val row = split(lines.last())
        val v = row.getOrNull(head.indexOf("OBS_VALUE"))?.toDoubleOrNull() ?: return null
        return Quote(v, "média de " + row[head.indexOf("TIME_PERIOD")], "BCE")
    }

    private fun get(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = 10_000; readTimeout = 10_000
        setRequestProperty("User-Agent", "Mozilla/5.0")
        try { inputStream.bufferedReader().use { it.readText() } } finally { disconnect() }
    }
}

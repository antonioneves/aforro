package pt.aforro.certificados

import java.text.Normalizer
import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pure logic (no Android types) so it is unit-testable. A row is header -> cell text. */
object Certs {
    const val MANUAL = "_manual"

    data class Series(val name: String, val units: Double, val value: Double, val capital: Double) {
        val interest get() = value - capital
    }

    /**
     * One row per subscription from a daily-extract table: a header row, single-cell series rows ("CAF Série E"),
     * then rows whose first cell is the subscription date and last cell the current value.
     */
    fun subscriptionRows(table: List<List<String>>): List<Map<String, String>> = subscriptionRows(listOf(table))

    /** Several tables in page order: a table that continues the previous one (no series row of its own) keeps its series. */
    @JvmName("subscriptionRowsOfTables")
    fun subscriptionRows(tables: List<List<List<String>>>): List<Map<String, String>> {
        var series = ""
        var unitsAt = -1
        return tables.flatMap { table ->
        // a continuation table may have no header: it keeps the previous table's column positions
        table.firstOrNull { h -> h.size > 1 && h.any { "unidade" in plain(it) } }?.let { h -> unitsAt = h.indexOfFirst { "unidade" in plain(it) } }
        table.mapNotNull { r ->
            if (r.size == 1) { if ("serie" in plain(r[0])) series = r[0]; return@mapNotNull null }
            // no exact column-count check: the header may carry an extra (empty) cell
            if (r.size < 2 || parseDate(r[0]) == null || series.isEmpty()) return@mapNotNull null
            mapOf("Série" to series, "Data Subscrição" to r[0], "Valor" to r.last()) +
                (if (unitsAt > 0 && unitsAt < r.size - 1) mapOf("Unidades" to r[unitsAt]) else emptyMap())
        }
        }
    }

    /** IRS withheld on [net] interest (the 28% already taken off before it is credited). */
    fun tax(net: Double) = net / (1 - TAX) * TAX

    data class Line(val name: String, val points: List<Pair<LocalDate, Double>>, val total: Boolean = false)
    data class Snap(val t: Long, val series: Map<String, Double>)
    data class Event(val date: LocalDate, val title: String, val text: String)

    // --- table parsing ---------------------------------------------------------------------------

    /** First row is the header; data rows with the same width become rows. Totals rows are skipped. */
    fun tableToRows(table: List<List<String>>): List<Map<String, String>> {
        if (table.size < 2) return emptyList()
        val head = table[0].mapIndexed { i, h -> h.ifBlank { "Col${i + 1}" } }
        return table.drop(1)
            .filter { it.size == head.size && it.any(String::isNotBlank) && !plain(it[0]).startsWith("total") }
            .map { head.zip(it).toMap() }
    }

    /** "1.234,56 €" -> 1234.56 (Portuguese format); plain "1234.56" also works. */
    fun parseEuro(s: String): Double? {
        val n = s.replace(Regex("[^0-9,.-]"), "")
        return (if (',' in n) n.replace(".", "").replace(',', '.') else n).toDoubleOrNull()
    }

    fun parseDate(s: String): LocalDate? {
        val m = Regex("(\\d{1,4})[-/.](\\d{1,2})[-/.](\\d{1,4})").find(s) ?: return null
        val (a, b, c) = m.destructured
        return runCatching {
            if (a.length == 4) LocalDate.of(a.toInt(), b.toInt(), c.toInt()) else LocalDate.of(c.toInt(), b.toInt(), a.toInt())
        }.getOrNull()
    }

    /** The value column: a header with "valor", preferring the current/balance one over subscription/nominal. */
    fun valueKey(row: Map<String, String>): String? {
        val keys = row.keys.filter { "valor" in plain(it) }
        return keys.lastOrNull { k -> listOf("atual", "actual", "saldo").any { it in plain(k) } }
            ?: keys.lastOrNull { k -> listOf("subscri", "nominal", "inicial").none { it in plain(k) } }
            ?: keys.lastOrNull()
    }

    private fun key(r: Map<String, String>, vararg words: String) = r.keys.firstOrNull { k -> words.any { it in plain(k) } }

    fun seriesName(r: Map<String, String>) = key(r, "serie")?.let { r.getValue(it).trim() }?.ifBlank { null } ?: "—"
    fun units(r: Map<String, String>) = key(r, "unidade", "quantidade")?.let { parseEuro(r.getValue(it)) } ?: 0.0
    fun value(r: Map<String, String>) = valueKey(r)?.let { parseEuro(r.getValue(it)) } ?: 0.0
    fun date(r: Map<String, String>) = key(r, "data")?.let { parseDate(r.getValue(it)) }

    // shortcut: capital = units × 1 € (true for Séries E/F); older series differ — uses a capital column when the site has one.
    fun capital(r: Map<String, String>): Double {
        val k = r.keys.firstOrNull { k -> plain(k).let { "data" !in it && ("capital" in it || ("subscri" in it && "valor" in it)) } }
        return k?.let { parseEuro(r.getValue(it)) } ?: units(r)
    }

    fun label(name: String) = if (name.length <= 2) "Série $name" else name

    // --- summaries -------------------------------------------------------------------------------

    fun series(rows: List<Map<String, String>>) = rows.groupBy(::seriesName).map { (n, rs) ->
        Series(n, rs.sumOf(::units), rs.sumOf(::value), rs.sumOf(::capital))
    }.sortedBy { it.name }

    fun total(rows: List<Map<String, String>>) = rows.sumOf(::value)
    fun totalCapital(rows: List<Map<String, String>>) = rows.sumOf(::capital)

    /**
     * Net interest credited over time: each subscription's growth from its capital to today's value, spread evenly
     * (geometrically) over the quarterly capitalisations since its date. Null when the rows have no dates.
     * shortcut: equal growth per quarter, not each quarter's real rate; upgrade once the monthly extracts are parsed.
     */
    fun interestLines(rows: List<Map<String, String>>, today: LocalDate): List<Line>? {
        val credits = rows.flatMap { r ->
            val d = date(r) ?: return@flatMap emptyList()
            val cap = capital(r); val q = (ChronoUnit.MONTHS.between(d, today) / 3).toInt()
            if (cap <= 0 || q == 0 || value(r) <= cap) return@flatMap emptyList()
            val g = Math.pow(value(r) / cap, 1.0 / q)
            (1..q).map { k -> Triple(seriesName(r), d.plusMonths(3L * k), cap * Math.pow(g, k - 1.0) * (g - 1)) }
        }
        if (credits.isEmpty()) return null
        val start = rows.mapNotNull(::date).min()
        fun cumulative(items: List<Triple<String, LocalDate, Double>>): List<Pair<LocalDate, Double>> {
            var s = 0.0
            return listOf(start to 0.0) + items.sortedBy { it.second }.map { s += it.third; it.second to s } + (today to s)
        }
        val bySeries = credits.groupBy { it.first }
        return (if (bySeries.size > 1) bySeries.toSortedMap().map { (n, l) -> Line(label(n), cumulative(l)) } else emptyList()) +
            Line("Total", cumulative(credits), total = true)
    }

    /** Value over time from past imports; used when there are no subscription dates. */
    fun historyLines(snaps: List<Snap>): List<Line>? {
        fun day(t: Long) = LocalDate.ofEpochDay(t / 86_400_000)
        val history = snaps.associateBy { day(it.t) }.values.toList() // last import of each day
        if (history.size < 2) return null
        val names = history.flatMap { it.series.keys }.toSortedSet()
        return names.map { n -> Line(label(n), history.map { day(it.t) to (it.series[n] ?: 0.0) }) } +
            Line("Total", history.map { day(it.t) to it.series.values.sum() }, total = true)
    }

    fun snap(t: Long, rows: List<Map<String, String>>) = Snap(t, series(rows).associate { it.name to it.value })

    /** Human-readable differences between two imports. */
    fun movements(old: List<Series>, new: List<Series>): List<String> {
        val o = old.associateBy { it.name }
        val n = new.associateBy { it.name }
        return (o.keys + n.keys).sorted().mapNotNull { name ->
            val du = (n[name]?.units ?: 0.0) - (o[name]?.units ?: 0.0)
            val dv = (n[name]?.value ?: 0.0) - (o[name]?.value ?: 0.0)
            when {
                Math.abs(du) > 1e-6 -> "${label(name)}: ${signed(du, number(Math.abs(du)))} unidades"
                Math.abs(dv) > 0.005 -> "${label(name)}: juros ${signed(dv, euro(Math.abs(dv)))}"
                else -> null
            }
        }
    }

    // --- agenda ----------------------------------------------------------------------------------

    private val ptMonth = DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("pt-PT"))
    private val dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    /** Monthly rate updates, each subscription's next quarterly capitalization and its maturity (E: 10 y, F: 15 y). */
    fun agenda(rows: List<Map<String, String>>, today: LocalDate): List<Event> {
        val events = mutableListOf<Event>()
        var m = today.withDayOfMonth(1).let { if (it.isBefore(today)) it.plusMonths(1) else it }
        repeat(3) {
            events += Event(m, "Taxa de juro", "Taxa aplicável em ${m.format(ptMonth)} para novas emissões e atualização trimestral.")
            m = m.plusMonths(1)
        }
        rows.forEach { r ->
            val d = date(r) ?: return@forEach
            val s = label(seriesName(r))
            var q = 1L // count quarters from the subscription date: chained plusMonths drifts (31/01 → 30/04 → 30/07)
            while (d.plusMonths(3 * q).isBefore(today)) q++
            val cap = d.plusMonths(3 * q)
            events += Event(cap, "Capitalização de juros", "$s — subscrição de ${d.format(dmy)}")
            val years = when (seriesName(r).uppercase().removePrefix("SÉRIE ").removePrefix("SERIE ")) { "E" -> 10L; "F" -> 15L; else -> 0L }
            if (years > 0 && !d.plusYears(years).isBefore(today))
                events += Event(d.plusYears(years), "Fim do prazo", "$s — subscrição de ${d.format(dmy)}")
        }
        return events.sortedBy { it.date }
    }

    // --- simulação --------------------------------------------------------------------------------

    /** IRS withheld on each interest payment; only the net interest is capitalized. */
    const val TAX = 0.28

    /** Term in years; base rate = Euribor 3M + spread, within [0, cap] (%); loyalty premium (pp) by year of the subscription, 1-based. */
    data class Rules(val years: Int, val spread: Double, val cap: Double, val premium: (Int) -> Double)

    /** Série D: Portaria 17-B/2015 (same terms as E). Série E: Portaria 329-A/2017. Série F: Portaria 149-A/2023. Older series have all matured. */
    fun rules(series: String) = when (seriesLetter(series)) {
        "d", "e" -> Rules(10, 1.0, 3.5) { y -> when (y) { 1 -> 0.0; in 2..5 -> 0.5; else -> 1.0 } }
        "f" -> Rules(15, 0.0, 2.5) { y -> when (y) { 1 -> 0.0; in 2..5 -> 0.25; in 6..9 -> 0.5; in 10..11 -> 1.0; in 12..13 -> 1.5; else -> 1.75 } }
        else -> null
    }

    /** "E", "Série E", "CA Série E", "Certificados de Aforro - Série F (CA)" → the series letter. */
    fun seriesLetter(series: String): String? {
        val p = plain(series)
        return Regex("serie\\s*([a-z])\\b").find(p)?.groupValues?.get(1) ?: p.takeIf { it.length == 1 }
    }

    /** "+0,500% do 2.º ao 5.º ano, +1,000% do 6.º ao 10.º ano" */
    fun premiumText(r: Rules) = (1..r.years).groupBy(r.premium).filterKeys { it > 0 }.entries.joinToString(", ") { (p, ys) ->
        "+${rate3(p)} " + if (ys.size == 1) "no ${ys[0]}.º ano" else "do ${ys.first()}.º ao ${ys.last()}.º ano"
    }

    fun baseRate(r: Rules, euribor: Double) = (euribor + r.spread).coerceIn(0.0, r.cap)
    fun rate(r: Rules, euribor: Double, year: Int) = baseRate(r, euribor) + r.premium(year)

    /** Average annual net rate since subscription, money-weighted: the r where Σ capital·(1+r)^years = Σ current value. */
    fun averageRate(rows: List<Map<String, String>>, today: LocalDate): Double? {
        val xs = rows.mapNotNull { r ->
            val d = date(r) ?: return@mapNotNull null
            val years = ChronoUnit.DAYS.between(d, today) / 365.25
            Triple(capital(r), value(r), years).takeIf { it.first > 0 && years > 0 }
        }
        if (xs.isEmpty()) return null
        val target = xs.sumOf { it.second }
        var lo = -0.5; var hi = 1.0
        repeat(60) { val mid = (lo + hi) / 2; if (xs.sumOf { (c, _, t) -> c * Math.pow(1 + mid, t) } < target) lo = mid else hi = mid }
        return (lo + hi) / 2
    }

    /** Gross rate (%) for the current quarter: each subscription's base rate + its loyalty premium, weighted by value. */
    fun currentRate(rows: List<Map<String, String>>, euribor: Double, today: LocalDate): Double? {
        val xs = rows.mapNotNull { r ->
            val rules = rules(seriesName(r)) ?: return@mapNotNull null
            val d = date(r) ?: return@mapNotNull null
            val year = (ChronoUnit.YEARS.between(d, today) + 1).toInt().coerceIn(1, rules.years)
            value(r) to rate(rules, euribor, year)
        }
        val w = xs.sumOf { it.first }
        return if (w > 0) xs.sumOf { it.first * it.second } / w else null
    }

    /**
     * One subscription's value from [today] to [until] with Euribor given by date: each quarterly anniversary adds the net interest
     * at the rate of that quarter; after maturity the value stays as repaid. Null for series without known rules.
     */
    fun project(row: Map<String, String>, euribor: (LocalDate) -> Double, today: LocalDate, until: LocalDate): List<Pair<LocalDate, Double>>? {
        val rules = rules(seriesName(row)) ?: return null
        val subscribed = date(row)
        // shortcut: without a subscription date, quarters count from today and no premium applies; dates come from the import or manual entry.
        val origin = subscribed ?: today
        val end = minOf(until, origin.plusYears(rules.years.toLong()))
        var v = value(row)
        val pts = mutableListOf(today to v)
        var q = 1
        while (true) {
            val due = origin.plusMonths(3L * q)
            if (due.isAfter(end)) break
            if (due.isAfter(today)) {
                val year = if (subscribed == null) 1 else (q - 1) / 4 + 1
                v += v * rate(rules, euribor(due.minusMonths(3)), year) / 100 / 4 * (1 - TAX) // the quarter's rate is set at its start
                pts += due to v
            }
            q++
        }
        if (pts.last().first.isBefore(until)) pts += until to v
        return pts
    }

    /** One subscription in the simulation: where it stands today and where it ends at the horizon (or at maturity). */
    data class Sub(
        val series: String, val date: LocalDate, val value: Double, val year: Int, val years: Int, val rate: Double, val premium: Double,
        val maturity: LocalDate, val end: Double, val nextPremium: Pair<LocalDate, Double>?,
        val nextPayment: Pair<LocalDate, Double>?, // date and net interest
        val capital: Double = 0.0,
    )

    fun subscriptions(rows: List<Map<String, String>>, euribor: (LocalDate) -> Double, today: LocalDate, until: LocalDate): List<Sub> = rows.mapNotNull { r ->
        val rules = rules(seriesName(r)) ?: return@mapNotNull null
        val d = date(r) ?: return@mapNotNull null
        val year = (ChronoUnit.YEARS.between(d, today) + 1).toInt().coerceIn(1, rules.years)
        val next = (year + 1..rules.years).firstOrNull { rules.premium(it) != rules.premium(year) }?.let { d.plusYears(it - 1L) to rules.premium(it) }
        Sub(seriesName(r), d, value(r), year, rules.years, rate(rules, euribor(today), year), rules.premium(year),
            d.plusYears(rules.years.toLong()), project(r, euribor, today, until)!!.last().second, next,
            payments(listOf(r), euribor, today).firstOrNull()?.let { it.first to it.second }, capital(r))
    }.sortedBy { it.date }

    /** Net interest per payment date, with the subscription dates paying that day. */
    fun payments(rows: List<Map<String, String>>, euribor: (LocalDate) -> Double, today: LocalDate): List<Triple<LocalDate, Double, List<LocalDate?>>> =
        rows.flatMap { r -> project(r, euribor, today, today.plusYears(16)).orEmpty().zipWithNext { a, b -> Triple(b.first, b.second - a.second, date(r)) } }
            .filter { it.second > 0 }.groupBy { it.first }.map { (d, xs) -> Triple(d, xs.sumOf { it.second }, xs.map { it.third }) }.sortedBy { it.first }

    /** A calendar year's net interest, its IRS, and the gross rate it means on the value at the start of the year (%). */
    data class YearInterest(val year: Int, val net: Double, val tax: Double, val rate: Double)

    /** This year or a later one: credited so far (estimated as in [interestLines]) plus the payments due that year. */
    fun yearInterest(rows: List<Map<String, String>>, euribor: Double, today: LocalDate, year: Int = today.year): YearInterest? {
        val pts = interestLines(rows, today)?.last()?.points ?: return null
        val paid = if (year != today.year) 0.0 else pts.last().second - (pts.lastOrNull { it.first.year < today.year }?.second ?: 0.0)
        val pays = payments(rows, { euribor }, today)
        val net = paid + pays.filter { it.first.year == year }.sumOf { it.second }
        val start = total(rows) - paid + pays.filter { it.first.year < year }.sumOf { it.second }
        return YearInterest(year, net, tax(net), if (start > 0) tax(net) / TAX / start * 100 else 0.0) // gross = net + tax
    }

    data class Projection(val total: Double, val series: List<Pair<String, Double>>, val lines: List<Line>)

    fun simulate(rows: List<Map<String, String>>, euribor: (LocalDate) -> Double, today: LocalDate, until: LocalDate): Projection {
        val paths = rows.map { r -> seriesName(r) to (project(r, euribor, today, until) ?: listOf(today to value(r), until to value(r))) }
        fun at(p: List<Pair<LocalDate, Double>>, d: LocalDate) = p.last { !it.first.isAfter(d) }.second
        val dates = paths.flatMap { (_, p) -> p.map { it.first } }.toSortedSet().toList()
        fun line(name: String, ps: List<List<Pair<LocalDate, Double>>>, total: Boolean = false) =
            Line(name, dates.map { d -> d to ps.sumOf { at(it, d) } }, total)
        val bySeries = paths.groupBy({ it.first }, { it.second }).toSortedMap()
        val lines = bySeries.map { (n, ps) -> line(label(n), ps) } + line("Total", paths.map { it.second }, true)
        return Projection(lines.last().points.last().second, bySeries.map { (n, ps) -> n to ps.sumOf { it.last().second } }, lines)
    }

    // --- formatting ------------------------------------------------------------------------------

    private val pt = Locale.forLanguageTag("pt-PT")
    fun euro(d: Double): String = NumberFormat.getCurrencyInstance(pt).format(d)
    fun number(d: Double): String = NumberFormat.getNumberInstance(pt).format(d)
    fun rate3(d: Double): String = String.format(pt, "%.3f%%", d)
    fun pct(d: Double): String = (if (d >= 0) "+" else "") + String.format(pt, "%.2f%%", d * 100)
    fun compactEuro(d: Double) = if (d >= 1000) "${number(Math.round(d / 1000.0).toDouble())} k€" else "${number(Math.round(d).toDouble())} €"
    private fun signed(d: Double, s: String) = (if (d >= 0) "+" else "−") + s

    fun plain(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()
}

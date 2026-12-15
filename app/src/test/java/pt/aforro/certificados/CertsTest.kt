package pt.aforro.certificados

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CertsTest {
    private fun demoRows(): List<Map<String, String>> = listOf(
        Triple("E", "15/11/2022", 20000), Triple("E", "10/01/2023", 40000), Triple("E", "02/05/2023", 50000),
        Triple("F", "20/07/2024", 2500), Triple("F", "12/02/2025", 3000),
    ).map { (s, d, u) ->
        val growth = if (s == "E") 1.072 else 1.031
        mapOf("Série" to s, "Data Subscrição" to d, "Unidades" to Certs.number(u.toDouble()), "Valor Atual" to Certs.euro(u * growth))
    }

    @Test fun parsesPortugueseNumbersAndDates() {
        assertEquals(1234.56, Certs.parseEuro("1.234,56 €")!!, 1e-9)
        assertEquals(10.5, Certs.parseEuro("10.5")!!, 1e-9)
        assertNull(Certs.parseEuro("—"))
        assertEquals(LocalDate.of(2023, 5, 2), Certs.parseDate("02/05/2023"))
        assertEquals(LocalDate.of(2023, 5, 2), Certs.parseDate("2023-05-02"))
        assertNull(Certs.parseDate("31/02/2023"))
    }

    @Test fun tableToRowsSkipsTotalsAndOddRows() {
        val rows = Certs.tableToRows(listOf(
            listOf("Série", "Unidades", "Valor Atual"),
            listOf("E", "1000", "1.050,25 €"),
            listOf("F", "500", "510,00 €"),
            listOf("lone cell"),
            listOf("Total", "", "1.560,25 €"),
        ))
        assertEquals(2, rows.size)
        assertEquals("E", rows[0]["Série"])
        assertEquals(1560.25, Certs.total(rows), 1e-9)
        assertEquals(1500.0, Certs.totalCapital(rows), 1e-9)
    }

    @Test fun readsAforroNetDetailRows() {
        val rows = Certs.tableToRows(listOf(
            listOf("Série", "Data Subscr.", "Subscrição nº", "Valor Unitário", "Unidades", "Valor"),
            listOf("E", "15-11-2022", "111", "1,072", "20.000,00", "21.440,00"),
        ))
        val r = rows.single()
        assertEquals("E", Certs.seriesName(r))
        assertEquals(21440.0, Certs.value(r), 1e-9)
        assertEquals(20000.0, Certs.units(r), 1e-9)
        assertEquals(LocalDate.of(2022, 11, 15), Certs.date(r))
    }

    @Test fun averageAndCurrentRates() {
        val today = LocalDate.of(2026, 12, 14)
        val rows = listOf(
            mapOf("Série" to "E", "Data" to "14/12/2024", "Unidades" to "1000", "Valor" to "1.050,00"),
            mapOf("Série" to "E", "Data" to "14/06/2026", "Unidades" to "1000", "Valor" to "1.000,00"),
        )
        // 2 years at r and 0.5 years at r must grow 2000 to 2050
        val r = Certs.averageRate(rows, today)!!
        assertEquals(2050.0, 1000 * Math.pow(1 + r, 730 / 365.25) + 1000 * Math.pow(1 + r, 183 / 365.25), 1e-6)
        // year 3 → 3.5 + 0.5; year 1 → 3.5; weighted by value
        assertEquals((1050 * 4.0 + 1000 * 3.5) / 2050, Certs.currentRate(rows, 2.8, today)!!, 1e-9)
        assertNull(Certs.currentRate(listOf(mapOf("Série" to "B", "Valor" to "1")), 2.8, today))
    }

    @Test fun prefersCurrentValueOverSubscriptionValue() {
        val row = mapOf("Série" to "E", "Valor Subscrição" to "1.000,00", "Valor Atual" to "1.100,00")
        assertEquals("Valor Atual", Certs.valueKey(row))
        assertEquals(1000.0, Certs.capital(row), 1e-9)
        assertEquals("Valor", Certs.valueKey(mapOf("Valor" to "5")))
    }

    @Test fun seriesAndMovements() {
        val old = Certs.series(demoRows())
        val e = old.first { it.name == "E" }
        assertEquals(110000.0, e.units, 1e-9)
        val new = old.map { if (it.name == "F") it.copy(units = it.units + 100, value = it.value + 100) else if (it.name == "E") it.copy(value = it.value + 12.5) else it }
        val moves = Certs.movements(old, new)
        assertEquals(2, moves.size)
        assertTrue(moves[0], moves[0].startsWith("Série E: juros +"))
        assertTrue(moves[1], moves[1].startsWith("Série F: +100 unidades"))
        assertTrue(Certs.movements(old, old).isEmpty())
    }

    @Test fun newSeriesFSubscription() {
        val today = LocalDate.of(2026, 12, 14)
        val row = mapOf("Série" to "F", "Data Subscrição" to "14/12/2026", "Valor" to 10000.0.toString())
        val pts = Certs.project(row, { 2.843 }, today, today.plusYears(1))!!
        // year 1: base capped at 2,5%, no premium; 4 quarters net of 28% IRS
        assertEquals(10000 * Math.pow(1 + 2.5 / 100 / 4 * 0.72, 4.0), pts.last().second, 1e-6)
    }

    @Test fun premiumSchedules() {
        assertEquals("+0,500% do 2.º ao 5.º ano, +1,000% do 6.º ao 10.º ano", Certs.premiumText(Certs.rules("D")!!))
        assertEquals(Certs.premiumText(Certs.rules("D")!!), Certs.premiumText(Certs.rules("E")!!))
        assertEquals("+0,250% do 2.º ao 5.º ano, +0,500% do 6.º ao 9.º ano, +1,000% do 10.º ao 11.º ano, +1,500% do 12.º ao 13.º ano, +1,750% do 14.º ao 15.º ano",
            Certs.premiumText(Certs.rules("F")!!))
    }

    @Test fun seriesNamesFromBothTablesMatch() =
        assertEquals(Certs.seriesLetter("Certificados de Aforro Série E"), Certs.seriesLetter("CAF Série E"))

    @Test fun interestLinesReachTodaysInterest() {
        val today = LocalDate.of(2025, 6, 1)
        val rows = demoRows()
        val lines = Certs.interestLines(rows, today)!!
        val total = lines.last()
        assertTrue(total.total)
        assertEquals(3, lines.size) // E, F, Total
        assertEquals(0.0, total.points.first().second, 1e-9)
        assertEquals(Certs.total(rows) - Certs.totalCapital(rows), total.points.last().second, 1e-6)
        assertTrue(total.points.zipWithNext().all { (a, b) -> b.second >= a.second })
        assertNull(Certs.interestLines(listOf(mapOf("Série" to "E", "Valor" to "1")), today))
        val year = Certs.yearInterest(rows, 2.0, today)!!
        assertTrue(year.net > 0 && year.net < Certs.total(rows) - Certs.totalCapital(rows))
        assertEquals(year.net / 0.72 * 0.28, year.tax, 1e-9)
        val next = Certs.yearInterest(rows, 2.0, today, 2026)!!
        assertTrue(next.rate in 2.0..4.5) // gross yearly rate, Euribor 2% + spread + premiums
    }

    @Test fun agendaHasRatesCapitalizationsAndMaturities() {
        val today = LocalDate.of(2025, 6, 15)
        val rows = listOf(mapOf("Série" to "E", "Data Subscrição" to "10/01/2023", "Unidades" to "1"))
        val ev = Certs.agenda(rows, today)
        assertEquals(LocalDate.of(2025, 7, 1), ev.first().date)
        assertTrue(ev.any { it.title == "Capitalização de juros" && it.date == LocalDate.of(2025, 7, 10) })
        assertTrue(ev.any { it.title == "Fim do prazo" && it.date == LocalDate.of(2033, 1, 10) })
        assertTrue(ev.zipWithNext().all { (a, b) -> !a.date.isAfter(b.date) })
    }

    @Test fun historyNeedsTwoDays() {
        val day = 86_400_000L
        val snap = { t: Long, v: Double -> Certs.Snap(t, mapOf("E" to v)) }
        assertNull(Certs.historyLines(listOf(snap(10 * day, 1.0), snap(10 * day + 1000, 2.0))))
        val lines = Certs.historyLines(listOf(snap(10 * day, 1.0), snap(10 * day + 1000, 2.0), snap(11 * day, 3.0)))!!
        assertEquals(listOf(2.0, 3.0), lines.last().points.map { it.second })
    }

    @Test fun rulesFollowThePortarias() {
        val e = Certs.rules("Série E")!!
        val f = Certs.rules("F")!!
        assertEquals(3.5, Certs.rate(e, 3.0, 1), 1e-9) // 3 + 1 capped at 3.5
        assertEquals(4.5, Certs.rate(e, 3.0, 6), 1e-9)
        assertEquals(2.5, Certs.rate(f, 2.843, 1), 1e-9) // capped at 2.5
        assertEquals(2.0 + 1.75, Certs.rate(f, 2.0, 15), 1e-9)
        assertEquals(0.25, Certs.rate(f, -0.5, 2), 1e-9) // base floored at 0
        assertNull(Certs.rules("C")) // matured by 2025
        for (n in listOf("Série F", "CA Série F", "Certificados de Aforro - Série F (CA)", "SERIE F", "f")) assertEquals(n, 15, Certs.rules(n)?.years)
        assertNull(Certs.rules("Certificados do Tesouro"))
    }

    @Test fun projectsQuarterlyNetInterest() {
        val row = mapOf("Série" to "F", "Data Subscrição" to "10/01/2025", "Valor Atual" to "1.000,00")
        val pts = Certs.project(row, { 2.0 }, LocalDate.of(2026, 12, 14), LocalDate.of(2027, 12, 14))!!
        // 4 payments (10/01, 10/04, 10/07, 10/10/2027), all in years 2–3: 2.0 + 0.25
        assertEquals(LocalDate.of(2027, 1, 10), pts[1].first)
        assertEquals(1000 * Math.pow(1 + 0.0225 / 4 * 0.72, 4.0), pts.last().second, 1e-6)
        assertEquals(LocalDate.of(2027, 12, 14), pts.last().first)
    }

    @Test fun stopsAtMaturity() {
        val row = mapOf("Série" to "E", "Data Subscrição" to "20/12/2016", "Valor Atual" to "100")
        val pts = Certs.project(row, { 2.0 }, LocalDate.of(2026, 12, 14), LocalDate.of(2030, 1, 1))!!
        assertEquals(100 * (1 + 0.04 / 4 * 0.72), pts.last().second, 1e-9) // only the 20/12/2026 payment, year 10: 3% + 1%
        val sim = Certs.simulate(listOf(row, mapOf("Série" to "B", "Valor" to "50")), { 2.0 }, LocalDate.of(2026, 12, 14), LocalDate.of(2030, 1, 1))
        assertEquals(pts.last().second + 50, sim.total, 1e-9)
    }

    @Test fun subscriptionDetail() {
        val row = mapOf("Série" to "CAF Série E", "Data Subscrição" to "07/08/2022", "Valor" to "3.350,40")
        val x = Certs.subscriptions(listOf(row), { 2.0 }, LocalDate.of(2026, 12, 14), LocalDate.of(2040, 1, 1)).single()
        assertEquals(5, x.year) // 4 full years since 07/08/2022
        assertEquals(3.0 + 0.5, x.rate, 1e-9)
        assertEquals(LocalDate.of(2027, 8, 7) to 1.0, x.nextPremium) // year 6 starts
        assertEquals(LocalDate.of(2027, 2, 7), x.nextPayment?.first)
        assertEquals(LocalDate.of(2032, 8, 7), x.maturity)
        assertEquals(Certs.project(row, { 2.0 }, LocalDate.of(2026, 12, 14), LocalDate.of(2040, 1, 1))!!.last().second, x.end, 1e-9)
    }

    @Test fun paymentsSumSubscriptionsByDate() {
        val a = mapOf("Série" to "E", "Data Subscrição" to "12/01/2023", "Valor" to "1000")
        val b = mapOf("Série" to "E", "Data Subscrição" to "12/04/2023", "Valor" to "2000") // same day of the quarter as a
        val p = Certs.payments(listOf(a, b), { 3.0 }, LocalDate.of(2026, 12, 14))
        assertEquals(LocalDate.of(2027, 1, 12), p.first().first)
        assertEquals(3000 * (3.5 + 0.5) / 100 / 4 * 0.72, p.first().second, 1e-9) // both in year 4
        assertEquals(LocalDate.of(2033, 4, 12), p.last().first) // b's maturity
        assertEquals(2, p.first().third.size)
    }

    @Test fun subscriptionsFromDailyExtract() {
        val rows = Certs.subscriptionRows(listOf(
            listOf("Data Subscrição", "Subscrição nº", "Valor Unitário", "Unidades", "Valor", ""),
            listOf("CAF Série E"),
            listOf("07-08-2022", "100000001", "1,11680", "3 000", "3 350,40"),
            listOf("22-03-2023", "100000002", "1,10246", "5 000", "5 512,30"),
            listOf("Total", "", "", "8 000", "8 862,70"),
        ))
        assertEquals(2, rows.size)
        assertEquals(LocalDate.of(2023, 3, 22), Certs.date(rows[1]))
        assertEquals(5512.30, Certs.value(rows[1]), 1e-9)
        assertEquals(5000.0, Certs.capital(rows[1]), 1e-9)
        val p = Certs.payments(rows, { 3.0 }, LocalDate.of(2026, 12, 14))
        assertEquals(listOf(LocalDate.of(2026, 12, 22), LocalDate.of(2027, 2, 7)), p.take(2).map { it.first }) // each on its own quarter
    }

    @Test fun subscriptionsContinueAcrossSplitTables() {
        val rows = Certs.subscriptionRows(listOf(
            listOf(listOf("Data Subscrição", "Subscrição nº", "Valor Unitário", "Unidades", "Valor"), listOf("CAF Série E"),
                listOf("07-08-2022", "100000001", "1,11680", "3 000", "3 350,40")),
            listOf(listOf("29-04-2023", "100000003", "1,10000", "3 000", "3 300,00"), listOf("Total", "", "", "6 000", "6 650,40")),
        ))
        assertEquals(listOf(3000.0, 3000.0), rows.map(Certs::capital))
        assertEquals("CAF Série E", rows[1]["Série"])
    }

    @Test fun forecastInterpolates() {
        val f = Euribor.SNAPSHOT
        assertEquals(2.97, Euribor.forecast(f, LocalDate.of(2026, 1, 1)), 1e-9)
        assertEquals((2.97 + 3.37) / 2, Euribor.forecast(f, LocalDate.of(2026, 12, 1).plusDays(91)), 1e-2)
        assertEquals(3.35, Euribor.forecast(f, LocalDate.of(2035, 1, 1)), 1e-9)
    }

    @Test fun parsesForecastAndHistory() {
        val row = { m: String, rng: String, r: String -> "<tr><td>$m</td><td>$rng</td><td><b>$r</b></td><td>0.1</td></tr>" }
        val html = "<table><tr><th>Month</th><th>Low-High,%</th><th>Rate,%</th></tr><tr><td colspan=4>2026</td></tr>" + row("Dec", "2.702-3.131", "2.891") +
            "<tr><td>2027</td></tr>\n" + row("Jan", "2.666-3.127", "2.940") + row("Feb", "2.880-3.248", "3.064") + "</table>"
        val f = Euribor.parseForecast(html)!!
        assertEquals(listOf(LocalDate.of(2026, 12, 1) to 2.891, LocalDate.of(2027, 1, 1) to 2.94, LocalDate.of(2027, 2, 1) to 3.064), f.points)
        val h = Euribor.parseEcbSeries("KEY,TITLE,TIME_PERIOD,OBS_VALUE\nA,\"x, y\",2026-11,2.78\nA,\"x, y\",2026-10,-0.5\n")
        assertEquals(listOf(LocalDate.of(2026, 10, 1) to -0.5, LocalDate.of(2026, 11, 1) to 2.78), h)
        assertEquals(28.0, Certs.tax(72.0), 1e-9)
    }

    @Test fun parsesEuriborSources() {
        val q = Euribor.parseDaily("<tr><td>11/12/2026</td><td class=\"text-right\">2.843 %</td></tr><tr><td>10/12/2026</td><td>2.812 %</td>")!!
        assertEquals(2.843, q.rate, 1e-9)
        assertEquals("11/12/2026", q.date)
        val ecb = Euribor.parseEcb("KEY,FREQ,TITLE,TIME_PERIOD,OBS_VALUE\nFM.M,M,\"Euribor 3-month, average\",2026-11,2.7874762")!!
        assertEquals(2.7874762, ecb.rate, 1e-9)
        assertEquals("média de 2026-11", ecb.date)
    }
}

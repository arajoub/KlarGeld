package com.ahmad.finanzguru.data

import java.time.LocalDate
import java.time.YearMonth

/**
 * Clearly-labelled SAMPLE data (isSample = true on every row), generated
 * relative to today — previous month + current month — so the overview,
 * budgets and contract detection always have something current to show,
 * whenever the sample is (re-)added. It can be deleted on its own from
 * Settings or the overview banner, without touching real data.
 */
object SampleData {

    fun transactions(firstId: Long, today: LocalDate = LocalDate.now()): List<Transaction> {
        var nextId = firstId
        val currentMonth = YearMonth.from(today)
        val previousMonth = currentMonth.minusMonths(1)

        fun dateIn(month: YearMonth, day: Int): LocalDate {
            var date = month.atDay(minOf(day, month.lengthOfMonth()))
            if (date.isAfter(today)) date = today
            return date
        }

        fun tx(month: YearMonth, day: Int, title: String, euros: Double): Transaction {
            val cents = Math.round(euros * 100)
            return Transaction(
                id = nextId++,
                date = dateIn(month, day),
                title = title,
                amountCents = cents,
                category = categorise(title, cents),
                isSample = true,
            )
        }

        return listOf(
            // Previous month
            tx(previousMonth, 1, "Miete Wohnung Berlin", -850.00),
            tx(previousMonth, 3, "REWE Markt Berlin", -64.32),
            tx(previousMonth, 5, "Netflix.com", -12.99),
            tx(previousMonth, 7, "Allianz Versicherung Hausrat", -18.40),
            tx(previousMonth, 10, "Telekom Deutschland Mobilfunk", -29.99),
            tx(previousMonth, 12, "Aldi Süd", -38.75),
            tx(previousMonth, 15, "FitX Fitnessstudio", -24.90),
            tx(previousMonth, 18, "DB Vertrieb Deutschlandticket", -58.00),
            tx(previousMonth, 20, "Stadtwerke Strom Abschlag", -74.00),
            tx(previousMonth, 28, "Gehalt Arbeitgeber GmbH", 2650.00),
            // Current month
            tx(currentMonth, 1, "Miete Wohnung Berlin", -850.00),
            tx(currentMonth, 2, "Edeka Center", -52.18),
            tx(currentMonth, 5, "Netflix.com", -12.99),
            tx(currentMonth, 7, "Allianz Versicherung Hausrat", -18.40),
            tx(currentMonth, 9, "Lidl Filiale", -41.26),
            tx(currentMonth, 10, "Telekom Deutschland Mobilfunk", -29.99),
            tx(currentMonth, 12, "Amazon.de Bestellung", -39.99),
            tx(currentMonth, 14, "Lieferando Restaurant", -27.50),
            tx(currentMonth, 15, "FitX Fitnessstudio", -24.90),
            tx(currentMonth, 16, "dm drogerie markt", -16.85),
            tx(currentMonth, 18, "DB Vertrieb Deutschlandticket", -58.00),
            tx(currentMonth, 20, "Stadtwerke Strom Abschlag", -74.00),
            tx(currentMonth, 28, "Gehalt Arbeitgeber GmbH", 2650.00),
        ).sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
    }
}

package com.ahmad.finanzguru.data

import java.time.LocalDate

/**
 * Clearly-labelled SAMPLE data for the prototype.
 * Two months (Nov + Dec 2026) so contract detection has repeats to find.
 */
object SampleData {

    private fun tx(id: Long, date: String, title: String, euros: Double): Transaction {
        val cents = Math.round(euros * 100)
        return Transaction(
            id = id,
            date = LocalDate.parse(date),
            title = title,
            amountCents = cents,
            category = categorise(title, cents),
            isSample = true,
        )
    }

    val transactions: List<Transaction> = listOf(
        tx(1, "2026-11-01", "Miete Wohnung Berlin", -850.00),
        tx(2, "2026-11-03", "REWE Markt Berlin", -64.32),
        tx(3, "2026-11-05", "Netflix.com", -12.99),
        tx(4, "2026-11-07", "Allianz Versicherung Hausrat", -18.40),
        tx(5, "2026-11-10", "Telekom Deutschland Mobilfunk", -29.99),
        tx(6, "2026-11-12", "Aldi Süd", -38.75),
        tx(7, "2026-11-15", "FitX Fitnessstudio", -24.90),
        tx(8, "2026-11-18", "DB Vertrieb Deutschlandticket", -58.00),
        tx(9, "2026-11-20", "Stadtwerke Strom Abschlag", -74.00),
        tx(10, "2026-11-28", "Gehalt Arbeitgeber GmbH", 2650.00),
        tx(11, "2026-12-01", "Miete Wohnung Berlin", -850.00),
        tx(12, "2026-12-02", "Edeka Center", -52.18),
        tx(13, "2026-12-05", "Netflix.com", -12.99),
        tx(14, "2026-12-07", "Allianz Versicherung Hausrat", -18.40),
        tx(15, "2026-12-09", "Lidl Filiale", -41.26),
        tx(16, "2026-12-10", "Telekom Deutschland Mobilfunk", -29.99),
        tx(17, "2026-12-12", "Amazon.de Bestellung", -39.99),
        tx(18, "2026-12-14", "Lieferando Restaurant", -27.50),
        tx(19, "2026-12-15", "FitX Fitnessstudio", -24.90),
        tx(20, "2026-12-16", "dm drogerie markt", -16.85),
        tx(21, "2026-12-18", "DB Vertrieb Deutschlandticket", -58.00),
        tx(22, "2026-12-20", "Stadtwerke Strom Abschlag", -74.00),
    ).sortedByDescending { it.date }
}

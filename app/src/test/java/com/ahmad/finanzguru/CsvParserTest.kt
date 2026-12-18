package com.ahmad.finanzguru

import com.ahmad.finanzguru.data.CsvParser
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Parser format cases with invented data only. Mirror of
 * tests/test_csv_parser.py, which is what runs without a JDK.
 */
class CsvParserTest {

    private fun tuples(csv: String): List<Triple<String, String, Long>> =
        CsvParser.parse(csv, firstId = 1L).transactions
            .sortedBy { it.date }
            .map { Triple(it.date.toString(), it.title, it.amountCents) }

    @Test
    fun n26EnglishForeignColumnsAreNotTheAmount() {
        val csv = """
            Date,Payee,Account number,Transaction type,Payment reference,Amount (EUR),Amount (Foreign Currency),Type Foreign Currency,Exchange Rate
            2026-11-27,Max Mustermann,DE00123456789012345678,Outgoing Transfer,To Max Mustermann,-250.00,0.00,,0.00
            2026-11-28,Arbeitgeber GmbH,DE00123456789012345678,Income,Gehalt November,"2,650.00",0.00,,0.00
        """.trimIndent()
        assertEquals(
            listOf(
                Triple("2026-11-27", "Max Mustermann", -25000L),
                Triple("2026-11-28", "Arbeitgeber GmbH", 265000L),
            ),
            tuples(csv),
        )
    }

    @Test
    fun revolutFeeAndBalanceAreNotTheAmount() {
        val csv = """
            Type,Product,Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance
            CARD_PAYMENT,Current,2026-11-26 09:00:00,2026-11-27 10:11:12,REWE Markt,-52.18,0.00,EUR,COMPLETED,1234.56
            TRANSFER,Current,2026-11-27 12:00:00,2026-11-27 12:00:01,To Max Mustermann,-250.00,0.00,EUR,REVERTED,1484.56
        """.trimIndent()
        val result = CsvParser.parse(csv, firstId = 1L)
        assertEquals(
            listOf(Triple("2026-11-27", "REWE Markt", -5218L)),
            result.transactions.map { Triple(it.date.toString(), it.title, it.amountCents) },
        )
        assertEquals(1, result.skipReasons["state_skipped"])
    }

    @Test
    fun dkbPreambleAndBetragEuro() {
        val csv = """
            Kontonummer:;DE00123456789012345678
            Kontoinhaber:;Ahmad Beispiel

            "Buchungsdatum";"Wertstellung";"Status";"Zahlungspflichtige*r";"Zahlungsempfänger*in";"Verwendungszweck";"Umsatztyp";"IBAN";"Betrag (€)"
            "27.11.2026";"27.11.2026";"Gebucht";"Ahmad Beispiel";"Max Mustermann";"Miete Anteil";"Ausgang";"DE00123456789012345678";"-250,00"
            "28.11.2026";"28.11.2026";"Gebucht";"Arbeitgeber GmbH";"Ahmad Beispiel";"Gehalt November";"Eingang";"DE00987654321098765432";"2.650,00"
        """.trimIndent()
        assertEquals(
            listOf(
                Triple("2026-11-27", "Max Mustermann", -25000L),
                Triple("2026-11-28", "Arbeitgeber GmbH", 265000L),
            ),
            tuples(csv),
        )
    }

    @Test
    fun ingSaldoBeforeBetrag() {
        val csv = """
            Buchung;Valuta;Auftraggeber/Empfänger;Buchungstext;Verwendungszweck;Saldo;Währung;Betrag;Währung
            27.11.2026;27.11.2026;Max Mustermann;Überweisung;Miete Anteil;1.234,56;EUR;-250,00;EUR
        """.trimIndent()
        assertEquals(
            listOf(Triple("2026-11-27", "Max Mustermann", -25000L)),
            tuples(csv),
        )
    }

    @Test
    fun comdirectUmsatzInEurWithSollHabenMarkers() {
        val csv = """
            Buchungstag;Wertstellung (Valuta);Vorgang;Buchungstext;Umsatz in EUR
            27.11.2026;27.11.2026;Überweisung;Empfänger: Max Mustermann Miete Anteil;250,00 S
            28.11.2026;28.11.2026;Gutschrift;Auftraggeber: Arbeitgeber GmbH Gehalt;2.650,00 H
        """.trimIndent()
        assertEquals(
            listOf(
                Triple("2026-11-27", "Empfänger: Max Mustermann Miete Anteil", -25000L),
                Triple("2026-11-28", "Auftraggeber: Arbeitgeber GmbH Gehalt", 265000L),
            ),
            tuples(csv),
        )
    }

    @Test
    fun zeroAmountRowsAreFlaggedNotImported() {
        val csv = """
            Date,Payee,Amount (EUR)
            2026-11-27,Max Mustermann,0.00
            2026-11-28,REWE Markt,-52.18
        """.trimIndent()
        val result = CsvParser.parse(csv, firstId = 1L)
        assertEquals(1, result.transactions.size)
        assertEquals(1, result.zeroAmountRows)
        assertEquals(1, result.skipReasons["zero_amount"])
    }

    @Test
    fun amountParsing() {
        assertEquals(123456L, CsvParser.parseAmount("1.234,56"))
        assertEquals(123456L, CsvParser.parseAmount("1,234.56", commaThousands = true))
        assertEquals(-4599L, CsvParser.parseAmount("-45,99"))
        assertEquals(-1200L, CsvParser.parseAmount("12,00 S"))
        assertEquals(50000L, CsvParser.parseAmount("500,00 H"))
        assertEquals(123400L, CsvParser.parseAmount("1.234"))
        assertEquals(null, CsvParser.parseAmount("DE00123456789012345678"))
    }
}

package com.ahmad.finanzguru.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

enum class Category(val labelAr: String) {
    SALARY("راتب"),
    GROCERIES("سوبرماركت"),
    RENT("إيجار"),
    INSURANCE("تأمين"),
    SUBSCRIPTION("اشتراكات"),
    TRANSPORT("مواصلات"),
    SHOPPING("تسوق"),
    FOOD("مطاعم"),
    HEALTH("صحة"),
    UTILITIES("فواتير وخدمات"),
    TRANSFER("تحويلات"),
    OTHER("أخرى"),
}

data class Transaction(
    val id: Long,
    val date: LocalDate,
    val title: String,
    val amountCents: Long, // negative = expense, positive = income
    val category: Category,
    val isSample: Boolean = false,
) {
    /** Stable key used for duplicate prevention on re-import. */
    val dedupeKey: String
        get() = "${date}|$amountCents|${title.trim().lowercase().replace(Regex("\\s+"), " ")}"
}

data class Contract(
    val title: String,
    val category: Category,
    val monthlyCents: Long,
    val nextDate: LocalDate,
    val occurrences: Int,
)

fun formatEuro(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val value = abs(cents)
    val euros = value / 100
    val rest = (value % 100).toString().padStart(2, '0')
    val grouped = euros.toString().reversed().chunked(3).joinToString(".").reversed()
    return "$sign$grouped,$rest €"
}

private val germanDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

fun formatDate(date: LocalDate): String = date.format(germanDate)

/** German keyword rules for automatic categorisation. Order matters. */
fun categorise(title: String, amountCents: Long): Category {
    val t = title.lowercase()
    fun has(vararg words: String) = words.any { it in t }
    return when {
        amountCents > 0 && has("gehalt", "lohn", "salary", "arbeitgeber", "bezüge") -> Category.SALARY
        has("miete", "vermieter", "wohnungsbaugesellschaft", "hausverwaltung") -> Category.RENT
        has("versicherung", "allianz", "huk", "axa", "ergo", "krankenkasse", "aok", "techniker") -> Category.INSURANCE
        has("netflix", "spotify", "amazon prime", "disney", "youtube premium", "apple.com/bill", "google *", "fitness", "mcfit", "fitx", "telekom", "vodafone", "o2", "1&1") -> Category.SUBSCRIPTION
        has("rewe", "edeka", "aldi", "lidl", "penny", "netto", "kaufland", "dm drogerie", "rossmann", "supermarkt") -> Category.GROCERIES
        has("db vertrieb", "deutsche bahn", "bvg", "hvv", "mvv", "tankstelle", "aral", "shell", "esso", "uber", "bolt", "deutschlandticket") -> Category.TRANSPORT
        has("stadtwerke", "strom", "gas", "wasser", "rundfunk", "gez", "internet", "e.on", "vattenfall") -> Category.UTILITIES
        has("apotheke", "arzt", "zahnarzt", "klinik", "physiotherapie") -> Category.HEALTH
        has("restaurant", "lieferando", "wolt", "mcdonald", "burger", "pizza", "cafe", "bäckerei", "backerei") -> Category.FOOD
        has("amazon", "zalando", "otto", "mediamarkt", "saturn", "ikea", "ebay", "paypal") -> Category.SHOPPING
        has("überweisung", "ueberweisung", "sepa", "dauerauftrag") -> Category.TRANSFER
        amountCents > 0 -> Category.OTHER
        else -> Category.OTHER
    }
}

object CsvParser {

    data class Result(
        val transactions: List<Transaction>,
        val skippedRows: Int,
        val error: String? = null,
    )

    private val dateFormats = listOf(
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ofPattern("dd.MM.yy"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ISO_LOCAL_DATE,
    )

    /**
     * Parses German bank CSV exports (semicolon or comma separated).
     * Recognises common headers: Buchungstag/Datum, Verwendungszweck/
     * Beschreibung/Name/Zahlungsempfänger, Betrag. Falls back to
     * first-date-column + longest-text-column + last-number-column.
     */
    fun parse(text: String, firstId: Long = System.currentTimeMillis()): Result {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return Result(emptyList(), 0, "الملف فاضي")

        val delimiter = if (lines.first().count { it == ';' } >= lines.first().count { it == ',' }) ';' else ','
        val rows = lines.map { splitRow(it, delimiter) }

        // Find a header row within the first 10 lines (some banks add preamble lines).
        var headerIndex = -1
        var dateCol = -1
        var titleCol = -1
        var amountCol = -1
        for (i in rows.indices.take(10)) {
            val cells = rows[i].map { it.lowercase() }
            val d = cells.indexOfFirst { "buchungstag" in it || "buchungsdatum" in it || it == "datum" || "valuta" in it }
            val a = cells.indexOfFirst { "betrag" in it || it == "amount" }
            val t = cells.indexOfFirst {
                "verwendungszweck" in it || "beschreibung" in it || "zahlungsempfänger" in it ||
                    "auftraggeber" in it || it == "name" || "buchungstext" in it
            }
            if (d >= 0 && a >= 0) {
                headerIndex = i; dateCol = d; amountCol = a; titleCol = t
                break
            }
        }

        val dataRows = if (headerIndex >= 0) rows.drop(headerIndex + 1) else rows
        val out = mutableListOf<Transaction>()
        var skipped = 0
        var nextId = firstId

        for (row in dataRows) {
            if (row.size < 2) { skipped++; continue }
            val date: LocalDate?
            val amount: Long?
            val title: String
            if (headerIndex >= 0) {
                date = parseDate(row.getOrNull(dateCol).orEmpty())
                amount = parseAmount(row.getOrNull(amountCol).orEmpty())
                title = when {
                    titleCol >= 0 -> row.getOrNull(titleCol).orEmpty()
                    else -> row.filterIndexed { idx, _ -> idx != dateCol && idx != amountCol }
                        .maxByOrNull { it.length }.orEmpty()
                }
            } else {
                date = row.firstNotNullOfOrNull { parseDate(it) }
                amount = row.asReversed().firstNotNullOfOrNull { parseAmount(it) }
                title = row.maxByOrNull { it.length }.orEmpty()
            }
            if (date == null || amount == null || title.isBlank()) { skipped++; continue }
            val cleanTitle = title.replace(Regex("\\s+"), " ").trim().take(80)
            out += Transaction(
                id = nextId++,
                date = date,
                title = cleanTitle,
                amountCents = amount,
                category = categorise(cleanTitle, amount),
            )
        }
        if (out.isEmpty()) {
            return Result(emptyList(), skipped, "ما قدرت أقرأ حركات من هالملف. جرّب CSV من البنك بأعمدة Datum وBetrag.")
        }
        return Result(out.sortedByDescending { it.date }, skipped)
    }

    fun parseDate(raw: String): LocalDate? {
        val s = raw.trim().trim('"')
        if (s.isEmpty()) return null
        for (fmt in dateFormats) {
            try { return LocalDate.parse(s, fmt) } catch (_: Exception) { }
        }
        return null
    }

    /** Parses "1.234,56", "-45,99", "1234.56", "45,99 EUR", "(12,00)". */
    fun parseAmount(raw: String): Long? {
        var s = raw.trim().trim('"')
            .replace("EUR", "", ignoreCase = true)
            .replace("€", "")
            .replace(" ", "")
            .replace("\u00A0", "")
        if (s.isEmpty()) return null
        var negative = false
        if (s.startsWith("(") && s.endsWith(")")) { negative = true; s = s.drop(1).dropLast(1) }
        if (s.endsWith("-")) { negative = true; s = s.dropLast(1) }
        if (s.startsWith("-")) { negative = true; s = s.drop(1) }
        if (s.startsWith("+")) s = s.drop(1)
        if (!s.any { it.isDigit() }) return null
        val normalized = when {
            ',' in s && '.' in s -> s.replace(".", "").replace(",", ".")
            ',' in s -> s.replace(",", ".")
            else -> s
        }
        val value = normalized.toDoubleOrNull() ?: return null
        val cents = Math.round(value * 100)
        return if (negative) -cents else cents
    }

    private fun splitRow(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> { cells += current.toString().trim(); current.clear() }
                else -> current.append(ch)
            }
        }
        cells += current.toString().trim()
        return cells
    }
}

/** Recurring expenses that look like contracts/subscriptions. */
fun detectContracts(transactions: List<Transaction>): List<Contract> {
    val expenses = transactions.filter { it.amountCents < 0 }
    return expenses
        .groupBy { it.title.trim().lowercase() }
        .mapNotNull { (_, group) ->
            val sorted = group.sortedBy { it.date }
            val looksRecurring = sorted.size >= 2 ||
                sorted.first().category in setOf(Category.RENT, Category.INSURANCE, Category.SUBSCRIPTION, Category.UTILITIES)
            if (!looksRecurring) return@mapNotNull null
            val last = sorted.last()
            Contract(
                title = last.title,
                category = last.category,
                monthlyCents = -last.amountCents,
                nextDate = last.date.plusMonths(1),
                occurrences = sorted.size,
            )
        }
        .sortedBy { it.nextDate }
}

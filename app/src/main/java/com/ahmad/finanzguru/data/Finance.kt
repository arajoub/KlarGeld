package com.ahmad.finanzguru.data

import java.time.LocalDate
import java.time.YearMonth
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
    UNCATEGORIZED("غير مصنّفة"),
}

data class Transaction(
    val id: Long,
    val date: LocalDate,
    val title: String,
    val amountCents: Long, // negative = expense, positive = income
    val category: Category,
    val isSample: Boolean = false,
    val note: String = "",
) {
    /** Stable key used for duplicate prevention on re-import. */
    val dedupeKey: String
        get() = "${date}|$amountCents|${title.trim().lowercase().replace(Regex("\\s+"), " ")}"

    /** Normalised payee key used for learned rules and contract grouping. */
    val payeeKey: String
        get() = normalizePayee(title)
}

/** A user-taught rule: transactions from this payee get this category. */
data class CategoryRule(
    val payeeKey: String,
    val category: Category,
)

data class Budget(
    val category: Category,
    val limitCents: Long,
)

data class SavingsGoal(
    val targetCents: Long = 0L,
    val savedCents: Long = 0L,
)

data class Contract(
    /** Normalised payee key; stable id for ignore/cancel state. */
    val key: String,
    val title: String,
    val category: Category,
    val monthlyCents: Long,
    val nextDate: LocalDate,
    val lastDate: LocalDate,
    val occurrences: Int,
)

/**
 * Normalises a payee/title for matching: lowercase, punctuation removed,
 * pure-number tokens (branch numbers, references) dropped.
 * "REWE Markt 1234 Berlin" and "REWE Markt 9876 Berlin" both become
 * "rewe markt berlin". "o2" keeps its digit because the token has a letter.
 */
fun normalizePayee(title: String): String {
    val cleaned = title.lowercase()
        .replace(Regex("[^a-zäöüß0-9 ]"), " ")
        .split(Regex("\\s+"))
        .filter { token ->
            token.isNotEmpty() &&
                !token.all { it.isDigit() } &&
                (token.length > 1 || token.any { it.isDigit() })
        }
        .joinToString(" ")
    return cleaned.ifBlank { title.trim().lowercase() }
}

/**
 * Applies learned rules to a title. A rule matches when the payee keys are
 * equal or one is a word-prefix of the other ("rewe markt" matches
 * "rewe markt berlin"). The longest matching rule key wins, so a specific
 * rule beats a generic one. Returns null when no rule matches.
 */
fun learnedCategory(title: String, rules: List<CategoryRule>): Category? {
    if (rules.isEmpty()) return null
    val key = normalizePayee(title)
    return rules
        .filter { rule ->
            rule.payeeKey.isNotBlank() &&
                (key == rule.payeeKey ||
                    key.startsWith(rule.payeeKey + " ") ||
                    rule.payeeKey.startsWith(key + " "))
        }
        .maxByOrNull { it.payeeKey.length }
        ?.category
}

fun formatEuro(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val value = abs(cents)
    val euros = value / 100
    val rest = (value % 100).toString().padStart(2, '0')
    val grouped = euros.toString().reversed().chunked(3).joinToString(".").reversed()
    return "$sign$grouped,$rest €"
}

/** "1234,56" style text for amount input fields (no sign, no currency). */
fun formatAmountInput(cents: Long): String {
    val value = abs(cents)
    return "${value / 100},${(value % 100).toString().padStart(2, '0')}"
}

/**
 * Parses a user-typed euro amount ("12,99", "1.234,56", "45.5", "45 €").
 * Returns absolute cents, or null when unparsable / out of sane range.
 */
fun parseEuroInput(raw: String): Long? {
    val cents = CsvParser.parseAmount(raw) ?: return null
    val absCents = abs(cents)
    if (absCents > 1_000_000_000L) return null // > 10 million euros: treat as typo
    return absCents
}

private val germanDate: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

fun formatDate(date: LocalDate): String = date.format(germanDate)

/** Parses "dd.MM.yyyy" or ISO "yyyy-MM-dd" typed by the user. */
fun parseUserDate(raw: String): LocalDate? = CsvParser.parseDate(raw)

private val monthNamesAr = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
)

fun monthLabelAr(month: YearMonth): String = "${monthNamesAr[month.monthValue - 1]} ${month.year}"

fun monthShortAr(month: YearMonth): String = monthNamesAr[month.monthValue - 1]

/**
 * German keyword rules for automatic categorisation. Order matters.
 * Unknown payees return UNCATEGORIZED so the user can sort them in the
 * inbox and teach the app a rule, instead of silently landing in OTHER.
 */
fun categorise(title: String, amountCents: Long): Category {
    val t = title.lowercase()
    fun has(vararg words: String) = words.any { it in t }
    return when {
        amountCents > 0 && has("gehalt", "lohn", "salary", "arbeitgeber", "bezüge", "rente") -> Category.SALARY
        has("miete", "vermieter", "wohnungsbaugesellschaft", "hausverwaltung") -> Category.RENT
        has("versicherung", "allianz", "huk", "axa", "ergo", "krankenkasse", "aok", "techniker") -> Category.INSURANCE
        has("netflix", "spotify", "amazon prime", "disney", "youtube premium", "apple.com/bill", "google *", "fitness", "mcfit", "fitx", "telekom", "vodafone", "o2", "1&1") -> Category.SUBSCRIPTION
        has("rewe", "edeka", "aldi", "lidl", "penny", "netto", "kaufland", "dm drogerie", "rossmann", "supermarkt") -> Category.GROCERIES
        has("db vertrieb", "deutsche bahn", "bvg", "hvv", "mvv", "tankstelle", "aral", "shell", "esso", "uber", "bolt", "deutschlandticket") -> Category.TRANSPORT
        has("stadtwerke", "strom", "gas", "wasser", "rundfunk", "gez", "internet", "e.on", "vattenfall") -> Category.UTILITIES
        has("apotheke", "arzt", "zahnarzt", "klinik", "physiotherapie") -> Category.HEALTH
        has("restaurant", "lieferando", "wolt", "mcdonald", "burger", "pizza", "cafe", "café", "bäckerei", "backerei") -> Category.FOOD
        has("amazon", "zalando", "otto", "mediamarkt", "saturn", "ikea", "ebay", "paypal") -> Category.SHOPPING
        has("überweisung", "ueberweisung", "sepa", "dauerauftrag") -> Category.TRANSFER
        else -> Category.UNCATEGORIZED
    }
}

/** Categorisation with learned rules taking precedence over keywords. */
fun categoriseWithRules(title: String, amountCents: Long, rules: List<CategoryRule>): Category =
    learnedCategory(title, rules) ?: categorise(title, amountCents)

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
     * Learned [rules] are applied before keyword categorisation.
     */
    fun parse(
        text: String,
        firstId: Long = System.currentTimeMillis(),
        rules: List<CategoryRule> = emptyList(),
    ): Result {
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
                category = categoriseWithRules(cleanTitle, amount, rules),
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
        if (!s.all { it.isDigit() || it == '.' || it == ',' }) return null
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

/**
 * Splits imported transactions into (fresh, duplicateCount).
 * Duplicates are checked against existing NON-sample transactions only,
 * so importing a real statement is never blocked by sample data, and
 * within the import itself.
 */
fun splitFresh(
    imported: List<Transaction>,
    existing: List<Transaction>,
): Pair<List<Transaction>, Int> {
    val existingKeys = existing.filter { !it.isSample }.map { it.dedupeKey }.toSet()
    val seen = mutableSetOf<String>()
    val fresh = mutableListOf<Transaction>()
    var duplicates = 0
    for (tx in imported) {
        if (tx.dedupeKey in existingKeys || !seen.add(tx.dedupeKey)) duplicates++ else fresh += tx
    }
    return fresh to duplicates
}

private val fixedCostCategories = setOf(
    Category.RENT, Category.INSURANCE, Category.SUBSCRIPTION, Category.UTILITIES,
)

/**
 * Recurring expenses that look like contracts/subscriptions.
 * Grouped by normalised payee. A payee counts as recurring when it is a
 * known fixed-cost category, or it repeats at a roughly monthly interval
 * (20–45 days) with a similar amount (within 35%). The next debit date is
 * the last debit + 1 month, advanced until it is today or later.
 */
fun detectContracts(
    transactions: List<Transaction>,
    today: LocalDate = LocalDate.now(),
): List<Contract> {
    val expenses = transactions.filter { it.amountCents < 0 }
    return expenses
        .groupBy { it.payeeKey }
        .mapNotNull { (key, group) ->
            val sorted = group.sortedBy { it.date }
            val last = sorted.last()
            val looksRecurring = when {
                last.category in fixedCostCategories -> true
                sorted.size >= 2 -> {
                    val intervals = sorted.zipWithNext { a, b ->
                        java.time.temporal.ChronoUnit.DAYS.between(a.date, b.date)
                    }
                    val monthlyInterval = intervals.any { it in 20..45 }
                    val amounts = sorted.map { -it.amountCents }
                    val min = amounts.min()
                    val max = amounts.max()
                    val similarAmount = min > 0 && max <= min + (min * 35 / 100).coerceAtLeast(200L)
                    monthlyInterval && similarAmount
                }
                else -> false
            }
            if (!looksRecurring) return@mapNotNull null
            var next = last.date.plusMonths(1)
            while (next.isBefore(today)) next = next.plusMonths(1)
            Contract(
                key = key,
                title = last.title,
                category = last.category,
                monthlyCents = -last.amountCents,
                nextDate = next,
                lastDate = last.date,
                occurrences = sorted.size,
            )
        }
        .sortedBy { it.nextDate }
}

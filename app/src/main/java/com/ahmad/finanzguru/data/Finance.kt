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
        /** Rows whose amount column parsed to exactly 0 — never imported silently. */
        val zeroAmountRows: Int = 0,
        /** Why rows were skipped, by internal key: zero_amount, no_date,
         *  no_amount, no_title, state_skipped, short_row. */
        val skipReasons: Map<String, Int> = emptyMap(),
    )

    private data class Columns(
        val headerIndex: Int,
        val dateCol: Int,
        val payeeCol: Int,
        val payerCol: Int,
        val titleCol: Int,
        val titleScore: Int,
        val noteCol: Int,
        val amountCol: Int,
        val sollCol: Int,
        val habenCol: Int,
        val signCol: Int,
        val stateCol: Int,
        val score: Int,
    )

    /**
     * Parses bank CSV exports from the German market, English and German
     * headers, semicolon/comma/tab separated, quoted fields (including
     * embedded newlines). Covered layouts include N26, Revolut, Wise,
     * Trade Republic, DKB, ING, Sparkasse, Comdirect and generic
     * Buchungstag/Verwendungszweck/Betrag files.
     *
     * The amount column is chosen by preference — Amount (EUR) /
     * Betrag (€) / Umsatz in EUR first, then Amount/Betrag, then Umsatz —
     * and Fee, Exchange Rate, Balance/Saldo, foreign-currency amount and
     * account-number columns are never picked. (Picking "the last number
     * in the row" was the old fallback and imported N26 rows with the
     * 0.00 foreign-currency/exchange-rate value as the amount.)
     * Zero-amount rows are counted and reported, never imported as 0.
     * Learned [rules] are applied before keyword categorisation.
     */
    fun parse(
        text: String,
        firstId: Long = System.currentTimeMillis(),
        rules: List<CategoryRule> = emptyList(),
    ): Result {
        val clean = text.removePrefix("\uFEFF")
        if (clean.isBlank()) return Result(emptyList(), 0, "الملف فاضي")

        // Pick the delimiter whose parse yields the most convincing header;
        // preamble lines (DKB etc.) and commas inside German amounts make
        // counting separators in the first line unreliable.
        var bestRows: List<List<String>> = emptyList()
        var bestColumns: Columns? = null
        var bestDelimiter = ';'
        for (delimiter in listOf(';', ',', '\t')) {
            val rows = parseCsv(clean, delimiter).filter { row -> row.any { it.isNotBlank() } }
            if (rows.isEmpty()) continue
            val columns = findHeader(rows)
            val score = columns?.score ?: -1
            val bestScore = bestColumns?.score ?: -1
            val wider = (rows.firstOrNull()?.size ?: 0) > (bestRows.firstOrNull()?.size ?: 0)
            if (bestRows.isEmpty() || score > bestScore || (score == bestScore && wider)) {
                bestRows = rows
                bestColumns = columns
                bestDelimiter = delimiter
            }
        }
        val rows = bestRows
        val columns = bestColumns
        val commaThousands = bestDelimiter == ','

        val dataRows = if (columns != null) rows.drop(columns.headerIndex + 1) else rows
        val out = mutableListOf<Transaction>()
        val reasons = mutableMapOf<String, Int>()
        var nextId = firstId
        fun skip(reason: String) {
            reasons[reason] = (reasons[reason] ?: 0) + 1
        }

        for (row in dataRows) {
            if (row.size < 2) { skip("short_row"); continue }
            val date: LocalDate?
            var amount: Long?
            var title: String
            var note = ""
            if (columns != null) {
                if (columns.stateCol >= 0) {
                    val state = row.getOrNull(columns.stateCol).orEmpty().lowercase()
                    if (listOf("reverted", "declined", "failed", "cancelled", "canceled", "storniert")
                            .any { it in state }
                    ) { skip("state_skipped"); continue }
                }
                date = parseDate(row.getOrNull(columns.dateCol).orEmpty())
                amount = when {
                    columns.amountCol >= 0 ->
                        parseAmount(row.getOrNull(columns.amountCol).orEmpty(), commaThousands)
                    columns.sollCol >= 0 && columns.habenCol >= 0 -> {
                        val soll = parseAmount(row.getOrNull(columns.sollCol).orEmpty(), commaThousands)
                        val haben = parseAmount(row.getOrNull(columns.habenCol).orEmpty(), commaThousands)
                        if (soll == null && haben == null) null
                        else abs(haben ?: 0L) - abs(soll ?: 0L)
                    }
                    else -> null
                }
                if (amount != null && columns.signCol >= 0) {
                    amount = applySignIndicator(amount, row.getOrNull(columns.signCol).orEmpty())
                }
                val payee = if (columns.payeeCol >= 0) row.getOrNull(columns.payeeCol).orEmpty() else ""
                val payer = if (columns.payerCol >= 0) row.getOrNull(columns.payerCol).orEmpty() else ""
                val generic = if (columns.titleCol >= 0) row.getOrNull(columns.titleCol).orEmpty() else ""
                // Outgoing: the payee is the interesting name. Incoming: the payer.
                // A weak generic column (payment reference) never beats a name.
                val primary = if (amount != null && amount > 0) payer else payee
                val secondary = if (amount != null && amount > 0) payee else payer
                title = if (columns.titleScore >= 70) {
                    primary.ifBlank { generic }.ifBlank { secondary }
                } else {
                    primary.ifBlank { secondary }.ifBlank { generic }
                }
                note = if (columns.noteCol >= 0) row.getOrNull(columns.noteCol).orEmpty() else ""
                if (title.isBlank()) { title = note; note = "" }
            } else {
                // No recognisable header: first date-like cell, and the last
                // amount-like cell that carries a decimal separator (account
                // numbers and references usually don't).
                date = row.firstNotNullOfOrNull { parseDate(it) }
                val candidates = row.mapNotNull { cell ->
                    val parsed = parseAmount(cell, commaThousands) ?: return@mapNotNull null
                    val hasDecimal = cell.any { it == ',' || it == '.' }
                    if (abs(parsed) > 1_000_000_000L) null else parsed to hasDecimal
                }
                amount = (candidates.lastOrNull { it.second } ?: candidates.lastOrNull())?.first
                title = row.filter { parseAmount(it, commaThousands) == null && parseDate(it) == null }
                    .maxByOrNull { it.length }.orEmpty()
            }
            when {
                date == null -> { skip("no_date"); continue }
                amount == null -> { skip("no_amount"); continue }
                amount == 0L -> { skip("zero_amount"); continue }
                title.isBlank() -> { skip("no_title"); continue }
            }
            val cleanTitle = title.replace(Regex("\\s+"), " ").trim().take(80)
            val cleanNote = note.replace(Regex("\\s+"), " ").trim().take(120)
                .takeIf { it.isNotBlank() && !it.equals(cleanTitle, ignoreCase = true) }.orEmpty()
            val category = learnedCategory(cleanTitle, rules)
                ?: categorise("$cleanTitle $cleanNote", amount)
            out += Transaction(
                id = nextId++,
                date = date,
                title = cleanTitle,
                amountCents = amount,
                category = category,
                note = cleanNote,
            )
        }
        val skipped = reasons.values.sum()
        if (out.isEmpty()) {
            return Result(
                emptyList(), skipped,
                "ما قدرت أقرأ حركات من هالملف. جرّب CSV من البنك (N26، Revolut، DKB، ING، Sparkasse…) بأعمدة تاريخ ومبلغ.",
                zeroAmountRows = reasons["zero_amount"] ?: 0,
                skipReasons = reasons,
            )
        }
        return Result(
            out.sortedByDescending { it.date }, skipped,
            zeroAmountRows = reasons["zero_amount"] ?: 0,
            skipReasons = reasons,
        )
    }

    /** "datum", "amount eur", "zahlungsempfaenger" — umlauts folded, punctuation dropped. */
    private fun normalizeHeader(raw: String): String = raw.lowercase()
        .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

    private fun findHeader(rows: List<List<String>>): Columns? {
        var best: Columns? = null
        for (i in rows.indices.take(15)) {
            val headers = rows[i].map { normalizeHeader(it) }
            fun bestCol(score: (String) -> Int): Pair<Int, Int> {
                var col = -1
                var top = 0
                headers.forEachIndexed { idx, h ->
                    val s = score(h)
                    if (s > top) { top = s; col = idx }
                }
                return col to top
            }
            val (dateCol, dateScore) = bestCol { dateHeaderScore(it) }
            val (amountCol, amountScore) = bestCol { amountHeaderScore(it) }
            val sollCol = headers.indexOfFirst { it == "soll" || it.startsWith("soll ") }
            val habenCol = headers.indexOfFirst { it == "haben" || it.startsWith("haben ") }
            val hasAmount = amountCol >= 0 || (sollCol >= 0 && habenCol >= 0)
            if (dateCol < 0 || !hasAmount) continue
            val (payeeCol, payeeScore) = bestCol { payeeHeaderScore(it) }
            val (payerCol, _) = bestCol { payerHeaderScore(it) }
            val (titleCol, titleScore) = bestCol { titleHeaderScore(it) }
            val (noteCol, _) = bestCol { noteHeaderScore(it) }
            val signCol = headers.indexOfFirst {
                it in setOf("s h", "soll haben", "debit credit", "direction", "umsatztyp", "buchungsart")
            }
            val stateCol = headers.indexOfFirst { it == "state" || it == "status" }
            val score = dateScore + (if (amountCol >= 0) amountScore else 85) +
                maxOf(payeeScore, titleScore)
            val columns = Columns(
                headerIndex = i, dateCol = dateCol, payeeCol = payeeCol,
                payerCol = payerCol, titleCol = titleCol, titleScore = titleScore, noteCol = noteCol,
                amountCol = if (amountCol >= 0) amountCol else -1,
                sollCol = sollCol, habenCol = habenCol,
                signCol = signCol, stateCol = stateCol, score = score,
            )
            if (best == null || score > best.score) best = columns
        }
        return best
    }

    private fun dateHeaderScore(h: String): Int = when {
        listOf("expiry", "faellig", "due", "geburt", "birth").any { it in h } -> 0
        "completed" in h || "finished" in h -> 100
        "buchungstag" in h || "buchungsdatum" in h || "booking" in h -> 100
        h == "date" || h == "datum" -> 90
        "transaction date" in h || "transaktionsdatum" in h || "buchungsdatum" in h -> 90
        "valuta" in h || "wertstellung" in h || "value date" in h -> 80
        "started" in h || "created" in h -> 70
        "date" in h || "datum" in h -> 60
        else -> 0
    }

    private fun amountHeaderScore(h: String): Int {
        val tokens = h.split(" ").toSet()
        // Never the transaction amount: fees, FX, balances, foreign-currency
        // or original amounts, prices, taxes, account identifiers.
        val excluded = listOf(
            "fee", "fees", "gebuehr", "exchange", "wechselkurs", "fx", "rate",
            "balance", "saldo", "kontostand", "foreign", "fremdwaehrung",
            "original", "price", "preis", "kurs", "tax", "steuer", "shares",
            "stueck", "account", "konto", "iban", "bic", "blz", "referenz",
            "reference", "id", "number", "nummer", "limit", "available",
        )
        if (tokens.any { it in excluded }) return 0
        val foreignCode = tokens.any { it in setOf("usd", "gbp", "chf", "pln", "sek", "dkk", "nok", "czk", "huf", "try") }
        return when {
            h in setOf(
                "amount eur", "betrag eur", "umsatz in eur", "umsatz eur",
                "amount in eur", "betrag in eur", "eur amount", "transaction amount eur",
            ) -> 100
            "eur" in tokens && tokens.any { it in setOf("amount", "betrag", "umsatz") } -> 95
            h in setOf("amount", "betrag", "umsatzbetrag", "buchungsbetrag", "transaction amount", "net amount") -> 85
            foreignCode -> 30
            "amount" in tokens || "betrag" in tokens -> 75
            h == "umsatz" -> 65
            "umsatz" in tokens -> 55
            h == "wert" || h == "value" -> 40
            else -> 0
        }
    }

    private fun payeeHeaderScore(h: String): Int = when {
        "zahlungsempfaenger" in h || h == "payee" || "payee name" in h -> 100
        "beguenstigter" in h || "counterparty name" in h -> 100
        h == "empfaenger" || h.endsWith(" empfaenger") -> 95
        else -> 0
    }

    private fun payerHeaderScore(h: String): Int = when {
        "zahlungspflichtig" in h || "payer name" in h -> 100
        "auftraggeber" in h -> 95
        h == "payer" || h == "sender" || "absender" in h -> 90
        else -> 0
    }

    private fun titleHeaderScore(h: String): Int = when {
        "merchant" in h -> 95
        h == "name" -> 90
        "description" in h || "beschreibung" in h -> 85
        "buchungstext" in h -> 80
        "verwendungszweck" in h -> 70
        "payment reference" in h -> 60
        h == "vorgang" || h == "type" || h == "typ" -> 30
        else -> 0
    }

    private fun noteHeaderScore(h: String): Int = when {
        "verwendungszweck" in h -> 90
        "payment reference" in h || h == "reference" -> 85
        h == "note" || h == "notiz" || "beschreibung" in h || "description" in h -> 70
        else -> 0
    }

    /** Direction / S-H / Umsatztyp columns on unsigned-amount exports. */
    private fun applySignIndicator(amount: Long, raw: String): Long {
        val v = raw.trim().lowercase()
        val negative = v in setOf("s", "soll", "debit", "out", "ausgang", "lastschrift", "dr") ||
            "ausgang" in v || "outgoing" in v || "lastschrift" in v
        val positive = v in setOf("h", "haben", "credit", "in", "eingang", "gutschrift", "cr") ||
            "eingang" in v || "incoming" in v || "gutschrift" in v
        return when {
            negative -> -abs(amount)
            positive -> abs(amount)
            else -> amount
        }
    }

    private val numericDateFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ofPattern("dd.MM.yy"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
    )

    fun parseDate(raw: String): LocalDate? {
        var s = raw.trim().trim('"')
        if (s.isEmpty()) return null
        // Datetime exports (Revolut "2026-11-27 10:11:12"): keep the date part.
        Regex("""\d{4}-\d{2}-\d{2}""").find(s)?.let { s = it.value }
            ?: Regex("""\d{1,2}[./-]\d{1,2}[./-]\d{2,4}""").find(s)?.let { s = it.value }
        for (fmt in numericDateFormats) {
            try {
                val date = LocalDate.parse(s, fmt)
                if (date.year in 1990..2100) return date
            } catch (_: Exception) { }
        }
        val named = s.replace(",", " ").replace(Regex("\\s+"), " ").trim()
        for (locale in listOf(java.util.Locale.ENGLISH, java.util.Locale.GERMAN)) {
            for (pattern in listOf("dd MMM yyyy", "d MMM yyyy", "MMM dd yyyy", "dd. MMM yyyy")) {
                try {
                    val date = LocalDate.parse(
                        named,
                        DateTimeFormatter.ofPattern(pattern, locale),
                    )
                    if (date.year in 1990..2100) return date
                } catch (_: Exception) { }
            }
        }
        return null
    }

    /**
     * Parses "1.234,56", "1,234.56", "-45,99", "1234.56", "45,99 EUR",
     * "(12,00)", "12,00 S" (Soll = negative), "500,00 H" (Haben),
     * trailing minus, Swiss "1'234.56". Integer arithmetic, no doubles.
     * [commaThousands] is set for comma-delimited (English) files, where a
     * quoted "1,234" means one thousand, not 1.234.
     */
    fun parseAmount(raw: String, commaThousands: Boolean = false): Long? {
        var s = raw.trim().trim('"')
        if (s.isEmpty()) return null
        var negative = false
        var markerSign: Boolean? = null
        val marker = Regex("""(?i)^(.*?)[\s]*\b(S|H|DR|CR)$""").find(s)
            ?: Regex("""(?i)^(S|H|DR|CR)[\s]+(.*)$""").find(s)
        if (marker != null) {
            val groups = marker.groupValues
            val word = groups.drop(1).first { it.uppercase() in setOf("S", "H", "DR", "CR") }
            s = groups.drop(1).first { it.uppercase() !in setOf("S", "H", "DR", "CR") }
            markerSign = word.uppercase() in setOf("S", "DR")
        }
        s = s.replace(Regex("""(?i)\b(EUR|USD|GBP|CHF|PLN|SEK|DKK|NOK|CZK|HUF|TRY)\b"""), "")
            .replace("€", "").replace("$", "").replace("£", "")
            .replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
            .replace("'", "")
        if (s.isEmpty()) return null
        if (s.startsWith("(") && s.endsWith(")")) { negative = true; s = s.drop(1).dropLast(1) }
        if (s.endsWith("-")) { negative = true; s = s.dropLast(1) }
        if (s.startsWith("-")) { negative = true; s = s.drop(1) }
        if (s.startsWith("+")) s = s.drop(1)
        if (!s.any { it.isDigit() }) return null
        if (!s.all { it.isDigit() || it == '.' || it == ',' }) return null

        val intPart: String
        val fracPart: String
        val hasComma = ',' in s
        val hasDot = '.' in s
        when {
            hasComma && hasDot -> {
                // The last separator is the decimal one.
                if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                    val t = s.replace(".", "")
                    intPart = t.substringBefore(',')
                    fracPart = t.substringAfter(',')
                } else {
                    val t = s.replace(",", "")
                    intPart = t.substringBefore('.')
                    fracPart = t.substringAfter('.')
                }
            }
            hasComma -> {
                if (Regex("""\d{1,3}(,\d{3})+""").matches(s) && (commaThousands || s.count { it == ',' } > 1)) {
                    intPart = s.replace(",", ""); fracPart = ""
                } else {
                    intPart = s.substringBefore(','); fracPart = s.substringAfter(',')
                }
            }
            hasDot -> {
                if (Regex("""\d{1,3}(\.\d{3})+""").matches(s)) {
                    // German thousands without decimals: "1.234" = 1234 EUR.
                    // English amounts carry 2 decimals, so 3-digit groups are safe.
                    intPart = s.replace(".", ""); fracPart = ""
                } else {
                    intPart = s.substringBefore('.'); fracPart = s.substringAfter('.')
                }
            }
            else -> { intPart = s; fracPart = "" }
        }
        if (intPart.isEmpty() && fracPart.isEmpty()) return null
        if (intPart.length > 9) return null
        if (!fracPart.all { it.isDigit() }) return null
        var cents = (intPart.ifEmpty { "0" }.toLongOrNull() ?: return null) * 100
        val frac2 = (fracPart + "00").take(2)
        cents += frac2.toLongOrNull() ?: return null
        if (fracPart.length > 2 && fracPart[2] >= '5') cents += 1
        val isNegative = markerSign ?: negative
        return if (isNegative) -cents else cents
    }

    /** Full CSV tokenizer: quoted fields, "" escapes, embedded newlines. */
    private fun parseCsv(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endCell() { row += cell.toString().trim(); cell.clear() }
        fun endRow() { endCell(); rows += row; row = mutableListOf() }
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes && ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                ch == '"' -> inQuotes = !inQuotes
                !inQuotes && ch == delimiter -> endCell()
                !inQuotes && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    endRow()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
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

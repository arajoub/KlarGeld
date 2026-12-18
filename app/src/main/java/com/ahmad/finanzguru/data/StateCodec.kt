package com.ahmad.finanzguru.data

import java.time.LocalDate
import java.util.Base64

enum class SampleState { NONE, PRESENT, REMOVED }

/** Everything the app persists locally. No account, no server. */
data class AppState(
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val savings: SavingsGoal = SavingsGoal(),
    val rules: List<CategoryRule> = emptyList(),
    val ignoredContracts: Set<String> = emptySet(),
    val themeName: String = "EMERALD_GLASS",
    val onboarded: Boolean = false,
    val sampleState: SampleState = SampleState.NONE,
    val nextId: Long = 1L,
) {
    val sampleCount: Int get() = transactions.count { it.isSample }
    val realCount: Int get() = transactions.count { !it.isSample }
}

/**
 * Pure-Kotlin (de)serialisation for [AppState] to a simple line format.
 *
 * Deliberately NOT Room/KSP and NOT org.json: zero new dependencies, zero
 * code generation, and the format is trivially robust — free-text fields
 * are Base64-encoded so titles/notes can contain any character, unknown
 * lines are ignored (forward compatibility), and a single damaged line
 * is skipped instead of losing the whole file.
 *
 * Format:
 *   KLARGELD_V2
 *   theme=EMERALD_GLASS
 *   onboarded=1
 *   sampleState=PRESENT
 *   nextId=42
 *   savingsTarget=500000
 *   savingsSaved=125000
 *   TX|id|yyyy-MM-dd|amountCents|CATEGORY|isSample(0/1)|b64(title)|b64(note)
 *   BUDGET|CATEGORY|limitCents
 *   RULE|b64(payeeKey)|CATEGORY
 *   IGNORED|b64(contractKey)
 */
object StateCodec {

    private const val HEADER = "KLARGELD_V2"

    private fun b64(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))

    private fun unb64(text: String): String =
        String(Base64.getDecoder().decode(text), Charsets.UTF_8)

    fun encode(state: AppState): String {
        val sb = StringBuilder()
        sb.appendLine(HEADER)
        sb.appendLine("theme=${state.themeName}")
        sb.appendLine("onboarded=${if (state.onboarded) 1 else 0}")
        sb.appendLine("sampleState=${state.sampleState.name}")
        sb.appendLine("nextId=${state.nextId}")
        sb.appendLine("savingsTarget=${state.savings.targetCents}")
        sb.appendLine("savingsSaved=${state.savings.savedCents}")
        for (tx in state.transactions) {
            sb.appendLine(
                "TX|${tx.id}|${tx.date}|${tx.amountCents}|${tx.category.name}|" +
                    "${if (tx.isSample) 1 else 0}|${b64(tx.title)}|${b64(tx.note)}"
            )
        }
        for (budget in state.budgets) {
            sb.appendLine("BUDGET|${budget.category.name}|${budget.limitCents}")
        }
        for (rule in state.rules) {
            sb.appendLine("RULE|${b64(rule.payeeKey)}|${rule.category.name}")
        }
        for (key in state.ignoredContracts) {
            sb.appendLine("IGNORED|${b64(key)}")
        }
        return sb.toString()
    }

    /** Returns null when the text is not a KlarGeld state file at all. */
    fun decode(text: String): AppState? {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || lines.first() != HEADER) return null

        var themeName = "EMERALD_GLASS"
        var onboarded = false
        var sampleState = SampleState.NONE
        var nextId = 1L
        var savingsTarget = 0L
        var savingsSaved = 0L
        val transactions = mutableListOf<Transaction>()
        val budgets = mutableListOf<Budget>()
        val rules = mutableListOf<CategoryRule>()
        val ignored = mutableSetOf<String>()

        for (line in lines.drop(1)) {
            try {
                when {
                    line.startsWith("theme=") -> themeName = line.removePrefix("theme=")
                    line.startsWith("onboarded=") -> onboarded = line.removePrefix("onboarded=") == "1"
                    line.startsWith("sampleState=") -> sampleState =
                        runCatching { SampleState.valueOf(line.removePrefix("sampleState=")) }
                            .getOrDefault(SampleState.NONE)
                    line.startsWith("nextId=") -> nextId =
                        line.removePrefix("nextId=").toLongOrNull() ?: nextId
                    line.startsWith("savingsTarget=") -> savingsTarget =
                        line.removePrefix("savingsTarget=").toLongOrNull() ?: 0L
                    line.startsWith("savingsSaved=") -> savingsSaved =
                        line.removePrefix("savingsSaved=").toLongOrNull() ?: 0L
                    line.startsWith("TX|") -> {
                        val p = line.split("|")
                        if (p.size >= 8) {
                            transactions += Transaction(
                                id = p[1].toLong(),
                                date = LocalDate.parse(p[2]),
                                amountCents = p[3].toLong(),
                                category = runCatching { Category.valueOf(p[4]) }
                                    .getOrDefault(Category.UNCATEGORIZED),
                                isSample = p[5] == "1",
                                title = unb64(p[6]),
                                note = unb64(p[7]),
                            )
                        }
                    }
                    line.startsWith("BUDGET|") -> {
                        val p = line.split("|")
                        if (p.size >= 3) {
                            val cat = runCatching { Category.valueOf(p[1]) }.getOrNull()
                            val limit = p[2].toLongOrNull()
                            if (cat != null && limit != null && limit > 0) {
                                budgets.removeAll { it.category == cat }
                                budgets += Budget(cat, limit)
                            }
                        }
                    }
                    line.startsWith("RULE|") -> {
                        val p = line.split("|")
                        if (p.size >= 3) {
                            val cat = runCatching { Category.valueOf(p[2]) }.getOrNull()
                            val key = unb64(p[1])
                            if (cat != null && key.isNotBlank()) {
                                rules.removeAll { it.payeeKey == key }
                                rules += CategoryRule(key, cat)
                            }
                        }
                    }
                    line.startsWith("IGNORED|") -> {
                        val p = line.split("|")
                        if (p.size >= 2) ignored += unb64(p[1])
                    }
                    else -> Unit // unknown line: ignore for forward compatibility
                }
            } catch (_: Exception) {
                // Skip one damaged line instead of losing everything.
            }
        }

        val sorted = transactions.sortedWith(
            compareByDescending<Transaction> { it.date }.thenByDescending { it.id }
        )
        val maxId = sorted.maxOfOrNull { it.id } ?: 0L
        return AppState(
            transactions = sorted,
            budgets = budgets,
            savings = SavingsGoal(savingsTarget, savingsSaved),
            rules = rules,
            ignoredContracts = ignored,
            themeName = themeName,
            onboarded = onboarded,
            sampleState = sampleState,
            nextId = maxOf(nextId, maxId + 1),
        )
    }
}

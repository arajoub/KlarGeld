package com.ahmad.finanzguru

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.formatEuro
import com.ahmad.finanzguru.data.monthLabelAr
import com.ahmad.finanzguru.data.monthShortAr
import java.time.YearMonth
import kotlin.math.max

@Composable
fun AnalysisScreen(
    controller: FinanceController,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val transactions = controller.state.transactions
    val currentMonth = YearMonth.now()
    val lastSixMonths = (5 downTo 0).map { currentMonth.minusMonths(it.toLong()) }

    data class MonthTotals(val month: YearMonth, val income: Long, val expenses: Long)

    val totals = lastSixMonths.map { month ->
        val monthTx = transactions.filter { YearMonth.from(it.date) == month }
        MonthTotals(
            month = month,
            income = monthTx.filter { it.amountCents > 0 }.sumOf { it.amountCents },
            expenses = -monthTx.filter { it.amountCents < 0 }.sumOf { it.amountCents },
        )
    }
    val maxValue = max(1L, totals.maxOf { max(it.income, it.expenses) })

    // Category distribution: current month, falling back to the latest
    // month that actually has expenses (labelled as such).
    val distributionMonth = if (
        transactions.any { YearMonth.from(it.date) == currentMonth && it.amountCents < 0 }
    ) {
        currentMonth
    } else {
        transactions.filter { it.amountCents < 0 }
            .maxOfOrNull { YearMonth.from(it.date) } ?: currentMonth
    }
    val byCategory = transactions
        .filter { YearMonth.from(it.date) == distributionMonth && it.amountCents < 0 }
        .groupBy { it.category }
        .mapValues { (_, v) -> -v.sumOf { it.amountCents } }
        .entries.sortedByDescending { it.value }
    val totalExpenses = byCategory.sumOf { it.value }.coerceAtLeast(1L)
    val maxCat = byCategory.maxOfOrNull { it.value } ?: 1L

    ScreenScaffold(
        title = "التحليل",
        subtitle = "الدخل والمصروف آخر 6 شهور",
        onOpenSettings = onOpenSettings,
    ) {
        if (transactions.isEmpty()) {
            item {
                EmptyState(
                    title = "ما في بيانات للتحليل بعد",
                    message = "استورد حركاتك أو ضيفها يدوياً، ورح يظهر هون تحليل دخلك ومصروفك.",
                    onImport = onImport,
                    onAdd = onAdd,
                    onAddSample = { controller.addSampleData() },
                )
            }
            return@ScreenScaffold
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("الدخل مقابل المصروف", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("دخل", fontSize = 13.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.error)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("مصروف", fontSize = 13.sp)
                        }
                    }
                    // Vertical paired bars, one pair per month.
                    Row(
                        modifier = Modifier.fillMaxWidth().height(170.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        totals.forEach { total ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Bar(
                                        fraction = total.income.toFloat() / maxValue.toFloat(),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Bar(
                                        fraction = total.expenses.toFloat() / maxValue.toFloat(),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(monthShortAr(total.month), fontSize = 11.sp, maxLines = 1)
                                Text(
                                    "${total.month.year}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        totals.reversed().forEach { total ->
                            Row {
                                Text(monthLabelAr(total.month), Modifier.weight(1f), fontSize = 13.sp)
                                Text(
                                    "دخل ${formatEuro(total.income)}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    "مصروف ${formatEuro(total.expenses)}",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "توزيع مصروف ${monthLabelAr(distributionMonth)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    if (byCategory.isEmpty()) {
                        MutedText("ما في مصاريف بهالشهر.", 14)
                    }
                    byCategory.forEach { (cat, amount) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    categoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(cat.labelAr, Modifier.weight(1f))
                                Text(
                                    "${amount * 100 / totalExpenses}%",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(formatEuro(amount), fontWeight = FontWeight.SemiBold)
                            }
                            LinearProgressIndicator(
                                progress = { amount.toFloat() / maxCat.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: androidx.compose.ui.graphics.Color) {
    val barHeight = (130f * fraction.coerceIn(0f, 1f)).dp
    Box(
        Modifier
            .width(16.dp)
            .height(if (barHeight < 3.dp) 3.dp else barHeight)
            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
            .background(color)
    )
}

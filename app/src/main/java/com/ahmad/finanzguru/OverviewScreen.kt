package com.ahmad.finanzguru

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.detectContracts
import com.ahmad.finanzguru.data.formatDate
import com.ahmad.finanzguru.data.formatEuro
import com.ahmad.finanzguru.data.monthLabelAr
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun OverviewScreen(
    controller: FinanceController,
    onOpenSettings: () -> Unit,
    onNavigate: (Screen) -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
    onOpenUncategorized: () -> Unit,
) {
    val state = controller.state
    val transactions = state.transactions
    val today = LocalDate.now()
    val currentMonth = YearMonth.now()
    val balance = transactions.sumOf { it.amountCents }
    val monthTx = transactions.filter { YearMonth.from(it.date) == currentMonth }
    val income = monthTx.filter { it.amountCents > 0 }.sumOf { it.amountCents }
    val expenses = -monthTx.filter { it.amountCents < 0 }.sumOf { it.amountCents }
    val uncategorizedCount = transactions.count { it.category == Category.UNCATEGORIZED }

    val upcoming = remember(transactions, state.ignoredContracts) {
        detectContracts(transactions, today)
            .filter { it.key !in state.ignoredContracts }
            .filter { !it.nextDate.isAfter(today.plusDays(30)) }
    }
    val upcomingTotal = upcoming.sumOf { it.monthlyCents }

    val byCategory = monthTx.filter { it.amountCents < 0 }
        .groupBy { it.category }
        .mapValues { (_, v) -> -v.sumOf { it.amountCents } }
        .entries.sortedByDescending { it.value }
        .take(5)
    val maxCat = byCategory.maxOfOrNull { it.value } ?: 1L

    var confirmDeleteSample by remember { mutableStateOf(false) }

    ScreenScaffold(
        title = "نظرة عامة",
        subtitle = monthLabelAr(currentMonth),
        onOpenSettings = onOpenSettings,
    ) {
        if (transactions.isEmpty()) {
            item {
                EmptyState(
                    title = "لسا ما في بيانات",
                    message = "استورد كشف حساب CSV من بنكك أو ضيف أول حركة يدوياً. " +
                        "كل شي بيضل على جهازك.",
                    onImport = onImport,
                    onAdd = onAdd,
                    onAddSample = { controller.addSampleData() },
                )
            }
            return@ScreenScaffold
        }

        if (state.sampleCount > 0) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("بيانات تجريبية للعرض", fontWeight = FontWeight.Bold)
                            MutedText(
                                "${state.sampleCount} حركة تجريبية" +
                                    if (state.realCount > 0) " و${state.realCount} حركة حقيقية." else "."
                            )
                        }
                        TextButton(onClick = { confirmDeleteSample = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("حذف التجريبي")
                        }
                    }
                }
            }
        }

        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(controller.theme.gradientBrush())
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "مجموع الحركات المسجلة",
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        formatEuro(balance),
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column {
                            Text("دخل هالشهر", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Text(formatEuro(income), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("مصروف هالشهر", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Text(formatEuro(expenses), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("الصافي", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            Text(
                                formatEuro(income - expenses),
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        if (uncategorizedCount > 0) {
            item {
                GlassCard(onClick = onOpenUncategorized) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "$uncategorizedCount حركة غير مصنّفة",
                                fontWeight = FontWeight.Bold,
                            )
                            MutedText("اضغط لتصنيفها — والتطبيق بيتعلّم منك للمرات الجاية.")
                        }
                        Text(
                            "صنّفها",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("حركة يدوية")
                }
                OutlinedButton(
                    onClick = onImport,
                    modifier = Modifier.weight(1f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("استيراد CSV")
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "خصومات جاية (30 يوم)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onNavigate(Screen.CONTRACTS) }) {
                            Text("كل العقود")
                        }
                    }
                    if (upcoming.isEmpty()) {
                        MutedText("ما في خصومات متوقعة بالـ30 يوم الجاية.", 14)
                    } else {
                        Text(
                            "المجموع المتوقع: ${formatEuro(upcomingTotal)}",
                            fontWeight = FontWeight.SemiBold,
                        )
                        upcoming.take(5).forEach { contract ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    categoryIcon(contract.category),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(contract.title, fontWeight = FontWeight.Medium, maxLines = 1)
                                    MutedText(formatDate(contract.nextDate), 12)
                                }
                                Text(formatEuro(contract.monthlyCents), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (upcoming.size > 5) {
                            MutedText("و${upcoming.size - 5} خصومات تانية بقسم العقود.")
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "وين راح المصروف هالشهر؟",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onNavigate(Screen.ANALYSIS) }) {
                            Text("التحليل")
                        }
                    }
                    if (byCategory.isEmpty()) {
                        MutedText("ما في مصاريف مسجلة هالشهر بعد.", 14)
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

        item {
            GlassCard(onClick = { onNavigate(Screen.BUDGETS) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("الميزانية وهدف الادخار", fontWeight = FontWeight.Bold)
                        MutedText(
                            when {
                                state.budgets.isEmpty() && state.savings.targetCents == 0L ->
                                    "حدد ميزانية لكل تصنيف وهدف ادخار."
                                state.savings.targetCents > 0 ->
                                    "ادّخرت ${formatEuro(state.savings.savedCents)} من ${formatEuro(state.savings.targetCents)}" +
                                        if (state.budgets.isNotEmpty()) " • ${state.budgets.size} ميزانية" else ""
                                else -> "${state.budgets.size} ميزانية محددة."
                            }
                        )
                    }
                    Text(
                        "افتح",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (confirmDeleteSample) {
        ConfirmDialog(
            title = "حذف البيانات التجريبية؟",
            message = "رح تنحذف ${state.sampleCount} حركة تجريبية بس. حركاتك الحقيقية ما بتتأثر.",
            confirmLabel = "حذف التجريبي",
            onDismiss = { confirmDeleteSample = false },
            onConfirm = {
                controller.deleteSampleData()
                confirmDeleteSample = false
            },
        )
    }
}

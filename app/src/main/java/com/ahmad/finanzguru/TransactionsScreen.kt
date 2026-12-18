package com.ahmad.finanzguru

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.Transaction
import com.ahmad.finanzguru.data.formatEuro
import com.ahmad.finanzguru.data.monthLabelAr
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    controller: FinanceController,
    initialFilter: Category?,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val transactions = controller.state.transactions
    var query by remember { mutableStateOf("") }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var editing by remember { mutableStateOf<Transaction?>(null) }

    val uncategorizedCount = transactions.count { it.category == Category.UNCATEGORIZED }
    val presentCategories = remember(transactions) {
        Category.entries.filter { cat -> transactions.any { it.category == cat } }
    }
    val visible = transactions.filter { tx ->
        (filter == null || tx.category == filter) &&
            (query.isBlank() ||
                tx.title.contains(query, ignoreCase = true) ||
                tx.note.contains(query, ignoreCase = true) ||
                tx.category.labelAr.contains(query))
    }
    val grouped = visible
        .groupBy { YearMonth.from(it.date) }
        .entries
        .sortedByDescending { it.key }

    ScreenScaffold(
        title = "الحركات",
        subtitle = if (transactions.isEmpty()) "ما في حركات بعد"
        else "${visible.size} من ${transactions.size} حركة — اضغط أي حركة لتعديلها",
        onOpenSettings = onOpenSettings,
    ) {
        if (transactions.isEmpty()) {
            item {
                EmptyState(
                    title = "ما في حركات بعد",
                    message = "استورد كشف حساب CSV أو ضيف حركة يدوياً لتبدأ.",
                    onImport = onImport,
                    onAdd = onAdd,
                    onAddSample = { controller.addSampleData() },
                )
            }
            return@ScreenScaffold
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ابحث بالاسم أو الملاحظة أو التصنيف…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter == null,
                            onClick = { filter = null },
                            label = { Text("الكل (${transactions.size})") },
                        )
                    }
                    if (uncategorizedCount > 0) {
                        item {
                            FilterChip(
                                selected = filter == Category.UNCATEGORIZED,
                                onClick = {
                                    filter = if (filter == Category.UNCATEGORIZED) null
                                    else Category.UNCATEGORIZED
                                },
                                label = { Text("⚠ غير مصنّفة ($uncategorizedCount)") },
                            )
                        }
                    }
                    items(presentCategories.filter { it != Category.UNCATEGORIZED }) { cat ->
                        val count = transactions.count { it.category == cat }
                        FilterChip(
                            selected = filter == cat,
                            onClick = { filter = if (filter == cat) null else cat },
                            label = { Text("${cat.labelAr} ($count)") },
                        )
                    }
                }
                Button(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("إضافة حركة يدوية")
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ما في حركات مطابقة", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        MutedText("جرّب كلمة بحث تانية أو امسح الفلتر.", 14)
                        TextButton(onClick = { query = ""; filter = null }) {
                            Text("مسح البحث والفلتر")
                        }
                    }
                }
            }
        }

        grouped.forEach { (month, monthTx) ->
            val income = monthTx.filter { it.amountCents > 0 }.sumOf { it.amountCents }
            val expenses = -monthTx.filter { it.amountCents < 0 }.sumOf { it.amountCents }
            item(key = "header-$month") {
                Row {
                    Text(
                        monthLabelAr(month),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "دخل ${formatEuro(income)} • مصروف ${formatEuro(expenses)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    )
                }
            }
            items(monthTx, key = { it.id }) { tx ->
                TransactionRow(tx = tx, onClick = { editing = tx })
            }
        }
    }

    editing?.let { tx ->
        TransactionEditorDialog(
            existing = tx,
            allTransactions = transactions,
            onDismiss = { editing = null },
            onSaveNew = { _, _, _, _, _ -> },
            onSaveEdit = { updated, categoryChanged, applyToExisting ->
                controller.updateTransaction(updated, categoryChanged, applyToExisting)
            },
            onDelete = { controller.deleteTransaction(it.id) },
        )
    }
}

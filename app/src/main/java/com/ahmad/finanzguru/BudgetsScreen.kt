package com.ahmad.finanzguru

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Budget
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.formatAmountInput
import com.ahmad.finanzguru.data.formatEuro
import com.ahmad.finanzguru.data.monthLabelAr
import com.ahmad.finanzguru.data.parseEuroInput
import java.time.YearMonth

/** Categories that can have a monthly budget (expenses only). */
private val budgetableCategories = Category.entries.filter {
    it != Category.SALARY && it != Category.UNCATEGORIZED
}

@Composable
fun BudgetsScreen(
    controller: FinanceController,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val state = controller.state
    val currentMonth = YearMonth.now()
    val spentByCategory = remember(state.transactions) {
        state.transactions
            .filter { YearMonth.from(it.date) == currentMonth && it.amountCents < 0 }
            .groupBy { it.category }
            .mapValues { (_, v) -> -v.sumOf { it.amountCents } }
    }

    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var addingBudget by remember { mutableStateOf(false) }
    var editingSavings by remember { mutableStateOf(false) }
    var deletingBudget by remember { mutableStateOf<Budget?>(null) }

    ScreenScaffold(
        title = "الميزانية والادخار",
        subtitle = monthLabelAr(currentMonth),
        onOpenSettings = onOpenSettings,
    ) {
        item {
            val savings = state.savings
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "هدف الادخار 🎯",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { editingSavings = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل هدف الادخار")
                        }
                    }
                    if (savings.targetCents <= 0L) {
                        MutedText("لسا ما حددت هدف ادخار. اضغط القلم لتحديد الهدف والمبلغ المدّخر.", 14)
                        Button(
                            onClick = { editingSavings = true },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) { Text("تحديد هدف ادخار") }
                    } else {
                        val progress = (savings.savedCents.toFloat() / savings.targetCents.toFloat())
                            .coerceIn(0f, 1f)
                        Text(
                            "${formatEuro(savings.savedCents)} من ${formatEuro(savings.targetCents)}" +
                                " (${(progress * 100).toInt()}%)",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                        MutedText(
                            if (savings.savedCents >= savings.targetCents) {
                                "وصلت للهدف 🎉"
                            } else {
                                "باقي ${formatEuro(savings.targetCents - savings.savedCents)} للهدف."
                            },
                            14,
                        )
                        OutlinedButton(
                            onClick = { editingSavings = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("تعديل الهدف / المدّخر") }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("ميزانية التصنيفات")
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { addingBudget = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ميزانية جديدة")
                }
            }
        }

        if (state.budgets.isEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ما في ميزانيات بعد", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        MutedText(
                            "حدد سقف شهري لتصنيف (متل السوبرماركت أو المطاعم) " +
                                "ومنتابع مصروفك هالشهر مقابل السقف.",
                            14,
                        )
                        Button(
                            onClick = { addingBudget = true },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("إضافة أول ميزانية")
                        }
                        if (state.transactions.isEmpty()) {
                            TextButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                                Text("أو استورد حركاتك أولاً")
                            }
                            TextButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                                Text("أو ضيف حركة يدوياً")
                            }
                        }
                    }
                }
            }
        }

        items(
            state.budgets.sortedBy { it.category.labelAr },
            key = { it.category.name },
        ) { budget ->
            val spent = spentByCategory[budget.category] ?: 0L
            val over = spent > budget.limitCents
            val progress = if (budget.limitCents > 0) {
                (spent.toFloat() / budget.limitCents.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            categoryIcon(budget.category),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            budget.category.labelAr,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { editingBudget = budget }) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل ميزانية ${budget.category.labelAr}")
                        }
                        IconButton(onClick = { deletingBudget = budget }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "حذف ميزانية ${budget.category.labelAr}",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (over) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )
                    Text(
                        if (over) {
                            "تجاوزت الميزانية! صرفت ${formatEuro(spent)} من ${formatEuro(budget.limitCents)}" +
                                " (زيادة ${formatEuro(spent - budget.limitCents)})"
                        } else {
                            "صرفت ${formatEuro(spent)} من ${formatEuro(budget.limitCents)}" +
                                " • باقي ${formatEuro(budget.limitCents - spent)}"
                        },
                        fontSize = 14.sp,
                        fontWeight = if (over) FontWeight.Bold else FontWeight.Normal,
                        color = if (over) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }

    if (addingBudget) {
        BudgetDialog(
            existing = null,
            takenCategories = state.budgets.map { it.category }.toSet(),
            onDismiss = { addingBudget = false },
            onSave = { category, limit ->
                controller.setBudget(category, limit)
                addingBudget = false
            },
        )
    }
    editingBudget?.let { budget ->
        BudgetDialog(
            existing = budget,
            takenCategories = state.budgets.map { it.category }.toSet(),
            onDismiss = { editingBudget = null },
            onSave = { category, limit ->
                controller.setBudget(category, limit)
                editingBudget = null
            },
        )
    }
    deletingBudget?.let { budget ->
        ConfirmDialog(
            title = "حذف الميزانية؟",
            message = "رح تنحذف ميزانية «${budget.category.labelAr}» (${formatEuro(budget.limitCents)} شهرياً). الحركات نفسها ما بتتأثر.",
            confirmLabel = "حذف",
            onDismiss = { deletingBudget = null },
            onConfirm = {
                controller.deleteBudget(budget.category)
                deletingBudget = null
            },
        )
    }
    if (editingSavings) {
        SavingsDialog(
            targetCents = state.savings.targetCents,
            savedCents = state.savings.savedCents,
            onDismiss = { editingSavings = false },
            onSave = { target, saved ->
                controller.setSavings(target, saved)
                editingSavings = false
            },
        )
    }
}

@Composable
private fun BudgetDialog(
    existing: Budget?,
    takenCategories: Set<Category>,
    onDismiss: () -> Unit,
    onSave: (Category, Long) -> Unit,
) {
    val available = budgetableCategories.filter {
        it !in takenCategories || it == existing?.category
    }
    var category by remember { mutableStateOf(existing?.category ?: available.firstOrNull()) }
    var amountText by remember {
        mutableStateOf(existing?.let { formatAmountInput(it.limitCents) } ?: "")
    }
    var menuOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "ميزانية جديدة" else "تعديل الميزانية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (available.isEmpty()) {
                    Text("كل التصنيفات عندها ميزانية أصلاً. عدّل وحدة موجودة.")
                } else {
                    Box {
                        OutlinedButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(
                                "التصنيف: ${category?.labelAr ?: "—"}",
                                modifier = Modifier.weight(1f),
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "اختر تصنيفاً")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            available.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.labelAr) },
                                    leadingIcon = { Icon(categoryIcon(cat), contentDescription = null) },
                                    onClick = {
                                        category = cat
                                        menuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("السقف الشهري (€)") },
                        placeholder = { Text("300") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cents = parseEuroInput(amountText)
                    when {
                        category == null -> error = "اختر تصنيفاً."
                        cents == null || cents == 0L -> error = "المبلغ مو مفهوم. جرّب متل 300 أو 250,50"
                        else -> onSave(category!!, cents)
                    }
                },
                enabled = available.isNotEmpty(),
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
private fun SavingsDialog(
    targetCents: Long,
    savedCents: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit,
) {
    var targetText by remember {
        mutableStateOf(if (targetCents > 0) formatAmountInput(targetCents) else "")
    }
    var savedText by remember {
        mutableStateOf(if (savedCents > 0) formatAmountInput(savedCents) else "0")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("هدف الادخار") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("الهدف الكلي (€)") },
                    placeholder = { Text("5000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { savedText = it },
                    label = { Text("المدّخر حالياً (€)") },
                    placeholder = { Text("1250") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val target = parseEuroInput(targetText)
                val saved = parseEuroInput(savedText)
                when {
                    target == null || target == 0L -> error = "الهدف مو مفهوم. جرّب متل 5000"
                    saved == null -> error = "المبلغ المدّخر مو مفهوم."
                    else -> onSave(target, saved)
                }
            }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

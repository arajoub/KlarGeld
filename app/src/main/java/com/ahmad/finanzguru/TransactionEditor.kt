package com.ahmad.finanzguru

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.Transaction
import com.ahmad.finanzguru.data.categorise
import com.ahmad.finanzguru.data.formatAmountInput
import com.ahmad.finanzguru.data.formatDate
import com.ahmad.finanzguru.data.normalizePayee
import com.ahmad.finanzguru.data.parseEuroInput
import com.ahmad.finanzguru.data.parseUserDate
import java.time.LocalDate
import kotlin.math.abs

/**
 * Add (existing == null) or edit a transaction: type, title, amount, date,
 * category, note. Editing the category teaches a learned rule; the user
 * can choose to apply it to existing transactions from the same payee.
 * Delete (edit mode only) asks for confirmation first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorDialog(
    existing: Transaction?,
    allTransactions: List<Transaction>,
    onDismiss: () -> Unit,
    onSaveNew: (title: String, amountCents: Long, date: LocalDate, category: Category, note: String) -> Unit,
    onSaveEdit: (updated: Transaction, categoryChanged: Boolean, applyToExisting: Boolean) -> Unit,
    onDelete: (Transaction) -> Unit,
) {
    var isExpense by remember { mutableStateOf(existing == null || existing.amountCents < 0) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember {
        mutableStateOf(existing?.let { formatAmountInput(it.amountCents) } ?: "")
    }
    var dateText by remember {
        mutableStateOf(formatDate(existing?.date ?: LocalDate.now()))
    }
    var category by remember { mutableStateOf(existing?.category ?: Category.UNCATEGORIZED) }
    var categoryTouched by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var applyToExisting by remember { mutableStateOf(true) }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val categoryChanged = existing != null && category != existing.category
    val samePayeeCount = remember(title, existing, allTransactions) {
        val key = normalizePayee(title)
        allTransactions.count { it.id != existing?.id && it.payeeKey == key }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (existing == null) "إضافة حركة" else "تعديل الحركة",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (existing?.isSample == true) {
                    InfoPill(
                        "حركة تجريبية",
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                        MaterialTheme.colorScheme.secondary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isExpense,
                        onClick = { isExpense = true },
                        label = { Text("مصروف") },
                    )
                    FilterChip(
                        selected = !isExpense,
                        onClick = { isExpense = false },
                        label = { Text("دخل") },
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        // While adding, suggest a category from keywords until
                        // the user picks one manually.
                        if (existing == null && !categoryTouched) {
                            val cents = parseEuroInput(amountText) ?: 0L
                            category = categorise(it, if (isExpense) -abs(cents) else abs(cents))
                        }
                    },
                    label = { Text("العنوان / الجهة") },
                    placeholder = { Text("مثال: REWE أو Netflix") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (€)") },
                    placeholder = { Text("12,99") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("التاريخ (يوم.شهر.سنة)") },
                        placeholder = { Text("18.12.2026") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { dateText = formatDate(LocalDate.now()) }) {
                        Text("اليوم")
                    }
                }

                Box {
                    OutlinedButton(
                        onClick = { categoryMenuOpen = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(categoryIcon(category), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("التصنيف: ${category.labelAr}", modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "اختر تصنيفاً")
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false },
                    ) {
                        Category.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.labelAr) },
                                leadingIcon = { Icon(categoryIcon(cat), contentDescription = null) },
                                onClick = {
                                    category = cat
                                    categoryTouched = true
                                    categoryMenuOpen = false
                                },
                            )
                        }
                    }
                }

                if (categoryChanged && category != Category.UNCATEGORIZED) {
                    MutedText("رح نتذكّر إنو «${title.trim()}» تصنيفها ${category.labelAr} بالاستيراد الجاي.", 13)
                    if (samePayeeCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = applyToExisting,
                                onCheckedChange = { applyToExisting = it },
                            )
                            Text(
                                "طبّق كمان على $samePayeeCount حركة موجودة من نفس الجهة",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )

                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                }

                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val cents = parseEuroInput(amountText)
                        val date = parseUserDate(dateText)
                        when {
                            cleanTitle.isBlank() -> error = "اكتب عنوان الحركة."
                            cents == null || cents == 0L -> error = "المبلغ مو مفهوم. جرّب متل 12,99"
                            date == null -> error = "التاريخ مو مفهوم. جرّب متل 18.12.2026"
                            else -> {
                                val signed = if (isExpense) -cents else cents
                                if (existing == null) {
                                    onSaveNew(cleanTitle, signed, date, category, note.trim())
                                } else {
                                    onSaveEdit(
                                        existing.copy(
                                            title = cleanTitle,
                                            amountCents = signed,
                                            date = date,
                                            category = category,
                                            note = note.trim(),
                                        ),
                                        categoryChanged,
                                        applyToExisting,
                                    )
                                }
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text(if (existing == null) "إضافة" else "حفظ") }

                Row(modifier = Modifier.fillMaxWidth()) {
                    if (existing != null) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("حذف الحركة")
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("إلغاء") }
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "حذف الحركة؟",
            message = "رح تنحذف «${existing.title}» نهائياً من جهازك.",
            confirmLabel = "حذف",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete(existing)
                onDismiss()
            },
        )
    }
}

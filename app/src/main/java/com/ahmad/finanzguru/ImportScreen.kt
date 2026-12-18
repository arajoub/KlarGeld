package com.ahmad.finanzguru

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.CategoryRule
import com.ahmad.finanzguru.data.CsvParser
import com.ahmad.finanzguru.data.Transaction
import com.ahmad.finanzguru.data.splitFresh
import java.nio.charset.Charset

/**
 * CSV import: pick a file, preview with categorisation (learned rules
 * first, then keywords), adjust categories / drop rows, then confirm.
 * Duplicates against existing real transactions are skipped automatically.
 */
@Composable
fun ImportScreen(
    controller: FinanceController,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onShowTransactions: () -> Unit,
) {
    val context = LocalContext.current
    val state = controller.state
    var preview by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var previewOriginalCategories by remember { mutableStateOf<Map<Long, Category>>(emptyMap()) }
    var message by remember { mutableStateOf<String?>(null) }
    var importedCount by remember { mutableStateOf<Int?>(null) }
    var categoryMenuFor by remember { mutableStateOf<Transaction?>(null) }

    fun handleText(text: String) {
        importedCount = null
        val result = CsvParser.parse(
            text = text,
            firstId = state.nextId,
            rules = state.rules,
        )
        if (result.error != null) {
            message = result.error
            preview = emptyList()
            return
        }
        val (fresh, duplicates) = splitFresh(result.transactions, state.transactions)
        preview = fresh
        previewOriginalCategories = fresh.associate { it.id to it.category }
        val uncategorized = fresh.count { it.category == Category.UNCATEGORIZED }
        message = buildString {
            append("انقرأ ${result.transactions.size} حركة: ${fresh.size} جديدة")
            if (duplicates > 0) append("، $duplicates مكررة رح نتجاهلها")
            append(".")
            if (result.zeroAmountRows > 0) {
                append(
                    " ⚠️ ${result.zeroAmountRows} سطر مبلغه صفر — ما استوردناه. " +
                        "إذا هاد مو متوقّع، تأكد إنك مختار ملف CSV الصح من البنك."
                )
            }
            val otherSkips = result.skipReasons.filterKeys { it != "zero_amount" }
            if (otherSkips.isNotEmpty()) {
                val labels = mapOf(
                    "no_date" to "بدون تاريخ مقروء",
                    "no_amount" to "بدون مبلغ مقروء",
                    "no_title" to "بدون عنوان",
                    "state_skipped" to "ملغاة/مرتجعة",
                    "short_row" to "سطر ناقص",
                )
                append(" سطور ما انقرأت: ")
                append(otherSkips.entries.joinToString("، ") { (key, count) ->
                    "$count ${labels[key] ?: key}"
                })
                append(".")
            }
            if (uncategorized > 0) {
                append(" منها $uncategorized غير مصنّفة — اضغط أي حركة بالمعاينة لتصنيفها قبل الاستيراد.")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    decodeCsvBytes(input.readBytes())
                }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                message = "ما قدرت أقرأ الملف. تأكد إنو ملف CSV من البنك."
            } else {
                handleText(text)
            }
        }
    }

    ScreenScaffold(
        title = "استيراد كشف حساب",
        subtitle = "CSV — بيتحلّل على جهازك بس",
        onBack = onBack,
        onOpenSettings = onOpenSettings,
    ) {
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("بدون ربط بنك وبدون كلمة سر", fontWeight = FontWeight.Bold)
                    }
                    MutedText(
                        "نزّل كشف الحساب CSV من تطبيق بنكك وارفعه هون. الملف ما بيطلع " +
                            "من تلفونك، والتطبيق ما عنده صلاحية إنترنت أصلاً. " +
                            "الحركات المكررة بتنكشف وبتنتخطى تلقائياً.",
                        14,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("اختر ملف CSV من الجهاز")
                }
                OutlinedButton(
                    onClick = {
                        val text = runCatching {
                            context.assets.open("sample.csv").bufferedReader().readText()
                        }.getOrNull()
                        if (text == null) {
                            message = "ملف العينة مو موجود."
                        } else {
                            handleText(text)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                ) { Text("جرّب ملف العينة التجريبي") }
                MutedText("تنبيه: حركات ملف العينة بتنحفظ كحركات عادية (مو تجريبية) إذا أكّدت الاستيراد.")
            }
        }

        if (message != null) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (importedCount != null) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(message!!, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (importedCount != null) {
            item {
                Button(
                    onClick = onShowTransactions,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("عرض الحركات المستوردة") }
            }
        }

        if (preview.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("معاينة قبل الاستيراد (${preview.size})")
                    MutedText("اضغط أي حركة لتغيير تصنيفها، أو ✕ لحذفها من الاستيراد. تغيير التصنيف هون بيعلّم التطبيق للمرات الجاية.")
                }
            }
            items(preview, key = { it.id }) { tx ->
                Box {
                    TransactionRow(
                        tx = tx,
                        onClick = { categoryMenuFor = tx },
                        trailing = {
                            IconButton(
                                onClick = { preview = preview.filter { it.id != tx.id } }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "حذف من الاستيراد",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                    )
                    DropdownMenu(
                        expanded = categoryMenuFor?.id == tx.id,
                        onDismissRequest = { categoryMenuFor = null },
                    ) {
                        Category.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.labelAr) },
                                leadingIcon = { Icon(categoryIcon(cat), contentDescription = null) },
                                onClick = {
                                    preview = preview.map {
                                        if (it.id == tx.id) it.copy(category = cat) else it
                                    }
                                    categoryMenuFor = null
                                },
                            )
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            // Categories the user changed in the preview become learned rules.
                            val learned = preview
                                .filter { tx ->
                                    previewOriginalCategories[tx.id] != null &&
                                        previewOriginalCategories[tx.id] != tx.category &&
                                        tx.category != Category.UNCATEGORIZED
                                }
                                .map { CategoryRule(it.payeeKey, it.category) }
                            val count = preview.size
                            controller.importTransactions(preview, learned)
                            preview = emptyList()
                            previewOriginalCategories = emptyMap()
                            importedCount = count
                            message = "تم استيراد $count حركة وحفظها على جهازك ✅"
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) { Text("تأكيد استيراد ${preview.size} حركة") }
                    OutlinedButton(
                        onClick = {
                            preview = emptyList()
                            previewOriginalCategories = emptyMap()
                            message = "انلغى الاستيراد. ما انحفظ شي."
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("إلغاء المعاينة") }
                }
            }
        }

        item {
            MutedText(
                "الصيغ المدعومة: CSV من N26 وRevolut وWise وTrade Republic وDKB وING " +
                    "وSparkasse وComdirect وغيرها — إنجليزي أو ألماني، فاصلة منقوطة أو فاصلة، " +
                    "مبالغ متل 1.234,56 أو 1,234.56، ترميز UTF-8 أو Windows-1252. " +
                    "السطور اللي مبلغها صفر ما بتنستورد وبننبّهك عنها."
            )
        }
    }
}

/** German bank CSVs are often Windows-1252; fall back when UTF-8 breaks. */
private fun decodeCsvBytes(bytes: ByteArray): String {
    val utf8 = String(bytes, Charsets.UTF_8)
    return if (utf8.contains('\uFFFD')) {
        String(bytes, Charset.forName("windows-1252"))
    } else {
        utf8
    }
}

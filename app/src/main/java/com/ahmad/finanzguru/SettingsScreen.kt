package com.ahmad.finanzguru

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import com.ahmad.finanzguru.ui.AppTheme

@Composable
fun SettingsScreen(
    controller: FinanceController,
    onBack: () -> Unit,
) {
    val state = controller.state
    var confirmDeleteSample by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmClearRules by remember { mutableStateOf(false) }
    var confirmReAddSample by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        title = "الإعدادات",
        subtitle = "الثيم والبيانات",
        onBack = onBack,
    ) {
        if (notice != null) {
            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(notice!!, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item { SectionTitle("الثيم") }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTheme.entries.forEach { theme ->
                        ThemeRow(
                            theme = theme,
                            selected = theme == controller.theme,
                            onClick = {
                                controller.setTheme(theme)
                                notice = "انحفظ الثيم «${theme.labelAr}»."
                            },
                        )
                    }
                }
            }
        }

        item { SectionTitle("بياناتي") }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "عندك ${state.transactions.size} حركة " +
                            "(${state.realCount} حقيقية، ${state.sampleCount} تجريبية)، " +
                            "${state.budgets.size} ميزانية، " +
                            "${state.rules.size} قاعدة تصنيف متعلَّمة، " +
                            "${state.ignoredContracts.size} عقد متجاهَل.",
                        lineHeight = 22.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        MutedText(
                            "كل البيانات محفوظة على هالجهاز بس. ما في حساب، ما في سيرفر، " +
                                "والتطبيق ما عنده صلاحية إنترنت.",
                            13,
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.sampleCount > 0) {
                    OutlinedButton(
                        onClick = { confirmDeleteSample = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("حذف البيانات التجريبية بس (${state.sampleCount} حركة)")
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (state.sampleCount > 0) confirmReAddSample = true
                        else {
                            controller.addSampleData()
                            notice = "انضافت البيانات التجريبية. بتقدر تحذفها من هون بأي وقت."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        if (state.sampleCount > 0) "إعادة توليد البيانات التجريبية"
                        else "إضافة بيانات تجريبية للتجربة"
                    )
                }
                if (state.rules.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { confirmClearRules = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("مسح قواعد التصنيف المتعلَّمة (${state.rules.size})") }
                }
                Button(
                    onClick = { confirmDeleteAll = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("حذف كل البيانات")
                }
            }
        }

        item { SectionTitle("عن التطبيق") }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("KlarGeld — الإصدار 2.0", fontWeight = FontWeight.Bold)
                    }
                    MutedText(
                        "متابعة مصاريف بدون ربط بنك: استيراد CSV، تصنيف بيتعلّم منك، " +
                            "كشف عقود وخصومات جاية، ميزانيات وهدف ادخار. " +
                            "بياناتك بتضل على جهازك وما بتطلع منو.",
                        14,
                    )
                }
            }
        }
    }

    if (confirmDeleteSample) {
        ConfirmDialog(
            title = "حذف البيانات التجريبية؟",
            message = "رح تنحذف ${state.sampleCount} حركة تجريبية بس. حركاتك الحقيقية والميزانيات والقواعد ما بتتأثر.",
            confirmLabel = "حذف التجريبي",
            onDismiss = { confirmDeleteSample = false },
            onConfirm = {
                controller.deleteSampleData()
                confirmDeleteSample = false
                notice = "انحذفت البيانات التجريبية."
            },
        )
    }
    if (confirmReAddSample) {
        ConfirmDialog(
            title = "إعادة توليد البيانات التجريبية؟",
            message = "رح تنحذف الحركات التجريبية الحالية وتنضاف مجموعة جديدة بتورايخ حديثة. حركاتك الحقيقية ما بتتأثر.",
            confirmLabel = "إعادة توليد",
            onDismiss = { confirmReAddSample = false },
            onConfirm = {
                controller.addSampleData()
                confirmReAddSample = false
                notice = "انولّدت بيانات تجريبية جديدة."
            },
        )
    }
    if (confirmClearRules) {
        ConfirmDialog(
            title = "مسح قواعد التصنيف؟",
            message = "رح تنمسح ${state.rules.size} قاعدة تعلّمها التطبيق من تصحيحاتك. الحركات الحالية بتضل متل ما هي، بس الاستيراد الجاي رح يعتمد على التصنيف التلقائي بس.",
            confirmLabel = "مسح القواعد",
            onDismiss = { confirmClearRules = false },
            onConfirm = {
                controller.clearLearnedRules()
                confirmClearRules = false
                notice = "انمسحت قواعد التصنيف المتعلَّمة."
            },
        )
    }
    if (confirmDeleteAll) {
        ConfirmDialog(
            title = "حذف كل البيانات؟",
            message = "رح ينحذف كل شي نهائياً من هالجهاز: ${state.transactions.size} حركة، " +
                "الميزانيات، هدف الادخار، قواعد التصنيف والعقود المتجاهَلة. " +
                "الثيم بيضل. هالخطوة ما بتتراجع.",
            confirmLabel = "حذف كل شي",
            onDismiss = { confirmDeleteAll = false },
            onConfirm = {
                controller.deleteAllData()
                confirmDeleteAll = false
                notice = "انحذفت كل البيانات. التطبيق فاضي هلأ."
            },
        )
    }
}

@Composable
private fun ThemeRow(theme: AppTheme, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.background)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) theme.primary else Color.Gray.copy(alpha = 0.3f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(theme.gradientBrush())
        )
        Spacer(Modifier.width(12.dp))
        Text(
            theme.labelAr,
            color = if (theme.dark) Color.White else Color.Black,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "الثيم الحالي", tint = theme.primary)
        }
    }
}

@Composable
fun ThemePickerDialog(
    current: AppTheme,
    onDismiss: () -> Unit,
    onPick: (AppTheme) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر الثيم", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTheme.entries.forEach { theme ->
                    ThemeRow(theme = theme, selected = theme == current) { onPick(theme) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        },
    )
}

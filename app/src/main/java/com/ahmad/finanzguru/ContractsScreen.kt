package com.ahmad.finanzguru

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Contract
import com.ahmad.finanzguru.data.detectContracts
import com.ahmad.finanzguru.data.formatDate
import com.ahmad.finanzguru.data.formatEuro
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun ContractsScreen(
    controller: FinanceController,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val state = controller.state
    val today = LocalDate.now()
    val all = remember(state.transactions) { detectContracts(state.transactions, today) }
    val active = all.filter { it.key !in state.ignoredContracts }
    val ignored = all.filter { it.key in state.ignoredContracts }
    val totalMonthly = active.sumOf { it.monthlyCents }

    ScreenScaffold(
        title = "العقود والاشتراكات",
        subtitle = "مكتشفة تلقائياً من الحركات المتكررة",
        onOpenSettings = onOpenSettings,
    ) {
        if (state.transactions.isEmpty()) {
            item {
                EmptyState(
                    title = "ما في بيانات بعد",
                    message = "بعد ما تستورد حركاتك أو تضيفها، منكشف العقود والاشتراكات المتكررة تلقائياً.",
                    onImport = onImport,
                    onAdd = onAdd,
                    onAddSample = { controller.addSampleData() },
                )
            }
            return@ScreenScaffold
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "مجموع الخصومات الشهرية المتوقعة",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Text(formatEuro(totalMonthly), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    MutedText(
                        "${active.size} عقد / اشتراك نشط" +
                            if (ignored.isNotEmpty()) " • ${ignored.size} متجاهَل" else ""
                    )
                }
            }
        }

        if (active.isEmpty() && ignored.isEmpty()) {
            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ما اكتشفنا عقود بعد", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        MutedText(
                            "العقود بتنكشف لما تتكرر نفس الجهة شهرياً (إيجار، تأمين، اشتراكات…). " +
                                "استورد كشف شهرين أو أكتر لتظهر.",
                            14,
                        )
                    }
                }
            }
        }

        items(active, key = { it.key }) { contract ->
            ContractCard(
                contract = contract,
                today = today,
                ignored = false,
                onToggleIgnored = { controller.setContractIgnored(contract.key, true) },
            )
        }

        if (ignored.isNotEmpty()) {
            item { SectionTitle("متجاهَلة / ملغية (${ignored.size})") }
            item {
                MutedText("هدول ما بينحسبوا بالمجموع ولا بالخصومات الجاية. بتقدر ترجّع أي واحد.")
            }
            items(ignored, key = { "ignored-${it.key}" }) { contract ->
                ContractCard(
                    contract = contract,
                    today = today,
                    ignored = true,
                    onToggleIgnored = { controller.setContractIgnored(contract.key, false) },
                )
            }
        }

        item {
            MutedText(
                "التقدير شهري: الخصم الجاي = آخر خصم + شهر. إذا عقدك سنوي أو ألغيتو، " +
                    "اضغط «تجاهل» ليطلع من الحسابات."
            )
        }
    }
}

@Composable
private fun ContractCard(
    contract: Contract,
    today: LocalDate,
    ignored: Boolean,
    onToggleIgnored: () -> Unit,
) {
    val daysUntil = ChronoUnit.DAYS.between(today, contract.nextDate)
    val whenText = when {
        daysUntil <= 0L -> "اليوم"
        daysUntil == 1L -> "بكرا"
        daysUntil <= 30L -> "بعد $daysUntil يوم"
        else -> formatDate(contract.nextDate)
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        categoryIcon(contract.category),
                        contentDescription = contract.category.labelAr,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(contract.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    MutedText(
                        "${contract.category.labelAr} • ظهر ${contract.occurrences} مرة • " +
                            "آخر خصم ${formatDate(contract.lastDate)}",
                        12,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatEuro(contract.monthlyCents), fontWeight = FontWeight.Bold)
                    MutedText("شهرياً", 12)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (ignored) "متجاهَل — ما بينحسب"
                    else "الخصم الجاي: ${formatDate(contract.nextDate)} ($whenText)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (!ignored && daysUntil <= 7L) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onToggleIgnored) {
                    Icon(
                        if (ignored) Icons.Filled.Undo else Icons.Filled.Block,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (ignored) "إعادة تفعيل" else "تجاهل / ملغي")
                }
            }
        }
    }
}

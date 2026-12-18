package com.ahmad.finanzguru

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.CsvParser
import com.ahmad.finanzguru.data.SampleData
import com.ahmad.finanzguru.data.Transaction
import com.ahmad.finanzguru.data.detectContracts
import com.ahmad.finanzguru.data.formatDate
import com.ahmad.finanzguru.data.formatEuro
import com.ahmad.finanzguru.ui.AppTheme
import com.ahmad.finanzguru.ui.FinanzguruTheme
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

enum class Screen(val labelAr: String, val icon: ImageVector) {
    ONBOARDING("البداية", Icons.Filled.Home),
    OVERVIEW("نظرة عامة", Icons.Filled.Home),
    TRANSACTIONS("الحركات", Icons.Filled.List),
    UPLOAD("رفع ملف", Icons.Filled.Add),
    CONTRACTS("العقود", Icons.Filled.Description),
    ANALYSIS("التحليل", Icons.Filled.PieChart),
}

fun categoryIcon(category: Category): ImageVector = when (category) {
    Category.SALARY -> Icons.Filled.Work
    Category.GROCERIES -> Icons.Filled.ShoppingCart
    Category.RENT -> Icons.Filled.Home
    Category.INSURANCE -> Icons.Filled.Shield
    Category.SUBSCRIPTION -> Icons.Filled.Subscriptions
    Category.TRANSPORT -> Icons.Filled.DirectionsCar
    Category.SHOPPING -> Icons.Filled.ShoppingBag
    Category.FOOD -> Icons.Filled.Restaurant
    Category.HEALTH -> Icons.Filled.Favorite
    Category.UTILITIES -> Icons.Filled.ReceiptLong
    Category.TRANSFER -> Icons.Filled.SwapHoriz
    Category.OTHER -> Icons.Filled.AccountBalanceWallet
}

@Composable
fun FinanzguruApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("finanzguru", Context.MODE_PRIVATE) }
    var theme by remember {
        mutableStateOf(
            runCatching { AppTheme.valueOf(prefs.getString("theme", AppTheme.EMERALD_GLASS.name)!!) }
                .getOrDefault(AppTheme.EMERALD_GLASS)
        )
    }
    var screen by remember { mutableStateOf(Screen.ONBOARDING) }
    var showThemes by remember { mutableStateOf(false) }
    val transactions = remember { mutableStateListOf<Transaction>().apply { addAll(SampleData.transactions) } }
    var savingsGoalEuros by remember { mutableStateOf(5000f) }
    var savingsCurrentEuros by remember { mutableStateOf(1250f) }

    FinanzguruTheme(theme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(Modifier.fillMaxSize()) {
                    val hazeState = rememberHazeState()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState)
                    ) {
                        when (screen) {
                            Screen.ONBOARDING -> OnboardingScreen(
                                theme = theme,
                                onStart = { screen = Screen.OVERVIEW },
                                onPickTheme = { showThemes = true },
                            )
                            Screen.OVERVIEW -> OverviewScreen(
                                theme = theme,
                                transactions = transactions,
                                onPickTheme = { showThemes = true },
                                onUpload = { screen = Screen.UPLOAD },
                                onContracts = { screen = Screen.CONTRACTS },
                            )
                            Screen.TRANSACTIONS -> TransactionsScreen(
                                transactions = transactions,
                                onCategoryChange = { tx, cat ->
                                    val i = transactions.indexOfFirst { it.id == tx.id }
                                    if (i >= 0) transactions[i] = tx.copy(category = cat)
                                },
                            )
                            Screen.UPLOAD -> UploadScreen(
                                existing = transactions,
                                onImport = { newOnes ->
                                    transactions.addAll(0, newOnes)
                                    transactions.sortByDescending { it.date }
                                },
                                onDone = { screen = Screen.TRANSACTIONS },
                            )
                            Screen.CONTRACTS -> ContractsScreen(transactions)
                            Screen.ANALYSIS -> AnalysisScreen(
                                theme = theme,
                                transactions = transactions,
                                goalEuros = savingsGoalEuros,
                                currentEuros = savingsCurrentEuros,
                                onGoalChange = { savingsGoalEuros = it },
                                onCurrentChange = { savingsCurrentEuros = it },
                            )
                        }
                    }
                    if (screen != Screen.ONBOARDING) {
                        FloatingGlassNav(
                            theme = theme,
                            hazeState = hazeState,
                            current = screen,
                            onSelect = { screen = it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                }
            }
            if (showThemes) {
                ThemePickerDialog(
                    current = theme,
                    onDismiss = { showThemes = false },
                    onPick = {
                        theme = it
                        prefs.edit().putString("theme", it.name).apply()
                        showThemes = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ThemePickerDialog(current: AppTheme, onDismiss: () -> Unit, onPick: (AppTheme) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختر الثيم") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTheme.entries.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(t.background)
                            .border(
                                width = if (t == current) 2.dp else 1.dp,
                                color = if (t == current) t.primary else Color.Gray.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable { onPick(t) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(t.gradientBrush())
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            t.labelAr,
                            color = if (t.dark) Color.White else Color.Black,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (t == current) Icon(Icons.Filled.CheckCircle, null, tint = t.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun FloatingGlassNav(
    theme: AppTheme,
    hazeState: dev.chrisbanes.haze.HazeState,
    current: Screen,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(30.dp)
    val items = listOf(Screen.OVERVIEW, Screen.TRANSACTIONS, Screen.UPLOAD, Screen.CONTRACTS, Screen.ANALYSIS)
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, shape)
                .clip(shape)
                // Real backdrop blur (Haze): content scrolls underneath and shows through.
                .hazeEffect(
                    state = hazeState,
                    style = HazeMaterials.regular(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    ),
                )
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), shape)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                if (item == Screen.UPLOAD) {
                    // Raised circular upload button in the middle.
                    Box(
                        modifier = Modifier
                            .offset(y = (-16).dp)
                            .size(58.dp)
                            .shadow(12.dp, CircleShape)
                            .clip(CircleShape)
                            .background(theme.gradientBrush())
                            .clickable { onSelect(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = item.labelAr, tint = Color.White)
                    }
                } else {
                    val selected = current == item
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else Color.Transparent
                            )
                            .clickable { onSelect(item) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.labelAr,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                        Text(
                            item.labelAr,
                            fontSize = 11.sp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenScaffold(
    title: String,
    subtitle: String? = null,
    action: @Composable (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    }
                }
                action?.invoke()
            }
        }
        item { content(PaddingValues(0.dp)) }
    }
}

@Composable
private fun SampleChip() {
    AssistChip(onClick = {}, label = { Text("بيانات تجريبية للعرض") })
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                RoundedCornerShape(24.dp),
            ),
    ) {
        Box(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun OnboardingScreen(theme: AppTheme, onStart: () -> Unit, onPickTheme: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.gradientBrush()),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.TrendingUp, null, tint = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Finanzguru", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("نموذج أولي — بدون ربط بنك", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPickTheme) { Icon(Icons.Filled.Palette, "الثيمات") }
        }
        SampleChip()
        Text(
            "ارفع كشف حسابك كملف، وشوف وين راحت مصاريك.",
            fontSize = 30.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "ما في ربط بنك وما في كلمة سر بنك أبداً. الملف بيتحلّل على تلفونك بس، " +
                "وبيتصنّف تلقائياً، وبيكشف العقود والخصومات الجاية.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            lineHeight = 24.sp,
        )
        listOf(
            Icons.Filled.Lock to "خصوصية كاملة: لا سيرفر ولا رفع بيانات",
            Icons.Filled.UploadFile to "استيراد CSV من البنك مع منع تكرار",
            Icons.Filled.Notifications to "تنبيه قبل خصم العقود والاشتراكات",
            Icons.Filled.Palette to "6 ثيمات وقائمة سفلية زجاجية عائمة",
        ).forEach { (icon, text) ->
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(text, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text("ابدأ بالبيانات التجريبية", fontSize = 17.sp) }
        Text(
            "الأرقام اللي رح تشوفها تجريبية للعرض، مو حسابك الحقيقي.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun OverviewScreen(
    theme: AppTheme,
    transactions: List<Transaction>,
    onPickTheme: () -> Unit,
    onUpload: () -> Unit,
    onContracts: () -> Unit,
) {
    val balance = transactions.sumOf { it.amountCents }
    val latestMonth = transactions.maxOfOrNull { YearMonth.from(it.date) } ?: YearMonth.now()
    val monthTx = transactions.filter { YearMonth.from(it.date) == latestMonth }
    val income = monthTx.filter { it.amountCents > 0 }.sumOf { it.amountCents }
    val expenses = -monthTx.filter { it.amountCents < 0 }.sumOf { it.amountCents }
    val contracts = remember(transactions) { detectContracts(transactions) }
    val next = contracts.firstOrNull { it.nextDate >= LocalDate.now() } ?: contracts.firstOrNull()
    val byCategory = monthTx.filter { it.amountCents < 0 }
        .groupBy { it.category }
        .mapValues { (_, v) -> -v.sumOf { it.amountCents } }
        .entries.sortedByDescending { it.value }
        .take(4)
    val maxCat = byCategory.maxOfOrNull { it.value } ?: 1L

    ScreenScaffold(
        title = "نظرة عامة",
        subtitle = "أهلاً أحمد 👋",
        action = { IconButton(onClick = onPickTheme) { Icon(Icons.Filled.Palette, "الثيمات") } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SampleChip()
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(theme.gradientBrush())
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الرصيد التقريبي", color = Color.White.copy(alpha = 0.85f))
                    Text(formatEuro(balance), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text("دخل الشهر: ${formatEuro(income)}", color = Color.White)
                        Text("مصروف الشهر: ${formatEuro(expenses)}", color = Color.White)
                    }
                }
            }
            if (next != null) {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("خصم جاي قريباً", fontWeight = FontWeight.Bold)
                            Text(
                                "${next.title} — ${formatEuro(next.monthlyCents)} بتاريخ ${formatDate(next.nextDate)}",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                            )
                        }
                        TextButton(onClick = onContracts) { Text("العقود") }
                    }
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("وين راح المصروف هالشهر؟", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    byCategory.forEach { (cat, amount) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Icon(categoryIcon(cat), null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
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
            Button(onClick = onUpload, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Filled.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                Text("ارفع كشف حساب CSV")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionsScreen(
    transactions: List<Transaction>,
    onCategoryChange: (Transaction, Category) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<Category?>(null) }
    val visible = transactions.filter {
        (filter == null || it.category == filter) &&
            (query.isBlank() || it.title.contains(query, ignoreCase = true))
    }
    ScreenScaffold(title = "الحركات", subtitle = "${visible.size} حركة") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SampleChip()
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث عن حركة…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == null,
                        onClick = { filter = null },
                        label = { Text("الكل") },
                    )
                }
                items(Category.entries) { cat ->
                    FilterChip(
                        selected = filter == cat,
                        onClick = { filter = if (filter == cat) null else cat },
                        label = { Text(cat.labelAr) },
                    )
                }
            }
            if (visible.isEmpty()) {
                Text("ما في حركات مطابقة.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
            visible.forEach { tx -> TransactionRow(tx, onCategoryChange) }
        }
    }
}

@Composable
private fun TransactionRow(tx: Transaction, onCategoryChange: (Transaction, Category) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) { Icon(categoryIcon(tx.category), null, tint = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(tx.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    formatDate(tx.date) + if (tx.isSample) " • تجريبي" else "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
                Box {
                    AssistChip(
                        onClick = { menuOpen = true },
                        label = { Text(tx.category.labelAr, fontSize = 12.sp) },
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        Category.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.labelAr) },
                                onClick = {
                                    onCategoryChange(tx, cat)
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
            }
            Text(
                formatEuro(tx.amountCents),
                fontWeight = FontWeight.Bold,
                color = if (tx.amountCents >= 0) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun UploadScreen(
    existing: List<Transaction>,
    onImport: (List<Transaction>) -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var duplicates by remember { mutableStateOf(0) }
    var skipped by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }

    fun handleText(text: String) {
        val result = CsvParser.parse(text)
        if (result.error != null) {
            message = result.error
            preview = emptyList()
            return
        }
        val existingKeys = existing.map { it.dedupeKey }.toSet()
        val seen = mutableSetOf<String>()
        val fresh = mutableListOf<Transaction>()
        var dup = 0
        for (tx in result.transactions) {
            if (tx.dedupeKey in existingKeys || !seen.add(tx.dedupeKey)) dup++ else fresh += tx
        }
        preview = fresh
        duplicates = dup
        skipped = result.skippedRows
        message = "انقرأ ${result.transactions.size} حركة: ${fresh.size} جديدة، $dup مكررة رح نتجاهلها" +
            if (skipped > 0) "، و$skipped سطر ما انقرأ." else "."
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()
            if (text.isNullOrBlank()) message = "ما قدرت أقرأ الملف." else handleText(text)
        }
    }

    ScreenScaffold(title = "رفع ملف البنك", subtitle = "CSV — بيتحلّل على جهازك بس") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("بدون ربط بنك وبدون كلمة سر", fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "نزّل كشف الحساب CSV من تطبيق بنكك وارفعه هون. " +
                            "الملف ما بيطلع من تلفونك، والتطبيق ما عنده صلاحية إنترنت أصلاً.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        lineHeight = 22.sp,
                    )
                }
            }
            Button(
                onClick = { picker.launch(arrayOf("text/*", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Filled.UploadFile, null)
                Spacer(Modifier.width(8.dp))
                Text("اختر ملف CSV من الجهاز")
            }
            OutlinedButton(
                onClick = {
                    val text = runCatching {
                        context.assets.open("sample.csv").bufferedReader().readText()
                    }.getOrNull()
                    if (text == null) message = "ملف العينة مو موجود." else handleText(text)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text("جرّب ملف العينة التجريبي") }

            if (message != null) {
                GlassCard { Text(message!!, lineHeight = 22.sp) }
            }

            if (preview.isNotEmpty()) {
                Text("معاينة قبل الاستيراد (${preview.size})", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                preview.take(20).forEach { tx ->
                    TransactionRow(tx) { _, _ -> }
                }
                if (preview.size > 20) Text("… و${preview.size - 20} حركة تانية")
                Button(
                    onClick = {
                        onImport(preview)
                        message = "تم استيراد ${preview.size} حركة ✅"
                        preview = emptyList()
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                ) { Text("تأكيد الاستيراد") }
            }
            Text(
                "الصيغ المدعومة هلأ: CSV بأعمدة Buchungstag / Verwendungszweck / Betrag " +
                    "(فاصلة منقوطة أو فاصلة، مبالغ ألمانية متل 1.234,56). " +
                    "CAMT وMT940 وPDF مخططين لمرحلة تانية.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun ContractsScreen(transactions: List<Transaction>) {
    val contracts = remember(transactions) { detectContracts(transactions) }
    val totalMonthly = contracts.sumOf { it.monthlyCents }
    ScreenScaffold(title = "العقود والاشتراكات", subtitle = "مكتشفة تلقائياً من الحركات المتكررة") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SampleChip()
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("مجموع الخصومات الشهرية المتوقعة", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Text(formatEuro(totalMonthly), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("${contracts.size} عقد / اشتراك", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
            }
            contracts.forEach { contract ->
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(categoryIcon(contract.category), null, tint = MaterialTheme.colorScheme.secondary) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(contract.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                "${contract.category.labelAr} • ظهر ${contract.occurrences} مرة • الخصم الجاي ${formatDate(contract.nextDate)}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatEuro(contract.monthlyCents), fontWeight = FontWeight.Bold)
                            Text("شهرياً", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                        }
                    }
                }
            }
            Text(
                "التنبيهات الحقيقية (إشعار قبل الخصم) مخططة للنسخة الجاية.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            )
        }
    }
}

@Composable
private fun AnalysisScreen(
    theme: AppTheme,
    transactions: List<Transaction>,
    goalEuros: Float,
    currentEuros: Float,
    onGoalChange: (Float) -> Unit,
    onCurrentChange: (Float) -> Unit,
) {
    val months = transactions
        .groupBy { YearMonth.from(it.date) }
        .entries.sortedBy { it.key }
        .takeLast(6)
    val maxExpense = months.maxOfOrNull { (_, txs) -> abs(txs.filter { it.amountCents < 0 }.sumOf { it.amountCents }) } ?: 1L
    val latestMonth = transactions.maxOfOrNull { YearMonth.from(it.date) }
    val byCategory = transactions
        .filter { YearMonth.from(it.date) == latestMonth && it.amountCents < 0 }
        .groupBy { it.category }
        .mapValues { (_, v) -> -v.sumOf { it.amountCents } }
        .entries.sortedByDescending { it.value }
    val totalExpenses = byCategory.sumOf { it.value }.coerceAtLeast(1L)
    val progress = (currentEuros / goalEuros.coerceAtLeast(1f)).coerceIn(0f, 1f)

    ScreenScaffold(title = "التحليل الشهري", subtitle = "مصاريفك وهدف الادخار") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SampleChip()
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("المصروف الشهري", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    months.forEach { (month, txs) ->
                        val expense = abs(txs.filter { it.amountCents < 0 }.sumOf { it.amountCents })
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Text("${month.monthValue}/${month.year}", Modifier.weight(1f))
                                Text(formatEuro(expense), fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(expense.toFloat() / maxExpense.toFloat())
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(theme.gradientBrush())
                                )
                            }
                        }
                    }
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("توزيع مصروف آخر شهر", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    byCategory.forEach { (cat, amount) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(categoryIcon(cat), null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(cat.labelAr, Modifier.weight(1f))
                            Text("${amount * 100 / totalExpenses}%", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                            Spacer(Modifier.width(10.dp))
                            Text(formatEuro(amount), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("هدف الادخار 🎯", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        "${formatEuro((currentEuros * 100).toLong())} من ${formatEuro((goalEuros * 100).toLong())} (${(progress * 100).toInt()}%)",
                        fontSize = 16.sp,
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)),
                    )
                    Text("المدّخر حالياً", fontSize = 13.sp)
                    Slider(
                        value = currentEuros,
                        onValueChange = onCurrentChange,
                        valueRange = 0f..10000f,
                    )
                    Text("الهدف", fontSize = 13.sp)
                    Slider(
                        value = goalEuros,
                        onValueChange = onGoalChange,
                        valueRange = 1000f..20000f,
                    )
                }
            }
        }
    }
}

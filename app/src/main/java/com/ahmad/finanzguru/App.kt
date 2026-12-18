package com.ahmad.finanzguru

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmad.finanzguru.data.AppState
import com.ahmad.finanzguru.data.Budget
import com.ahmad.finanzguru.data.Category
import com.ahmad.finanzguru.data.CategoryRule
import com.ahmad.finanzguru.data.FileStore
import com.ahmad.finanzguru.data.SampleData
import com.ahmad.finanzguru.data.SampleState
import com.ahmad.finanzguru.data.SavingsGoal
import com.ahmad.finanzguru.data.Transaction
import com.ahmad.finanzguru.ui.AppTheme
import com.ahmad.finanzguru.ui.FinanzguruTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate

enum class Screen(val labelAr: String, val icon: ImageVector) {
    ONBOARDING("البداية", Icons.Filled.Home),
    OVERVIEW("رئيسية", Icons.Filled.Home),
    TRANSACTIONS("حركات", Icons.Filled.List),
    CONTRACTS("عقود", Icons.Filled.Description),
    BUDGETS("ميزانية", Icons.Filled.Savings),
    ANALYSIS("تحليل", Icons.Filled.BarChart),
    IMPORT("استيراد", Icons.Filled.UploadFile),
    SETTINGS("الإعدادات", Icons.Filled.Settings),
}

/**
 * Holds the whole app state and persists every mutation immediately to
 * the local file store, so nothing is lost when the app is closed.
 */
class FinanceController(context: Context) {

    private val store = FileStore(context.applicationContext)

    var state: AppState by mutableStateOf(loadInitial(context))
        private set

    private fun loadInitial(context: Context): AppState {
        store.load()?.let { return it }
        // First launch of v2: carry over the theme chosen in the prototype.
        val legacyTheme = context
            .getSharedPreferences("finanzguru", Context.MODE_PRIVATE)
            .getString("theme", null)
        return if (legacyTheme != null) AppState(themeName = legacyTheme) else AppState()
    }

    val theme: AppTheme
        get() = runCatching { AppTheme.valueOf(state.themeName) }
            .getOrDefault(AppTheme.EMERALD_GLASS)

    private fun update(transform: (AppState) -> AppState) {
        state = transform(state)
        store.save(state)
    }

    private fun sorted(transactions: List<Transaction>): List<Transaction> =
        transactions.sortedWith(
            compareByDescending<Transaction> { it.date }.thenByDescending { it.id }
        )

    private fun withRule(rules: List<CategoryRule>, payeeKey: String, category: Category): List<CategoryRule> =
        if (category == Category.UNCATEGORIZED || payeeKey.isBlank()) rules
        else rules.filter { it.payeeKey != payeeKey } + CategoryRule(payeeKey, category)

    fun setTheme(theme: AppTheme) = update { it.copy(themeName = theme.name) }

    /** First-launch choice: sample data, empty start, or straight to import. */
    fun completeOnboarding(withSample: Boolean) = update { current ->
        if (withSample && current.sampleCount == 0) {
            val sample = SampleData.transactions(firstId = current.nextId)
            current.copy(
                onboarded = true,
                transactions = sorted(current.transactions + sample),
                sampleState = SampleState.PRESENT,
                nextId = current.nextId + sample.size,
            )
        } else {
            current.copy(onboarded = true)
        }
    }

    fun addTransaction(
        title: String,
        amountCents: Long,
        date: LocalDate,
        category: Category,
        note: String,
    ) = update { current ->
        val tx = Transaction(
            id = current.nextId,
            date = date,
            title = title,
            amountCents = amountCents,
            category = category,
            isSample = false,
            note = note,
        )
        current.copy(
            transactions = sorted(current.transactions + tx),
            rules = withRule(current.rules, tx.payeeKey, category),
            nextId = current.nextId + 1,
        )
    }

    fun updateTransaction(
        updated: Transaction,
        categoryChanged: Boolean,
        applyToExisting: Boolean,
    ) = update { current ->
        val original = current.transactions.firstOrNull { it.id == updated.id }
        val matchKeys = setOfNotNull(
            original?.payeeKey,
            updated.payeeKey,
        )
        val transactions = current.transactions.map { tx ->
            when {
                tx.id == updated.id -> updated
                categoryChanged && applyToExisting && tx.payeeKey in matchKeys ->
                    tx.copy(category = updated.category)
                else -> tx
            }
        }
        current.copy(
            transactions = sorted(transactions),
            rules = if (categoryChanged) {
                withRule(current.rules, updated.payeeKey, updated.category)
            } else {
                current.rules
            },
        )
    }

    fun deleteTransaction(id: Long) = update { current ->
        val remaining = current.transactions.filter { it.id != id }
        current.copy(
            transactions = remaining,
            sampleState = when {
                remaining.any { it.isSample } -> SampleState.PRESENT
                current.sampleState == SampleState.PRESENT -> SampleState.REMOVED
                else -> current.sampleState
            },
        )
    }

    fun importTransactions(
        imported: List<Transaction>,
        learnedRules: List<CategoryRule>,
    ) = update { current ->
        var rules = current.rules
        for (rule in learnedRules) {
            rules = withRule(rules, rule.payeeKey, rule.category)
        }
        val maxImportedId = imported.maxOfOrNull { it.id } ?: 0L
        current.copy(
            transactions = sorted(current.transactions + imported),
            rules = rules,
            nextId = maxOf(current.nextId, maxImportedId + 1),
        )
    }

    fun setBudget(category: Category, limitCents: Long) = update { current ->
        current.copy(
            budgets = current.budgets.filter { it.category != category } +
                Budget(category, limitCents)
        )
    }

    fun deleteBudget(category: Category) = update { current ->
        current.copy(budgets = current.budgets.filter { it.category != category })
    }

    fun setSavings(targetCents: Long, savedCents: Long) = update { current ->
        current.copy(savings = SavingsGoal(targetCents, savedCents))
    }

    fun setContractIgnored(contractKey: String, ignored: Boolean) = update { current ->
        current.copy(
            ignoredContracts = if (ignored) {
                current.ignoredContracts + contractKey
            } else {
                current.ignoredContracts - contractKey
            }
        )
    }

    /** Deletes ONLY the sample transactions; real data is untouched. */
    fun deleteSampleData() = update { current ->
        current.copy(
            transactions = current.transactions.filter { !it.isSample },
            sampleState = SampleState.REMOVED,
        )
    }

    /** (Re-)adds fresh sample data, replacing any existing sample rows. */
    fun addSampleData() = update { current ->
        val withoutSample = current.transactions.filter { !it.isSample }
        val sample = SampleData.transactions(firstId = current.nextId)
        current.copy(
            transactions = sorted(withoutSample + sample),
            sampleState = SampleState.PRESENT,
            nextId = current.nextId + sample.size,
        )
    }

    /** Deletes everything except the chosen theme and onboarding state. */
    fun deleteAllData() = update { current ->
        AppState(
            themeName = current.themeName,
            onboarded = true,
            sampleState = SampleState.NONE,
            nextId = current.nextId,
        )
    }

    fun clearLearnedRules() = update { it.copy(rules = emptyList()) }
}

@Composable
fun FinanzguruApp() {
    val context = LocalContext.current
    val controller = remember { FinanceController(context) }
    val state = controller.state

    var screen by remember {
        mutableStateOf(if (state.onboarded) Screen.OVERVIEW else Screen.ONBOARDING)
    }
    var screenBeforeSettings by remember { mutableStateOf(Screen.OVERVIEW) }
    var screenBeforeImport by remember { mutableStateOf(Screen.OVERVIEW) }
    var showAddChoice by remember { mutableStateOf(false) }
    var showAddTransaction by remember { mutableStateOf(false) }
    var txFilterPreset by remember { mutableStateOf<Category?>(null) }

    fun openImport() {
        if (screen != Screen.IMPORT) screenBeforeImport = screen
        screen = Screen.IMPORT
    }

    fun openSettings() {
        if (screen != Screen.SETTINGS) screenBeforeSettings = screen
        screen = Screen.SETTINGS
    }

    FinanzguruTheme(controller.theme) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(Modifier.fillMaxSize()) {
                    val hazeState = rememberHazeState()
                    Box(
                        Modifier
                            .fillMaxSize()
                            .hazeSource(hazeState)
                    ) {
                        when (screen) {
                            Screen.ONBOARDING -> OnboardingScreen(
                                theme = controller.theme,
                                onPickTheme = { controller.setTheme(it) },
                                onStartWithSample = {
                                    controller.completeOnboarding(withSample = true)
                                    screen = Screen.OVERVIEW
                                },
                                onStartEmpty = {
                                    controller.completeOnboarding(withSample = false)
                                    screen = Screen.OVERVIEW
                                },
                                onStartWithImport = {
                                    controller.completeOnboarding(withSample = false)
                                    screen = Screen.IMPORT
                                },
                            )
                            Screen.OVERVIEW -> OverviewScreen(
                                controller = controller,
                                onOpenSettings = ::openSettings,
                                onNavigate = { screen = it },
                                onAdd = { showAddTransaction = true },
                                onImport = ::openImport,
                                onOpenUncategorized = {
                                    txFilterPreset = Category.UNCATEGORIZED
                                    screen = Screen.TRANSACTIONS
                                },
                            )
                            Screen.TRANSACTIONS -> TransactionsScreen(
                                controller = controller,
                                initialFilter = txFilterPreset,
                                onOpenSettings = ::openSettings,
                                onAdd = { showAddTransaction = true },
                                onImport = ::openImport,
                            )
                            Screen.CONTRACTS -> ContractsScreen(
                                controller = controller,
                                onOpenSettings = ::openSettings,
                                onAdd = { showAddTransaction = true },
                                onImport = ::openImport,
                            )
                            Screen.BUDGETS -> BudgetsScreen(
                                controller = controller,
                                onOpenSettings = ::openSettings,
                                onAdd = { showAddTransaction = true },
                                onImport = ::openImport,
                            )
                            Screen.ANALYSIS -> AnalysisScreen(
                                controller = controller,
                                onOpenSettings = ::openSettings,
                                onAdd = { showAddTransaction = true },
                                onImport = ::openImport,
                            )
                            Screen.IMPORT -> ImportScreen(
                                controller = controller,
                                onOpenSettings = ::openSettings,
                                onBack = { screen = screenBeforeImport },
                                onShowTransactions = {
                                    txFilterPreset = null
                                    screen = Screen.TRANSACTIONS
                                },
                            )
                            Screen.SETTINGS -> SettingsScreen(
                                controller = controller,
                                onBack = { screen = screenBeforeSettings },
                            )
                        }
                    }
                    if (screen != Screen.ONBOARDING) {
                        FloatingGlassNav(
                            theme = controller.theme,
                            hazeState = hazeState,
                            current = screen,
                            onSelect = { target ->
                                txFilterPreset = null
                                if (target == Screen.SETTINGS) openSettings() else screen = target
                            },
                            onCenterClick = { showAddChoice = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                        )
                    }
                }
            }

            if (showAddChoice) {
                AlertDialog(
                    onDismissRequest = { showAddChoice = false },
                    title = { Text("إضافة") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    showAddChoice = false
                                    showAddTransaction = true
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("حركة يدوية (دخل / مصروف)")
                            }
                            OutlinedButton(
                                onClick = {
                                    showAddChoice = false
                                    openImport()
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("استيراد كشف حساب CSV")
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showAddChoice = false }) { Text("إلغاء") }
                    },
                )
            }

            if (showAddTransaction) {
                TransactionEditorDialog(
                    existing = null,
                    allTransactions = state.transactions,
                    onDismiss = { showAddTransaction = false },
                    onSaveNew = { title, amount, date, category, note ->
                        controller.addTransaction(title, amount, date, category, note)
                    },
                    onSaveEdit = { _, _, _ -> },
                    onDelete = {},
                )
            }
        }
    }
}

/**
 * Floating glass bottom navigation with a raised centre button.
 *
 * Layout math (all dp, container height = 108):
 *  - Glass bar: height 70, aligned to the container bottom
 *    → occupies y = 38..108 inside the container.
 *  - Centre button: 62 diameter, bottom padding 32
 *    → occupies y = 108 - 32 - 62 = 14 .. 76.
 *  - So the button rises 38 - 14 = 24 above the glass bar, with 14 of
 *    clear space above it inside the container. Nothing clips it: the
 *    outer container has no clip, and the button is a SIBLING of the
 *    clipped/blurred bar, not a child of it. (The prototype clipped it
 *    because the button was inside the clipped Row with a -16 offset.)
 *  - "إضافة" label sits under the button at bottom padding 8 (y ≈ 86..100),
 *    inside the glass bar area.
 *  - The caller adds navigationBarsPadding() + 12 bottom padding, so the
 *    whole 108 container sits above the system navigation bar / gesture
 *    area. Screen content uses 148 bottom padding to clear it.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun FloatingGlassNav(
    theme: AppTheme,
    hazeState: HazeState,
    current: Screen,
    onSelect: (Screen) -> Unit,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val barShape = RoundedCornerShape(30.dp)
    val leftItems = listOf(Screen.OVERVIEW, Screen.TRANSACTIONS, Screen.CONTRACTS)
    val rightItems = listOf(Screen.BUDGETS, Screen.ANALYSIS, Screen.SETTINGS)

    Box(modifier = modifier.fillMaxWidth().height(108.dp)) {
        // Glass bar (clipped + blurred). The centre button is NOT inside it.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(70.dp)
                .shadow(18.dp, barShape)
                .clip(barShape)
                .hazeEffect(
                    state = hazeState,
                    style = HazeMaterials.regular(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    ),
                )
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), barShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leftItems.forEach { item ->
                NavItem(item, current == item, Modifier.weight(1f)) { onSelect(item) }
            }
            // Reserved space for the raised centre button + its label.
            Spacer(Modifier.width(64.dp))
            rightItems.forEach { item ->
                NavItem(item, current == item, Modifier.weight(1f)) { onSelect(item) }
            }
        }

        // Raised centre button: sibling of the bar, fully inside the
        // 108dp container (top edge at y=14), so it can never be clipped.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .size(62.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(theme.gradientBrush())
                .border(2.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                .clickable { onCenterClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = "إضافة حركة أو استيراد",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(
            "إضافة",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun NavItem(
    item: Screen,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else Color.Transparent
            )
            .clickable { onClick() }
            .padding(horizontal = 2.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            item.icon,
            contentDescription = item.labelAr,
            modifier = Modifier.size(23.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
        )
        Text(
            item.labelAr,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
        )
    }
}

@Composable
private fun OnboardingScreen(
    theme: AppTheme,
    onPickTheme: (AppTheme) -> Unit,
    onStartWithSample: () -> Unit,
    onStartEmpty: () -> Unit,
    onStartWithImport: () -> Unit,
) {
    var showThemes by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.gradientBrush()),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("KlarGeld", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text(
                    "بدون ربط بنك — بياناتك على جهازك بس",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }
            IconButton(onClick = { showThemes = true }) {
                Icon(Icons.Filled.Palette, contentDescription = "الثيمات")
            }
        }
        Text(
            "شوف وين راحت مصاريك، بدون ما تعطي كلمة سر البنك لحدا.",
            fontSize = 28.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "ارفع كشف حسابك CSV أو ضيف حركات يدوياً. التصنيف تلقائي، " +
                "وبيتعلّم من تصحيحاتك، وبيكشف العقود والخصومات الجاية. " +
                "كل شي بينحفظ على تلفونك بس — التطبيق ما عنده صلاحية إنترنت أصلاً.",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
            lineHeight = 24.sp,
        )
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("خصوصية كاملة: لا سيرفر، لا حساب، لا رفع بيانات", fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onStartWithImport,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Icon(Icons.Filled.UploadFile, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ابدأ باستيراد كشف حساب CSV", fontSize = 16.sp)
        }
        OutlinedButton(
            onClick = onStartEmpty,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text("ابدأ فاضي وضيف حركات يدوياً") }
        TextButton(onClick = onStartWithSample, modifier = Modifier.fillMaxWidth()) {
            Text("جرّب أولاً ببيانات تجريبية (بتقدر تحذفها بأي وقت)")
        }
    }

    if (showThemes) {
        ThemePickerDialog(
            current = theme,
            onDismiss = { showThemes = false },
            onPick = {
                onPickTheme(it)
                showThemes = false
            },
        )
    }
}

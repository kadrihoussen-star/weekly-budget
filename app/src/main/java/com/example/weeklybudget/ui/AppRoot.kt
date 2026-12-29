package com.example.weeklybudget.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.weeklybudget.data.Profile
import com.example.weeklybudget.security.LockManager
import java.time.format.TextStyle
import java.util.Locale

val LocalSnackbar = compositionLocalOf<SnackbarHostState> { error("No SnackbarHostState provided") }

private enum class AppTab(val label: String, val icon: ImageVector) {
    Home("الرئيسية", Icons.Filled.Home),
    Expenses("المصاريف", Icons.Filled.Payments),
    Bills("الفواتير", Icons.Filled.ReceiptLong),
    Savings("ادخار وديون", Icons.Filled.AccountBalanceWallet),
    Settings("الإعدادات", Icons.Filled.Settings)
}

/**
 * الجذر: ينتظر قراءة الملف الشخصي، ثم يعرض الملف الشخصي أو الشاشات الرئيسية.
 */
@Composable
fun AppRoot(vm: BudgetViewModel, lock: LockManager) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var showProfile by rememberSaveable { mutableStateOf(false) }

    val profile = profileState.profile
    when {
        !profileState.loaded ->
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))

        showProfile -> ProfileScreen(state, profile, vm, onBack = { showProfile = false })

        else -> MainContent(
            state = state,
            vm = vm,
            lock = lock,
            profile = profile,
            selected = selected,
            onSelect = { selected = it },
            onOpenProfile = { showProfile = true }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainContent(
    state: UiState,
    vm: BudgetViewModel,
    lock: LockManager,
    profile: Profile?,
    selected: Int,
    onSelect: (Int) -> Unit,
    onOpenProfile: () -> Unit
) {
    val tabs = AppTab.entries
    val snackbarHostState = remember { SnackbarHostState() }

    // زر الرجوع يعيد إلى الرئيسية قبل الخروج من التطبيق.
    BackHandler(enabled = selected != 0) { onSelect(0) }

    CompositionLocalProvider(LocalSnackbar provides snackbarHostState) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !state.isCurrentPeriod, onClick = vm::goToCurrentMonth)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                state.period.ym.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("ar")) +
                                    " " + state.period.ym.year,
                                fontWeight = FontWeight.Bold
                            )
                            if (!state.isCurrentPeriod) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.Filled.Today,
                                    contentDescription = "العودة للفترة الحالية",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = vm::previousMonth) {
                            Icon(Icons.Filled.ChevronRight, contentDescription = "الشهر السابق")
                        }
                    },
                    actions = {
                        IconButton(onClick = vm::nextMonth) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "الشهر التالي")
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { onSelect(index) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding)) {
                when (tabs[selected]) {
                    AppTab.Home -> HomeScreen(
                        state, vm, profile,
                        onOpenSettings = { onSelect(AppTab.Settings.ordinal) },
                        onOpenProfile = onOpenProfile
                    )
                    AppTab.Expenses -> ExpensesScreen(state, vm)
                    AppTab.Bills -> BillsScreen(state, vm)
                    AppTab.Savings -> SavingsDebtsScreen(state, vm)
                    AppTab.Settings -> SettingsScreen(state, vm, lock, profile, onOpenProfile)
                }
            }
        }
    }
}

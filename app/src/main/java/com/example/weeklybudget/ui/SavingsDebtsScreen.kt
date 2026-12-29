package com.example.weeklybudget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun SavingsDebtsScreen(state: UiState, vm: BudgetViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("الادخار") },
                icon = { Icon(Icons.Filled.AccountBalanceWallet, null) }
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("الطوارئ") },
                icon = { Icon(Icons.Filled.Shield, null) }
            )
            Tab(
                selected = tab == 2,
                onClick = { tab = 2 },
                text = { Text("الديون") },
                icon = { Icon(Icons.Filled.CreditCard, null) }
            )
        }
        when (tab) {
            0 -> SavingsTab(state, vm)
            1 -> EmergencyTab(state, vm)
            else -> DebtsTab(state, vm)
        }
    }
}

@Composable
private fun CompletedBadge(text: String) {
    Text(
        text,
        color = Positive,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Positive.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun SavingsTab(state: UiState, vm: BudgetViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GoalUi?>(null) }
    var recordFor by remember { mutableStateOf<GoalUi?>(null) }
    var deleteFor by remember { mutableStateOf<GoalUi?>(null) }
    var expandedHistory by remember { mutableStateOf(setOf<Long>()) }
    val totalSaved = state.goals.sumOf { it.saved }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.AccountBalanceWallet, Positive, size = 46.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("إجمالي المدخر", color = MaterialTheme.colorScheme.secondary)
                            Text(money(totalSaved), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    LabeledRow("المخصوم من دخل هذه الفترة", money(state.savingsPlanned))
                }
            }
            if (state.goals.isEmpty()) {
                item { EmptyHint(Icons.Filled.AccountBalanceWallet, "أضف هدف ادخار وحدّد المبلغ الشهري.") }
            }
            items(state.goals, key = { it.goal.id }) { g ->
                val isComplete = g.remaining == 0.0 && g.goal.target > 0
                val isExpanded = g.goal.id in expandedHistory
                val visibleHistory = if (isExpanded) g.history else g.history.take(3)

                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.AccountBalanceWallet, Positive)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(g.goal.name, fontWeight = FontWeight.Bold)
                                if (isComplete) CompletedBadge("مكتمل")
                            }
                            Text("الهدف ${money(g.goal.target)}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { editing = g }) {
                            Icon(Icons.Filled.Edit, "تعديل", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = { deleteFor = g }) {
                            Icon(Icons.Filled.Delete, "حذف", tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    ProgressBar(g.progress, Positive)
                    LabeledRow("المدخر", money(g.saved), Positive)
                    LabeledRow("المتبقي للهدف", money(g.remaining))
                    LabeledRow("الادخار الشهري المخطط", money(g.monthlyPlan))
                    FilledTonalButton(onClick = { recordFor = g }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("تسجيل ادخار")
                    }
                    if (g.history.isNotEmpty()) {
                        HorizontalDivider()
                        visibleHistory.forEach { e ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(fmtEpoch(e.epochDay), color = MaterialTheme.colorScheme.secondary)
                                    if (e.source.isNotEmpty()) {
                                        Text(
                                            "من فائض أسبوع (تراجع من الرئيسية)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(money(e.amount), fontWeight = FontWeight.SemiBold)
                                // حماية القيود المرتبطة بتعديل أسبوع لمنع تلف ربط WeekAdjustment.
                                if (e.source.isEmpty()) {
                                    IconButton(
                                        onClick = {
                                            vm.deleteSavingsEntry(e)
                                            scope.launch {
                                                val res = snackbar.showSnackbar(
                                                    message = "تم حذف عملية ادخار",
                                                    actionLabel = "تراجع",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (res == SnackbarResult.ActionPerformed) vm.restoreSavingsEntry(e)
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Delete, "حذف", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                                    }
                                }
                            }
                        }
                        if (g.history.size > 3) {
                            TextButton(
                                onClick = {
                                    expandedHistory = if (isExpanded) expandedHistory - g.goal.id else expandedHistory + g.goal.id
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(if (isExpanded) "إخفاء السجل" else "عرض الكل (${g.history.size})")
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("هدف ادخار") }
        )
    }

    if (showAdd) {
        GoalDialog(onDismiss = { showAdd = false }, onSave = { n, t, m ->
            vm.addGoal(n, t, m); showAdd = false
        })
    }
    editing?.let { g ->
        GoalDialog(existing = g.goal, onDismiss = { editing = null }, onSave = { n, t, m ->
            vm.updateGoal(g.goal, n, t, m); editing = null
        })
    }
    recordFor?.let { g ->
        AmountDialog(
            title = "تسجيل ادخار في «${g.goal.name}»",
            initial = g.monthlyPlan,
            confirmLabel = "تسجيل",
            onDismiss = { recordFor = null },
            onSave = { vm.addSavingsEntry(g.goal.id, it); recordFor = null }
        )
    }
    deleteFor?.let { g ->
        ConfirmDialog(
            text = "سيُحذف الهدف «${g.goal.name}» مع كل ما سُجّل فيه.",
            onConfirm = { vm.deleteGoal(g.goal.id); deleteFor = null },
            onDismiss = { deleteFor = null }
        )
    }
}

@Composable
private fun DebtsTab(state: UiState, vm: BudgetViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DebtUi?>(null) }
    var payFor by remember { mutableStateOf<DebtUi?>(null) }
    var deleteFor by remember { mutableStateOf<DebtUi?>(null) }
    var expandedHistory by remember { mutableStateOf(setOf<Long>()) }
    val totalRemaining = state.debts.sumOf { it.remaining }
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.AccountBalance, Negative, size = 46.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("إجمالي المتبقي من الديون", color = MaterialTheme.colorScheme.secondary)
                            Text(money(totalRemaining), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    LabeledRow("الأقساط المخصومة من دخل هذه الفترة", money(state.debtPlanned))
                }
            }
            if (state.debts.isEmpty()) {
                item { EmptyHint(Icons.Filled.AccountBalance, "لا توجد ديون مسجّلة.") }
            }
            items(state.debts, key = { it.debt.id }) { d ->
                val isPaidOff = d.remaining == 0.0 && d.debt.total > 0
                val isExpanded = d.debt.id in expandedHistory
                val visibleHistory = if (isExpanded) d.history else d.history.take(3)

                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.AccountBalance, if (isPaidOff) Positive else Negative)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(d.debt.name, fontWeight = FontWeight.Bold)
                                if (isPaidOff) CompletedBadge("مسدّد")
                            }
                            Text("الإجمالي ${money(d.debt.total)}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { editing = d }) {
                            Icon(Icons.Filled.Edit, "تعديل", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = { deleteFor = d }) {
                            Icon(Icons.Filled.Delete, "حذف", tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    ProgressBar(d.progress, Positive)
                    LabeledRow("المسدّد", money(d.paid), Positive)
                    LabeledRow("المتبقي", money(d.remaining), if (d.remaining > 0) Negative else Positive, bold = true)
                    LabeledRow("القسط الشهري", money(d.debt.monthlyInstallment))
                    FilledTonalButton(
                        onClick = { payFor = d },
                        enabled = d.remaining > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Payments, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (d.remaining > 0) "تسجيل تسديد" else "تم السداد بالكامل")
                    }
                    if (d.history.isNotEmpty()) {
                        HorizontalDivider()
                        visibleHistory.forEach { p ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(fmtEpoch(p.epochDay), Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
                                Text(money(p.amount), fontWeight = FontWeight.SemiBold)
                                IconButton(
                                    onClick = {
                                        vm.deleteDebtPayment(p)
                                        scope.launch {
                                            val res = snackbar.showSnackbar(
                                                message = "تم حذف عملية تسديد",
                                                actionLabel = "تراجع",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (res == SnackbarResult.ActionPerformed) vm.restoreDebtPayment(p)
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, "حذف", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                        if (d.history.size > 3) {
                            TextButton(
                                onClick = {
                                    expandedHistory = if (isExpanded) expandedHistory - d.debt.id else expandedHistory + d.debt.id
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(if (isExpanded) "إخفاء السجل" else "عرض الكل (${d.history.size})")
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("دين جديد") }
        )
    }

    if (showAdd) {
        DebtDialog(onDismiss = { showAdd = false }, onSave = { n, t, i ->
            vm.addDebt(n, t, i); showAdd = false
        })
    }
    editing?.let { d ->
        DebtDialog(existing = d.debt, onDismiss = { editing = null }, onSave = { n, t, i ->
            vm.updateDebt(d.debt, n, t, i); editing = null
        })
    }
    payFor?.let { d ->
        AmountDialog(
            title = "تسديد من «${d.debt.name}»",
            initial = d.monthlyDue,
            confirmLabel = "تسجيل",
            onDismiss = { payFor = null },
            onSave = { vm.addDebtPayment(d.debt.id, it); payFor = null }
        )
    }
    deleteFor?.let { d ->
        ConfirmDialog(
            text = "سيُحذف الدين «${d.debt.name}» مع سجل تسديداته.",
            onConfirm = { vm.deleteDebt(d.debt.id); deleteFor = null },
            onDismiss = { deleteFor = null }
        )
    }
}

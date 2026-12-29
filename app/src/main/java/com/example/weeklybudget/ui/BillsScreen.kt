package com.example.weeklybudget.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.weeklybudget.data.Bill
import com.example.weeklybudget.domain.Period
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private fun dueDateInPeriod(bill: Bill, period: Period): LocalDate {
    val startYm = YearMonth.from(period.start)
    val endYm = YearMonth.from(period.end)
    val targetYm = if (bill.dueDay >= period.start.dayOfMonth || startYm == endYm) startYm else endYm
    return targetYm.atDay(bill.dueDay.coerceIn(1, targetYm.lengthOfMonth()))
}

@Composable
fun BillsScreen(state: UiState, vm: BudgetViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bill?>(null) }
    val paidTotal = state.bills.filter { it.paid }.sumOf { it.amount }
    val unpaidTotal = state.billsTotal - paidTotal
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    val copyAction: () -> Unit = {
        vm.copyBillsFromPreviousMonth { count ->
            scope.launch {
                snackbar.showSnackbar(
                    if (count == 0) "لا توجد فواتير في الشهر السابق"
                    else "تم نسخ $count فواتير من الشهر السابق"
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Filled.ReceiptLong, Color(0xFFF97316), size = 46.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("إجمالي الفواتير", color = MaterialTheme.colorScheme.secondary)
                            Text(money(state.billsTotal), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        if (state.bills.isNotEmpty()) {
                            TextButton(onClick = copyAction) {
                                Icon(Icons.Filled.ContentCopy, null)
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ السابق")
                            }
                        }
                    }
                    if (state.bills.isNotEmpty()) {
                        val progress = if (state.billsTotal > 0) (paidTotal / state.billsTotal).toFloat() else 0f
                        ProgressBar(progress, Positive)
                        LabeledRow("المدفوع", money(paidTotal), Positive)
                        LabeledRow("المتبقي للدفع", money(unpaidTotal), if (unpaidTotal > 0) Negative else Positive)
                    }
                }
            }

            if (state.bills.isEmpty()) {
                item { EmptyHint(Icons.Filled.ReceiptLong, "لا توجد فواتير في هذه الفترة.") }
                item {
                    FilledTonalButton(onClick = copyAction, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.ContentCopy, null)
                        Spacer(Modifier.width(8.dp))
                        Text("نسخ فواتير الشهر السابق")
                    }
                }
            }

            items(state.bills, key = { it.id }) { bill ->
                val status = if (!bill.paid && state.isCurrentPeriod) {
                    val due = dueDateInPeriod(bill, state.period)
                    val diff = ChronoUnit.DAYS.between(today, due)
                    when {
                        diff < 0 -> "متأخرة" to Negative
                        diff == 0L -> "اليوم" to Warning
                        diff in 1..3 -> "بعد $diff أيام" to Warning
                        else -> null
                    }
                } else null

                BillRow(
                    bill = bill,
                    status = status,
                    onEdit = { editing = bill },
                    onToggle = { vm.toggleBillPaid(bill) },
                    onDelete = {
                        vm.deleteBill(bill)
                        scope.launch {
                            val res = snackbar.showSnackbar(
                                message = "تم حذف فاتورة «${bill.name}»",
                                actionLabel = "تراجع",
                                duration = SnackbarDuration.Short
                            )
                            if (res == SnackbarResult.ActionPerformed) vm.restoreBill(bill)
                        }
                    }
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("فاتورة جديدة") }
        )
    }

    if (showAdd) {
        BillDialog(
            onDismiss = { showAdd = false },
            onSave = { name, amount, icon, day ->
                vm.addBill(name, amount, icon, day)
                showAdd = false
            }
        )
    }
    editing?.let { bill ->
        BillDialog(
            existing = bill,
            onDismiss = { editing = null },
            onSave = { name, amount, icon, day ->
                vm.updateBill(bill, name, amount, icon, day)
                editing = null
            }
        )
    }
}

@Composable
private fun BillRow(
    bill: Bill,
    status: Pair<String, Color>?,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard(modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onEdit)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(iconFor(bill.iconKey), if (bill.paid) Positive else Color(0xFFF97316))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        bill.name,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (bill.paid) TextDecoration.LineThrough else null
                    )
                    status?.let { (label, color) ->
                        Text(
                            label,
                            color = color,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(color.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    "يستحق يوم ${bill.dueDay} · ${money(bill.amount)}",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (bill.paid) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (bill.paid) "مدفوعة" else "غير مدفوعة",
                    tint = if (bill.paid) Positive else MaterialTheme.colorScheme.secondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

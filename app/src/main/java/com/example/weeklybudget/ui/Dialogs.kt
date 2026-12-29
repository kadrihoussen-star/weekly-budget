@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.weeklybudget.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.weeklybudget.data.Category
import com.example.weeklybudget.domain.Period
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
private fun DateField(period: Period, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.DateRange, contentDescription = null)
        Text("  التاريخ: ${fmtDate(date)}")
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val d = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                    return period.contains(d)
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text("موافق") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("إلغاء") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
fun ExpenseDialog(
    period: Period,
    categories: List<Category>,
    existing: com.example.weeklybudget.data.Expense? = null,
    onDismiss: () -> Unit,
    onSave: (amount: Double, categoryId: Long, note: String, date: LocalDate) -> Unit
) {
    val today = LocalDate.now()
    var amountText by remember { mutableStateOf(existing?.let { formatInputNumber(it.amount) } ?: "") }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: categories.firstOrNull()?.id ?: -1L)
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var date by remember {
        mutableStateOf(
            existing?.let { LocalDate.ofEpochDay(it.epochDay) }
                ?: if (period.contains(today)) today else period.start
        )
    }

    val amount = parseNumber(amountText)
    val valid = amount != null && amount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "مصروف جديد" else "تعديل المصروف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AmountField(amountText, { amountText = it }, "المبلغ (${Currency.label})")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { c ->
                        FilterChip(
                            selected = c.id == categoryId,
                            onClick = { categoryId = c.id },
                            label = { Text(c.name) },
                            leadingIcon = { Icon(iconFor(c.iconKey), null, Modifier.size(18.dp)) }
                        )
                    }
                }
                DateField(period, date) { date = it }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(amount!!, categoryId, note.trim(), date) }, enabled = valid) {
                Text(if (existing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun BillDialog(
    existing: com.example.weeklybudget.data.Bill? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, amount: Double, iconKey: String, dueDay: Int) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { formatInputNumber(it.amount) } ?: "") }
    var dayText by remember { mutableStateOf((existing?.dueDay ?: 1).toString()) }
    var icon by remember { mutableStateOf(existing?.iconKey ?: BillIconKeys.first()) }

    val amount = parseNumber(amountText)
    val day = parseNumber(dayText)?.toInt()
    val valid = name.isNotBlank() && amount != null && amount > 0 && day != null && day in 1..31

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "فاتورة شهرية" else "تعديل الفاتورة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("اسم الفاتورة (كهرباء، إنترنت...)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                AmountField(amountText, { amountText = it }, "المبلغ (${Currency.label})")
                AmountField(dayText, { dayText = it }, "يوم الاستحقاق (1 - 31)")
                IconPicker(BillIconKeys, icon) { icon = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(name.trim(), amount!!, icon, day!!) }, enabled = valid) {
                Text(if (existing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun DebtDialog(
    existing: com.example.weeklybudget.data.Debt? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, total: Double, installment: Double) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var totalText by remember { mutableStateOf(existing?.let { formatInputNumber(it.total) } ?: "") }
    var installmentText by remember { mutableStateOf(existing?.let { formatInputNumber(it.monthlyInstallment) } ?: "") }

    val total = parseNumber(totalText)
    val installment = if (installmentText.isBlank()) 0.0 else parseNumber(installmentText)
    val valid = name.isNotBlank() && total != null && total > 0 && installment != null && installment >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "دين جديد" else "تعديل الدين") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("اسم الدين أو الدائن") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                AmountField(totalText, { totalText = it }, "إجمالي الدين (${Currency.label})")
                AmountField(installmentText, { installmentText = it }, "القسط الشهري (${Currency.label})")
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(name.trim(), total!!, installment!!) }, enabled = valid) {
                Text(if (existing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun GoalDialog(
    existing: com.example.weeklybudget.data.SavingsGoal? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, target: Double, monthly: Double) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var targetText by remember { mutableStateOf(existing?.let { formatInputNumber(it.target) } ?: "") }
    var monthlyText by remember { mutableStateOf(existing?.let { formatInputNumber(it.monthlyContribution) } ?: "") }

    val target = parseNumber(targetText)
    val monthly = if (monthlyText.isBlank()) 0.0 else parseNumber(monthlyText)
    val valid = name.isNotBlank() && target != null && target > 0 && monthly != null && monthly >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "هدف ادخار" else "تعديل الهدف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("اسم الهدف (سفر، سيارة...)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                AmountField(targetText, { targetText = it }, "المبلغ المستهدف (${Currency.label})")
                AmountField(monthlyText, { monthlyText = it }, "الادخار الشهري (${Currency.label})")
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(name.trim(), target!!, monthly!!) }, enabled = valid) {
                Text(if (existing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun AmountDialog(
    title: String,
    initial: Double,
    confirmLabel: String,
    allowZero: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var text by remember { mutableStateOf(formatInputNumber(initial)) }
    val value = parseNumber(text)
    val valid = value != null && (value > 0 || (allowZero && value == 0.0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { AmountField(text, { text = it }, "المبلغ (${Currency.label})") },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(value!!) }, enabled = valid) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun AmountNoteDialog(
    title: String,
    confirmLabel: String,
    hint: String? = null,
    max: Double? = null,
    onDismiss: () -> Unit,
    onSave: (amount: Double, note: String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val value = parseNumber(text)
    val withinMax = max == null || (value != null && value <= max + 0.5)
    val valid = value != null && value > 0 && withinMax

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hint != null) Text(hint, color = androidx.compose.material3.MaterialTheme.colorScheme.secondary)
                AmountField(text, { text = it }, "المبلغ (${Currency.label})")
                if (value != null && max != null && value > max + 0.5) {
                    Text("المبلغ أكبر من الحد المسموح (${money(max)})", color = Negative)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("السبب أو ملاحظة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(value!!, note.trim()) }, enabled = valid) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
fun CategoryDialog(
    existing: Category? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, limit: Double) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var limitText by remember { mutableStateOf(existing?.let { formatInputNumber(it.weeklyLimit) } ?: "") }
    var icon by remember { mutableStateOf(existing?.iconKey ?: CategoryIconKeys.first()) }

    val limit = if (limitText.isBlank()) 0.0 else parseNumber(limitText)
    val valid = name.isNotBlank() && limit != null && limit >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "فئة جديدة" else "تعديل الفئة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("اسم الفئة") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                AmountField(limitText, { limitText = it }, "سقف أسبوعي (اختياري)")
                IconPicker(CategoryIconKeys, icon) { icon = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(name.trim(), icon, limit!!) }, enabled = valid) {
                Text(if (existing == null) "إضافة" else "حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

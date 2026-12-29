package com.example.weeklybudget.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.weeklybudget.data.Category
import com.example.weeklybudget.data.Expense
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ExpensesScreen(state: UiState, vm: BudgetViewModel) {
    val byId = remember(state.categories) { state.categories.associateBy { it.id } }
    val fallback = remember { Category(id = -1, name = "أخرى", iconKey = "other") }

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Expense?>(null) }

    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()

    val filtered = remember(state.expenses, query, selectedCategory, byId) {
        val q = query.trim()
        state.expenses.filter { e ->
            val cat = byId[e.categoryId] ?: fallback
            val matchesCat = selectedCategory == null || cat.id == selectedCategory
            val matchesQuery = q.isEmpty() ||
                e.note.contains(q, ignoreCase = true) ||
                cat.name.contains(q, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val grouped = remember(filtered, state.period) {
        filtered.groupBy { state.period.weekIndexOf(LocalDate.ofEpochDay(it.epochDay)) }.toSortedMap()
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.expenses.isNotEmpty()) {
                item(key = "filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("ابحث في المصاريف أو الملاحظات...") },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Filled.Clear, "مسح البحث")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("الكل") }
                                )
                            }
                            items(state.categories, key = { it.id }) { c ->
                                FilterChip(
                                    selected = selectedCategory == c.id,
                                    onClick = { selectedCategory = if (selectedCategory == c.id) null else c.id },
                                    label = { Text(c.name) },
                                    leadingIcon = { Icon(iconFor(c.iconKey), null, Modifier.size(18.dp)) }
                                )
                            }
                        }
                        if (query.isNotBlank() || selectedCategory != null) {
                            LabeledRow(
                                "المجموع (${filtered.size} مصروف)",
                                money(filtered.sumOf { it.amount }),
                                valueColor = MaterialTheme.colorScheme.primary,
                                bold = true
                            )
                        }
                    }
                }
            }

            if (state.expenses.isEmpty()) {
                item { EmptyHint(Icons.Filled.Payments, "لا توجد مصاريف في هذه الفترة بعد.") }
            } else if (filtered.isEmpty()) {
                item { EmptyHint(Icons.Filled.Search, "لا توجد مصاريف مطابقة للبحث.") }
            }

            grouped.forEach { (weekIndex, list) ->
                item(key = "h$weekIndex") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader("الأسبوع ${weekIndex + 1}", Modifier.weight(1f))
                        Text(
                            money(list.sumOf { it.amount }),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                items(list, key = { it.id }) { e ->
                    val cat = byId[e.categoryId] ?: fallback
                    ExpenseRow(
                        expense = e,
                        category = cat,
                        onEdit = { editing = e },
                        onDelete = {
                            vm.deleteExpense(e)
                            scope.launch {
                                val res = snackbar.showSnackbar(
                                    message = "تم حذف مصروف «${cat.name}»",
                                    actionLabel = "تراجع",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    vm.restoreExpense(e)
                                }
                            }
                        }
                    )
                }
            }
        }
        AddExpenseFab(state, vm, Modifier.align(Alignment.BottomEnd).padding(16.dp))
    }

    editing?.let { exp ->
        ExpenseDialog(
            period = state.period,
            categories = state.categories,
            existing = exp,
            onDismiss = { editing = null },
            onSave = { amount, categoryId, note, date ->
                vm.updateExpense(exp, amount, categoryId, note, date)
                editing = null
            }
        )
    }
}

@Composable
private fun ExpenseRow(expense: Expense, category: Category, onEdit: () -> Unit, onDelete: () -> Unit) {
    AppCard(modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onEdit)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(iconFor(category.iconKey), categoryColor(category.id))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(category.name, fontWeight = FontWeight.SemiBold)
                Text(
                    fmtEpoch(expense.epochDay) + if (expense.note.isNotBlank()) " · ${expense.note}" else "",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(money(expense.amount), fontWeight = FontWeight.Bold)
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

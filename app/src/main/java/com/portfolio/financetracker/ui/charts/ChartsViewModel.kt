package com.portfolio.financetracker.ui.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.portfolio.financetracker.domain.model.TransactionType
import com.portfolio.financetracker.domain.use_case.TransactionUseCases
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

@HiltViewModel
class ChartsViewModel @Inject constructor(
    private val transactionUseCases: TransactionUseCases
) : ViewModel() {

    private val _state = MutableStateFlow(ChartsState())
    val state: StateFlow<ChartsState> = _state.asStateFlow()

    init {
        loadChartData()
    }

    private fun loadChartData() {
        transactionUseCases.getTransactions()
            .onEach { allTransactions ->
                // Filter Expenses
                val expenses = allTransactions.filter { it.type == TransactionType.EXPENSE }
                val totalExpense = expenses.sumOf { it.amount }
                val categoryExpenses = expenses
                    .groupBy { it.category }
                    .mapValues { entry -> entry.value.sumOf { it.amount } }

                // Filter Income
                val income = allTransactions.filter { it.type == TransactionType.INCOME }
                val totalIncome = income.sumOf { it.amount }
                val categoryIncome = income
                    .groupBy { it.category }
                    .mapValues { entry -> entry.value.sumOf { it.amount } }

                _state.value = _state.value.copy(
                    categoryExpenses = categoryExpenses,
                    totalExpense = totalExpense,
                    categoryIncome = categoryIncome,
                    totalIncome = totalIncome,
                    isLoading = false
                )
            }
            .launchIn(viewModelScope)
    }
}

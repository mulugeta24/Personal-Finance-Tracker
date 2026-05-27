package com.portfolio.financetracker.ui.charts

data class ChartsState(
    val categoryExpenses: Map<String, Double> = emptyMap(),
    val totalExpense: Double = 0.0,
    val categoryIncome: Map<String, Double> = emptyMap(),
    val totalIncome: Double = 0.0,
    val isLoading: Boolean = true
)

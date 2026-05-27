package com.portfolio.financetracker.ui.settings.goals

import com.portfolio.financetracker.domain.model.CategoryBudget

data class MonthlyGoalsState(
    val monthYear: String = "",
    val incomeGoal: String = "",
    val expenseLimit: String = "",
    val isBudgetAlertsEnabled: Boolean = true,
    val isLoading: Boolean = false,
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val totalSpent: Double = 0.0,
    val highestSpendingCategory: String = "None",
    val insightMessage: String = "",
    val activeAlerts: List<BudgetAlert> = emptyList(),
    val healthScore: Int = 100,
    
    // AI Chat State
    val isAiChatVisible: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiLoading: Boolean = false
) {
    val remainingBudget: Double
        get() = (expenseLimit.toDoubleOrNull() ?: 0.0) - totalSpent
}

data class ChatMessage(
    val content: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class BudgetAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity,
    val type: AlertType,
    val progress: Float,
    val actionLabel: String? = null,
    val category: String? = null
)

enum class AlertSeverity {
    INFO, WARNING, CRITICAL
}

enum class AlertType {
    TOTAL_EXCEEDED,
    TOTAL_NEAR_LIMIT,
    CATEGORY_EXCEEDED,
    CATEGORY_NEAR_LIMIT,
    SAVINGS_ACHIEVED,
    NO_BUDGET,
    FAST_PACING
}

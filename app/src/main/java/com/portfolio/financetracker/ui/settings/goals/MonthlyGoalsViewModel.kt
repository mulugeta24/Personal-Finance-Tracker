package com.portfolio.financetracker.ui.settings.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.portfolio.financetracker.data.local.DataStoreManager
import com.portfolio.financetracker.data.remote.groq.GroqMessage
import com.portfolio.financetracker.domain.model.CategoryBudget
import com.portfolio.financetracker.domain.model.MonthlyGoal
import com.portfolio.financetracker.domain.repository.AiRepository
import com.portfolio.financetracker.domain.use_case.GoalUseCases
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class MonthlyGoalsViewModel @Inject constructor(
    private val goalUseCases: GoalUseCases,
    private val dataStoreManager: DataStoreManager,
    private val aiRepository: AiRepository
) : ViewModel() {

    private val _state = MutableStateFlow(MonthlyGoalsState())
    val state: StateFlow<MonthlyGoalsState> = _state.asStateFlow()

    private val _eventFlow = MutableSharedFlow<UiEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    private val dismissedAlertIds = MutableStateFlow<Set<String>>(emptySet())
    private val defaultCategories = listOf("Food", "Transport", "Bills", "Shopping", "Entertainment", "Savings")

    init {
        val currentMonthYear = getCurrentMonthYear()
        _state.update { it.copy(monthYear = currentMonthYear) }
        loadData()
        
        // Initial AI Welcome Message
        _state.update { it.copy(
            chatMessages = listOf(ChatMessage("Hello! I'm your FinTrack AI Assistant. How can I help you with your budget planning today?", false))
        ) }
    }

    private fun getCurrentMonthYear(): String {
        return SimpleDateFormat("MM-yyyy", Locale.getDefault()).format(Date())
    }

    private fun loadData() {
        val currentMonthYear = state.value.monthYear
        _state.update { it.copy(isLoading = true) }

        viewModelScope.launch {
            val goalFlow = goalUseCases.getGoal(currentMonthYear)
            val categoryBudgetsFlow = goalUseCases.getCategoryBudgets(currentMonthYear)
            val alertsEnabledFlow = dataStoreManager.isBudgetAlertsEnabled

            combine(goalFlow, categoryBudgetsFlow, alertsEnabledFlow, dismissedAlertIds) { goal, budgets, alertsEnabled, dismissed ->
                val finalBudgets = if (budgets.isEmpty()) {
                    defaultCategories.map { CategoryBudget(monthYear = currentMonthYear, category = it, limitAmount = 0.0) }
                } else {
                    budgets
                }

                val totalSpent = finalBudgets.sumOf { it.spentAmount }
                val totalLimit = goal?.expenseLimit ?: 0.0
                
                val alerts = mutableListOf<BudgetAlert>()
                var currentHealth = 100
                
                if (alertsEnabled) {
                    val calendar = Calendar.getInstance()
                    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
                    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val monthProgress = dayOfMonth.toFloat() / daysInMonth
                    
                    if (totalLimit > 0) {
                        val spendingProgress = (totalSpent / totalLimit).toFloat()
                        if (spendingProgress >= 1.0f) {
                            currentHealth -= 40
                            alerts.add(BudgetAlert("total_exceeded", "Budget Exceeded!", "Spent ETB ${totalSpent.toInt()} of ETB ${totalLimit.toInt()}.", AlertSeverity.CRITICAL, AlertType.TOTAL_EXCEEDED, spendingProgress, "Fix Plan"))
                        } else if (spendingProgress > monthProgress + 0.2f) {
                            currentHealth -= 20
                            if (!dismissed.contains("fast_pace")) {
                                alerts.add(BudgetAlert("fast_pace", "Spending Too Fast", "You've used ${(spendingProgress * 100).toInt()}% of budget in just ${ (monthProgress * 100).toInt() }% of the month.", AlertSeverity.WARNING, AlertType.FAST_PACING, spendingProgress, "Review"))
                            }
                        }
                    }

                    finalBudgets.forEach { budget ->
                        if (budget.limitAmount > 0) {
                            val progress = budget.progress
                            if (progress >= 1.0f) {
                                currentHealth -= 10
                                if (!dismissed.contains("cat_${budget.category}")) {
                                    alerts.add(BudgetAlert("cat_${budget.category}", "${budget.category} Over Limit", "Spent ETB ${budget.spentAmount.toInt()} of ETB ${budget.limitAmount.toInt()}.", AlertSeverity.CRITICAL, AlertType.CATEGORY_EXCEEDED, progress, "Optimize", budget.category))
                                }
                            }
                        }
                    }
                }

                _state.update { it.copy(
                    incomeGoal = if (goal != null && goal.incomeGoal > 0) goal.incomeGoal.toString() else it.incomeGoal,
                    expenseLimit = if (goal != null && goal.expenseLimit > 0) goal.expenseLimit.toString() else it.expenseLimit,
                    categoryBudgets = finalBudgets,
                    isBudgetAlertsEnabled = alertsEnabled,
                    totalSpent = totalSpent,
                    insightMessage = if (currentHealth < 50) "Action Required: High budget risk detected." else "Your finances are looking solid.",
                    activeAlerts = alerts.sortedByDescending { it.severity },
                    healthScore = currentHealth.coerceIn(0, 100),
                    isLoading = false
                ) }
            }.collect()
        }
    }

    fun onEvent(event: MonthlyGoalsEvent) {
        when (event) {
            is MonthlyGoalsEvent.ToggleAiChat -> {
                _state.update { it.copy(isAiChatVisible = event.visible) }
            }
            is MonthlyGoalsEvent.SendAiMessage -> {
                sendChatMessage(event.message)
            }
            is MonthlyGoalsEvent.EnteredIncomeGoal -> {
                _state.update { it.copy(incomeGoal = event.value) }
            }
            is MonthlyGoalsEvent.EnteredExpenseLimit -> {
                _state.update { it.copy(expenseLimit = event.value) }
            }
            is MonthlyGoalsEvent.EnteredCategoryLimit -> {
                val updatedBudgets = state.value.categoryBudgets.map {
                    if (it.category == event.category) it.copy(limitAmount = event.limit.toDoubleOrNull() ?: 0.0) else it
                }
                _state.update { it.copy(categoryBudgets = updatedBudgets) }
            }
            is MonthlyGoalsEvent.DismissAlert -> {
                dismissedAlertIds.update { it + event.alertId }
            }
            is MonthlyGoalsEvent.ToggleBudgetAlerts -> {
                viewModelScope.launch {
                    dataStoreManager.setBudgetAlertsEnabled(event.enabled)
                }
            }
            is MonthlyGoalsEvent.SaveGoals -> {
                viewModelScope.launch {
                    try {
                        goalUseCases.saveGoal(MonthlyGoal(state.value.monthYear, state.value.incomeGoal.toDoubleOrNull() ?: 0.0, state.value.expenseLimit.toDoubleOrNull() ?: 0.0))
                        state.value.categoryBudgets.forEach { goalUseCases.saveCategoryBudget(it) }
                        _eventFlow.emit(UiEvent.SaveSuccess)
                    } catch (e: Exception) { 
                        _eventFlow.emit(UiEvent.ShowSnackbar("Save failed: ${e.localizedMessage}")) 
                    }
                }
            }
            is MonthlyGoalsEvent.ResetBudgets -> {
                viewModelScope.launch {
                    goalUseCases.clearBudgetsForMonth(state.value.monthYear)
                    _state.update { it.copy(incomeGoal = "", expenseLimit = "", activeAlerts = emptyList(), healthScore = 100) }
                }
            }
            else -> { /* Handle any future events gracefully */ }
        }
    }

    private fun sendChatMessage(message: String) {
        if (message.isBlank()) return
        
        val userMsg = ChatMessage(message, true)
        _state.update { it.copy(
            chatMessages = it.chatMessages + userMsg,
            isAiLoading = true
        ) }

        viewModelScope.launch {
            try {
                val groqMessages = state.value.chatMessages.takeLast(10).map {
                    GroqMessage(role = if (it.isUser) "user" else "assistant", content = it.content)
                }.toMutableList()
                
                groqMessages.add(0, GroqMessage(role = "system", content = "You are a budgeting expert assistant for FinTrack app. Explain the 'Actual vs Planned' feature where users set limits (like 5000 ETB for Food) and track spending (like 4300 ETB). Help them manage alerts and set goals."))

                val response = aiRepository.getChatResponse(groqMessages)
                _state.update { it.copy(
                    chatMessages = it.chatMessages + ChatMessage(response, false),
                    isAiLoading = false
                ) }
            } catch (e: Exception) {
                _state.update { it.copy(
                    chatMessages = it.chatMessages + ChatMessage("I'm having a connection issue. Please try asking again in a moment.", false),
                    isAiLoading = false
                ) }
            }
        }
    }

    sealed class UiEvent {
        data class ShowSnackbar(val message: String) : UiEvent()
        object SaveSuccess : UiEvent()
    }
}

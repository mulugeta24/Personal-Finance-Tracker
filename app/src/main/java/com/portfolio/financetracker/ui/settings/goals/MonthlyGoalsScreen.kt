package com.portfolio.financetracker.ui.settings.goals

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.portfolio.financetracker.core.util.CurrencyHelper
import com.portfolio.financetracker.core.util.LocalCurrencyCode
import com.portfolio.financetracker.domain.model.CategoryBudget
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyGoalsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAddTransaction: () -> Unit = {},
    onNavigateToReports: () -> Unit = {},
    viewModel: MonthlyGoalsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val currencyCode = LocalCurrencyCode.current
    var showGoalDialog by remember { mutableStateOf(false) }

    // ── ANIMATION: INFINITE ROTATION FOR THE "RUNNING" ICON ──
    val infiniteTransition = rememberInfiniteTransition(label = "rotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ), label = "rotation"
    )

    LaunchedEffect(key1 = true) {
        viewModel.eventFlow.collectLatest { event ->
            if (event is MonthlyGoalsViewModel.UiEvent.SaveSuccess) {
                snackbarHostState.showSnackbar("Budget and Alerts Updated!")
            }
        }
    }

    if (showGoalDialog) {
        GoalPlannerDialog(
            currentIncome = state.incomeGoal,
            currentExpense = state.expenseLimit,
            currencyCode = currencyCode,
            onDismiss = { showGoalDialog = false },
            onConfirm = { income, expense ->
                viewModel.onEvent(MonthlyGoalsEvent.EnteredIncomeGoal(income))
                viewModel.onEvent(MonthlyGoalsEvent.EnteredExpenseLimit(expense))
                viewModel.onEvent(MonthlyGoalsEvent.SaveGoals)
                showGoalDialog = false
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Budget Planner", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.onEvent(MonthlyGoalsEvent.ToggleAiChat(true)) }) {
                        Icon(Icons.Rounded.SmartToy, contentDescription = "AI Assistant", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAddTransaction,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Transaction")
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // ── 1. WELCOME SECTION WITH LIVE STATUS ──
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Welcome to FinTrack Budgeting",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            // THE "RUNNING" ICON
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Running",
                                tint = Color(0xFF2ECC71),
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = rotation }
                            )
                        }
                        Text(
                            text = "Understand your money with Actual vs Planned tracking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // ── 2. AI EXPLAINER HUB ──
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.onEvent(MonthlyGoalsEvent.ToggleAiChat(true)) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Confused? Ask FinBot", fontWeight = FontWeight.Bold)
                                Text("Ask AI to explain budget alerts or how to set your goals.", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // ── 3. ACTUAL VS PLANNED OVERVIEW ──
                item {
                    BudgetOverviewCard(
                        totalBudget = state.expenseLimit.toDoubleOrNull() ?: 0.0,
                        spent = state.totalSpent,
                        currencyCode = currencyCode,
                        healthScore = state.healthScore,
                        rotation = rotation
                    )
                }

                // ── 4. MAIN SERVICES ──
                item {
                    Text(text = "Main Services", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ServiceItem(icon = Icons.Rounded.PostAdd, label = "Expense", color = Color(0xFF3498DB), modifier = Modifier.weight(1f), onClick = onNavigateToAddTransaction)
                        ServiceItem(icon = Icons.Rounded.EmojiEvents, label = "Set Goal", color = Color(0xFF9B59B6), modifier = Modifier.weight(1f), onClick = { showGoalDialog = true })
                        ServiceItem(icon = Icons.Rounded.Assessment, label = "Reports", color = Color(0xFFE67E22), modifier = Modifier.weight(1f), onClick = onNavigateToReports)
                    }
                }

                // ── 5. ALERT CENTER ──
                if (state.activeAlerts.isNotEmpty()) {
                    item { Text("Priority Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(state.activeAlerts) { alert ->
                        FullFunctionAlertCard(
                            alert = alert,
                            onAction = onNavigateToReports,
                            onDismiss = { viewModel.onEvent(MonthlyGoalsEvent.DismissAlert(alert.id)) }
                        )
                    }
                }

                // ── 6. CATEGORY TRACKING ──
                item { Text("Category Spending Limits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                items(state.categoryBudgets) { budget ->
                    CategoryBudgetCard(
                        budget = budget,
                        currencyCode = currencyCode,
                        onLimitChange = { viewModel.onEvent(MonthlyGoalsEvent.EnteredCategoryLimit(budget.category, it)) }
                    )
                }

                item {
                    Button(
                        onClick = { viewModel.onEvent(MonthlyGoalsEvent.SaveGoals) },
                        modifier = Modifier.fillMaxWidth().height(60.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Save, null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Active & Save All Plan", fontWeight = FontWeight.Black)
                    }
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }

            // AI ASSISTANT OVERLAY
            AnimatedVisibility(
                visible = state.isAiChatVisible,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                AiAssistantPanel(
                    state = state,
                    onDismiss = { viewModel.onEvent(MonthlyGoalsEvent.ToggleAiChat(false)) },
                    onSendMessage = { viewModel.onEvent(MonthlyGoalsEvent.SendAiMessage(it)) }
                )
            }
        }
    }
}

@Composable
fun ServiceItem(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.1f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = color)
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
fun BudgetOverviewCard(totalBudget: Double, spent: Double, currencyCode: String, healthScore: Int, rotation: Float) {
    val progress = if (totalBudget > 0) (spent / totalBudget).coerceIn(0.0, 1.0).toFloat() else 0f
    
    // ANIMATED PROGRESS BAR
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "progress"
    )
    
    val progressColor = if (progress >= 1.0f) Color.Red else if (progress >= 0.8f) Color(0xFFF1C40F) else Color(0xFF2ECC71)

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Total Actual Spent", style = MaterialTheme.typography.labelSmall)
                    Text(CurrencyHelper.formatAmount(spent, currencyCode), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                }
                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.3f)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Text("Health: $healthScore%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(12.dp).clip(CircleShape),
                color = progressColor,
                trackColor = Color.White.copy(alpha = 0.3f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Monthly Plan: ${CurrencyHelper.formatAmount(totalBudget, currencyCode)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                // ROTATING INSIGHT ICON
                Icon(
                    Icons.Rounded.Insights, 
                    null, 
                    tint = progressColor, 
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation }
                )
            }
        }
    }
}

@Composable
fun CategoryBudgetCard(budget: CategoryBudget, currencyCode: String, onLimitChange: (String) -> Unit) {
    val categoryIcon = when (budget.category.lowercase()) {
        "food" -> Icons.Rounded.Restaurant
        "transport" -> Icons.Rounded.DirectionsCar
        "bills" -> Icons.Rounded.ReceiptLong
        "shopping" -> Icons.Rounded.ShoppingCart
        "entertainment" -> Icons.Rounded.SportsEsports
        "savings" -> Icons.Rounded.Savings
        else -> Icons.Rounded.Category
    }
    
    val progressColor = if (budget.progress >= 1.0f) Color.Red else MaterialTheme.colorScheme.primary
    val statusIcon = if (budget.progress >= 1.0f) Icons.Rounded.Dangerous else if (budget.progress >= 0.8f) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle

    // ANIMATED PROGRESS
    val animatedProgress by animateFloatAsState(targetValue = budget.progress, label = "")

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(categoryIcon, null, tint = progressColor)
                Spacer(modifier = Modifier.width(12.dp))
                Text(budget.category, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                
                Icon(statusIcon, null, tint = progressColor, modifier = Modifier.size(24.dp).padding(end = 4.dp))
                
                OutlinedTextField(
                    value = if (budget.limitAmount > 0) budget.limitAmount.toInt().toString() else "",
                    onValueChange = onLimitChange,
                    modifier = Modifier.width(90.dp),
                    placeholder = { Text("Limit") },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(progress = { animatedProgress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = progressColor)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Spent: ${CurrencyHelper.formatAmount(budget.spentAmount, currencyCode)}", style = MaterialTheme.typography.labelSmall)
                Text("Left: ${CurrencyHelper.formatAmount(budget.remainingAmount, currencyCode)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (budget.remainingAmount < 0) Color.Red else Color.Unspecified)
            }
        }
    }
}

@Composable
fun FullFunctionAlertCard(alert: BudgetAlert, onAction: () -> Unit, onDismiss: () -> Unit) {
    val bgColor = if (alert.severity == AlertSeverity.CRITICAL) Color(0xFFFFEBEE) else Color(0xFFFFF8E1)
    val iconColor = if (alert.severity == AlertSeverity.CRITICAL) Color.Red else Color(0xFFF39C12)

    Card(modifier = Modifier.fillMaxWidth().clickable { onAction() }, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = bgColor)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationImportant, null, tint = iconColor)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(alert.title, fontWeight = FontWeight.Black, color = iconColor)
                Text(alert.message, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = iconColor.copy(alpha = 0.5f))
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null, tint = iconColor.copy(alpha = 0.4f)) }
        }
    }
}

@Composable
fun AiAssistantPanel(state: MonthlyGoalsState, onDismiss: () -> Unit, onSendMessage: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    var text by remember { mutableStateOf("") }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SmartToy, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Budget Assistant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, null) }
            }
            LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                items(state.chatMessages) { msg ->
                    ChatBubble(msg)
                }
                if (state.isAiLoading) { item { CircularProgressIndicator(modifier = Modifier.size(24.dp).padding(8.dp)) } }
            }
            OutlinedTextField(
                value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().padding(16.dp),
                placeholder = { Text("How do I set a food budget?") },
                trailingIcon = { IconButton(onClick = { if(text.isNotBlank()){ onSendMessage(text); text = ""; focusManager.clearFocus() } }) { Icon(Icons.AutoMirrored.Filled.Send, null) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if(text.isNotBlank()){ onSendMessage(text); text = ""; focusManager.clearFocus() } }),
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

@Composable
fun ChatBubble(msg: ChatMessage) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start) {
        Surface(
            color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = if (msg.isUser) 16.dp else 0.dp, bottomEnd = if (msg.isUser) 0.dp else 16.dp)
        ) {
            Text(text = msg.content, modifier = Modifier.padding(12.dp), color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun GoalPlannerDialog(currentIncome: String, currentExpense: String, currencyCode: String, onDismiss: () -> Unit, onConfirm: (String, String) -> Unit) {
    var income by remember { mutableStateOf(currentIncome) }
    var expense by remember { mutableStateOf(currentExpense) }
    val savings = (income.toDoubleOrNull() ?: 0.0) - (expense.toDoubleOrNull() ?: 0.0)
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(32.dp)) {
            Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFF9B59B6), modifier = Modifier.size(56.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Budget Goal", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(24.dp))
                OutlinedTextField(value = income, onValueChange = { income = it }, label = { Text("Monthly Income Target") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(value = expense, onValueChange = { expense = it }, label = { Text("Spending Limit") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp))
                Spacer(modifier = Modifier.height(24.dp))
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Target Savings: ${CurrencyHelper.formatAmount(savings, currencyCode)}", modifier = Modifier.padding(16.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(28.dp))
                Button(onClick = { onConfirm(income, expense) }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) {
                    Text("Active Budget", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

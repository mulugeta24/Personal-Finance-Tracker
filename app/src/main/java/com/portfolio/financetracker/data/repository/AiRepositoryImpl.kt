package com.portfolio.financetracker.data.repository

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import com.portfolio.financetracker.data.remote.groq.AiInsightResponse
import com.portfolio.financetracker.data.remote.groq.GroqApi
import com.portfolio.financetracker.data.remote.groq.GroqMessage
import com.portfolio.financetracker.domain.repository.AiRepository
import kotlinx.serialization.json.Json
import javax.inject.Inject

class AiRepositoryImpl @Inject constructor(
    private val groqApi: GroqApi // Keep for backwards compatibility if needed
) : AiRepository {

    private val geminiApiKey = "AlzaSyAeF4dUhzGr8XCvCBPFHjzGVYaRPvl1E4Y"
    
    private val generativeModel = GenerativeModel(
        modelName = "gemini-1.5-flash",
        apiKey = geminiApiKey
    )
    
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getAiInsights(
        transactionsJson: String,
        budgetsJson: String
    ): AiInsightResponse {
        val prompt = """
            You are a smart financial assistant. Analyze the following financial data and provide insights.
            
            Transactions:
            $transactionsJson
            
            Budgets:
            $budgetsJson
            
            Provide the response in the following JSON format:
            {
                "summary": "Overall financial health summary",
                "daily_avg_insight": "Insight about daily average spending",
                "budget_warning": "Warning if near or over budget, else null",
                "unusual_spending": ["List of unusual transactions or patterns"],
                "recommendations": ["Actionable financial advice"],
                "predicted_burn_rate_message": "Prediction about end-of-month spending"
            }
            
            Be concise, human-friendly, and avoid technical jargon. Use ETB as currency.
        """.trimIndent()

        val response = generativeModel.generateContent(prompt)
        val content = response.text ?: throw Exception("Empty AI response")
        
        // Clean markdown if present
        val cleanJson = content.substringAfter("```json").substringBeforeLast("```").trim()
        val finalJson = if (cleanJson.isEmpty()) content.trim() else cleanJson
        
        return json.decodeFromString<AiInsightResponse>(finalJson)
    }

    override suspend fun getChatResponse(messages: List<GroqMessage>): String {
        val chat = generativeModel.startChat()
        
        // Convert history if needed, but for simplicity just sending the last prompt with context
        val lastUserMessage = messages.lastOrNull { it.role == "user" }?.content ?: "Hello"
        val systemInstruction = messages.firstOrNull { it.role == "system" }?.content ?: ""
        
        val fullPrompt = "$systemInstruction\n\nUser Question: $lastUserMessage"
        
        val response = generativeModel.generateContent(fullPrompt)
        return response.text ?: "I'm sorry, I couldn't generate a response."
    }
}

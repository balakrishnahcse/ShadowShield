package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.network.Content
import com.example.network.GenerateContentRequest
import com.example.network.Part
import com.example.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ChatMessage(val text: String, val isUser: Boolean, val isLoading: Boolean = false)

class AssistantViewModel : ViewModel() {
    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage("Hello. I am your ShadowShield AI Assistant. How can I assist you with your safety today?", isUser = false)
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        
        val userMsg = ChatMessage(text, isUser = true)
        val loadingMsg = ChatMessage("", isUser = false, isLoading = true)
        
        _messages.value = _messages.value + userMsg + loadingMsg

        viewModelScope.launch {
            try {
                // Build context from previous messages
                val contents = _messages.value
                    .filter { !it.isLoading }
                    .map { msg ->
                        Content(parts = listOf(Part(text = msg.text)))
                    }
                
                val request = GenerateContentRequest(contents = contents)
                val response = RetrofitClient.service.generateContent(BuildConfig.GEMINI_API_KEY, request)
                
                val replyText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                    ?: "Sorry, I could not generate a response."
                
                // Remove loading message and add reply
                _messages.value = _messages.value.filter { !it.isLoading } + ChatMessage(replyText, isUser = false)
            } catch (e: Exception) {
                _messages.value = _messages.value.filter { !it.isLoading } + ChatMessage("Error: ${e.localizedMessage}", isUser = false)
            }
        }
    }
}

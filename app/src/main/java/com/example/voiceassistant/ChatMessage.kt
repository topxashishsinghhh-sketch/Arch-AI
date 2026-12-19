package com.example.voiceassistant

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val isAction: Boolean = false
)

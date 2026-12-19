package com.example.voiceassistant

import android.content.Context
import com.example.voiceassistant.db.AppDatabase
import com.example.voiceassistant.db.Conversation
import com.example.voiceassistant.db.MessageEntity
import kotlinx.coroutines.flow.first

/**
 * Saves and loads conversation history in the local Room database.
 * Only used when the user turns history on in Settings.
 */
class HistoryStore(context: Context) {

    private val conversationDao = AppDatabase.getDatabase(context).conversationDao()
    private val messageDao = AppDatabase.getDatabase(context).messageDao()
    private var conversationId: Long? = null

    suspend fun loadMessages(): List<ChatMessage> {
        return try {
            val conversation = conversationDao.getAllConversations().first().firstOrNull()
                ?: return emptyList()
            conversationId = conversation.id
            messageDao.getMessagesForConversation(conversation.id).first()
                .map { ChatMessage(text = it.text, isUser = it.isUser) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addMessage(message: ChatMessage) {
        try {
            val id = conversationId
                ?: conversationDao.getAllConversations().first().firstOrNull()?.id
                ?: conversationDao.insertConversation(Conversation(title = "Conversation"))
            conversationId = id
            messageDao.insertMessage(
                MessageEntity(conversationId = id, text = message.text, isUser = message.isUser)
            )
        } catch (e: Exception) {
            // History is best effort. Do not break the voice flow.
        }
    }

    suspend fun clear() {
        try {
            messageDao.deleteAllMessages()
            conversationDao.deleteAllConversations()
            conversationId = null
        } catch (e: Exception) {
            // Ignore.
        }
    }
}

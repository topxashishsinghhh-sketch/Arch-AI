package com.example.voiceassistant

import android.content.Context
import com.example.voiceassistant.db.AppDatabase
import com.example.voiceassistant.db.Conversation
import com.example.voiceassistant.db.MessageEntity
import kotlinx.coroutines.flow.first

/**
 * Saves and loads conversation history in the local Room database.
 * Message text and conversation titles are stored encrypted with a key in the Android Keystore.
 * Only used when the user turns history on in Settings.
 */
class HistoryStore(context: Context) {

    private val crypto = ChatCrypto(context.applicationContext)
    private val conversationDao = AppDatabase.getDatabase(context).conversationDao()
    private val messageDao = AppDatabase.getDatabase(context).messageDao()
    private var conversationId: Long? = null

    suspend fun loadMessages(): List<ChatMessage> {
        return try {
            val conversation = conversationDao.getAllConversations().first().firstOrNull()
                ?: return emptyList()
            conversationId = conversation.id
            // Old rows from before encryption are plain text. Encrypt them now.
            if (crypto.decryptOrNull(conversation.title) == null && !ChatCipher.isEncrypted(conversation.title)) {
                updateTitleSafely(conversation)
            }
            val messages = mutableListOf<ChatMessage>()
            for (entity in messageDao.getMessagesForConversation(conversation.id).first()) {
                val decrypted = crypto.decryptOrNull(entity.text)
                when {
                    decrypted != null -> messages.add(ChatMessage(text = decrypted, isUser = entity.isUser))
                    !ChatCipher.isEncrypted(entity.text) -> {
                        // Old plain-text row: show it and store it encrypted from now on.
                        updateTextSafely(entity)
                        messages.add(ChatMessage(text = entity.text, isUser = entity.isUser))
                    }
                    else -> {
                        // Encrypted row that this phone's key cannot read. Skip it.
                    }
                }
            }
            messages
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun addMessage(message: ChatMessage) {
        try {
            val id = conversationId
                ?: conversationDao.getAllConversations().first().firstOrNull()?.id
                ?: conversationDao.insertConversation(Conversation(title = crypto.encrypt("Conversation")))
            conversationId = id
            messageDao.insertMessage(
                MessageEntity(
                    conversationId = id,
                    text = crypto.encrypt(message.text),
                    isUser = message.isUser
                )
            )
        } catch (e: Exception) {
            // History is best effort. Do not break the voice flow, and do not save plain text.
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

    private suspend fun updateTitleSafely(conversation: Conversation) {
        try {
            conversationDao.updateConversationTitle(conversation.id, crypto.encrypt(conversation.title))
        } catch (e: Exception) {
            // Keep going. The row still works as plain text until the next try.
        }
    }

    private suspend fun updateTextSafely(entity: MessageEntity) {
        try {
            messageDao.updateMessageText(entity.id, crypto.encrypt(entity.text))
        } catch (e: Exception) {
            // Keep going. The row still works as plain text until the next try.
        }
    }
}

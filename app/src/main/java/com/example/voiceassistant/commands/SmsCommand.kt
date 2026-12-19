package com.example.voiceassistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract

data class SmsRequest(val recipient: String, val body: String)

object SmsParser {
    private val prefixes = listOf("send a message to ", "send a text to ", "send text to ", "text ")
    private val bodySeparators = listOf(" saying ", " that says ", " with message ", " message ")

    fun parse(transcript: String): SmsRequest? {
        val t = transcript.trim()
        val lower = t.lowercase()
        val prefix = prefixes.firstOrNull { lower.startsWith(it) } ?: return null
        var rest = t.substring(prefix.length).trim()
        if (rest.isEmpty()) return null

        var body = ""
        for (separator in bodySeparators) {
            val index = rest.lowercase().indexOf(separator)
            if (index >= 0) {
                body = rest.substring(index + separator.length).trim()
                rest = rest.substring(0, index).trim()
                break
            }
        }
        if (rest.isEmpty()) return null
        return SmsRequest(rest, body)
    }
}

class SmsCommand : Command {

    override fun matches(transcript: String): Boolean {
        return SmsParser.parse(transcript) != null
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val request = SmsParser.parse(transcript)
            ?: return CommandResult.Handled("Who should I send the message to?")
        val recipient = request.recipient

        if (NUMBER_REGEX.matches(recipient)) {
            return askForBodyAndConfirm(recipient, recipient, request.body, context)
        }

        if (!hasPermission(context, Manifest.permission.READ_CONTACTS)) {
            return CommandResult.Handled("I need contacts permission to find $recipient. Please grant it in Settings.")
        }

        val contacts = findContacts(context, recipient)
        return when {
            contacts.isEmpty() -> CommandResult.Handled("I could not find $recipient in your contacts.")
            contacts.size == 1 -> {
                val (name, number) = contacts[0]
                askForBodyAndConfirm(number, name, request.body, context)
            }
            else -> {
                val choices = contacts.take(3)
                val names = choices.mapIndexed { index, contact ->
                    "${CallCommand.ordinal(index + 1)} ${contact.first}"
                }.joinToString(", ")
                CommandResult.NeedsInput("I found more than one contact: $names. Which one?") { answer ->
                    val picked = CallCommand.pickContact(answer, choices)
                    if (picked == null) {
                        CommandResult.Handled("I could not tell which contact you meant. Please say the full name.")
                    } else {
                        askForBodyAndConfirm(picked.second, picked.first, request.body, context)
                    }
                }
            }
        }
    }

    /** If the message text is missing, ask for it first. Then confirm before opening the SMS app. */
    private fun askForBodyAndConfirm(number: String, label: String, body: String, context: Context): CommandResult {
        if (body.isBlank()) {
            return CommandResult.NeedsInput("What should the message to $label say?") { answerText ->
                val text = answerText.trim()
                if (text.isEmpty() || CommandRouter.isCancelPhrase(text)) {
                    CommandResult.Handled("Cancelled")
                } else {
                    CommandResult.NeedsConfirmation("Send \"$text\" to $label?") {
                        openSms(number, label, text, context)
                    }
                }
            }
        }
        return CommandResult.NeedsConfirmation("Send \"$body\" to $label?") {
            openSms(number, label, body, context)
        }
    }

    private fun findContacts(context: Context, query: String): List<Pair<String, String>> {
        val contacts = mutableListOf<Pair<String, String>>()
        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$query%"),
            null
        )
        cursor?.use {
            while (it.moveToNext()) {
                val name = it.getString(
                    it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                )
                val number = it.getString(
                    it.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                )
                if (!number.isNullOrBlank()) contacts.add(name to number)
            }
        }
        return contacts.distinctBy { it.second }
    }

    private fun openSms(number: String, label: String, body: String, context: Context): CommandResult {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(number)}")
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (body.isBlank()) {
                CommandResult.Handled("Opening messages to $label")
            } else {
                CommandResult.Handled("Message ready for $label")
            }
        } catch (e: Exception) {
            CommandResult.Handled("I could not open the messaging app.")
        }
    }

    private fun hasPermission(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private val NUMBER_REGEX = Regex("^[0-9+\\s\\-()]{3,}$")
    }
}

package com.example.voiceassistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract

class CallCommand(private val directCalling: () -> Boolean = { false }) : Command {

    override fun matches(transcript: String): Boolean {
        return transcript.startsWith("call ") ||
            transcript.startsWith("dial ") ||
            transcript.startsWith("phone ")
    }

    override suspend fun execute(transcript: String, context: Context): CommandResult {
        val trimmed = transcript.trim()
        val lower = trimmed.lowercase()
        val query = when {
            lower.startsWith("call ") -> stripPrefixIgnoreCase(trimmed, "call ")
            lower.startsWith("dial ") -> stripPrefixIgnoreCase(trimmed, "dial ")
            else -> stripPrefixIgnoreCase(trimmed, "phone ")
        }
        if (query.isEmpty()) return CommandResult.Handled("Who do you want to call?")

        if (NUMBER_REGEX.matches(query)) {
            return CommandResult.NeedsConfirmation("Call $query?") {
                dial(query, query, directCalling(), context)
            }
        }

        if (!hasPermission(context, Manifest.permission.READ_CONTACTS)) {
            return CommandResult.Handled("I need contacts permission to find $query. Please grant it in Settings.")
        }

        return resolveContact(context, query)
    }

    private fun resolveContact(context: Context, query: String): CommandResult {
        val contacts = findContacts(context, query)
        return when {
            contacts.isEmpty() -> CommandResult.Handled("I could not find $query in your contacts.")
            contacts.size == 1 -> {
                val (name, number) = contacts[0]
                CommandResult.NeedsConfirmation("Call $name?") {
                    dial(number, name, directCalling(), context)
                }
            }
            else -> {
                val choices = contacts.take(3)
                val names = choices.mapIndexed { index, contact ->
                    "${ordinal(index + 1)} ${contact.first}"
                }.joinToString(", ")
                CommandResult.NeedsInput("I found more than one contact: $names. Which one?") { answer ->
                    val picked = pickContact(answer, choices)
                    if (picked == null) {
                        CommandResult.Handled("I could not tell which contact you meant. Please say the full name.")
                    } else {
                        CommandResult.NeedsConfirmation("Call ${picked.first}?") {
                            dial(picked.second, picked.first, directCalling(), context)
                        }
                    }
                }
            }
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

    private fun dial(number: String, label: String, wantsDirect: Boolean, context: Context): CommandResult {
        val canDirect = wantsDirect && hasPermission(context, Manifest.permission.CALL_PHONE)
        val action = if (canDirect) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action).apply {
            data = Uri.parse("tel:${Uri.encode(number)}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            when {
                canDirect -> CommandResult.Handled("Calling $label")
                wantsDirect -> CommandResult.Handled("Phone permission is off. Opening the dialer for $label")
                else -> CommandResult.Handled("Opening dialer for $label")
            }
        } catch (e: Exception) {
            CommandResult.Handled("I could not open the dialer.")
        }
    }

    private fun hasPermission(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private val NUMBER_REGEX = Regex("^[0-9+\\s\\-()]{3,}$")

        internal fun ordinal(n: Int): String = when (n) {
            1 -> "first"
            2 -> "second"
            3 -> "third"
            else -> "${n}th"
        }

        /** Picks a contact from a spoken answer such as "the second one" or "call John Smith". */
        internal fun pickContact(answer: String, choices: List<Pair<String, String>>): Pair<String, String>? {
            val lower = answer.lowercase().trim()
            val ordinalMatch = Regex("\\b(first|second|third|1st|2nd|3rd|one|two|three|1|2|3)\\b").find(lower)
            if (ordinalMatch != null) {
                val index = when (ordinalMatch.groupValues[1]) {
                    "first", "1st", "one", "1" -> 0
                    "second", "2nd", "two", "2" -> 1
                    "third", "3rd", "three", "3" -> 2
                    else -> -1
                }
                if (index in choices.indices) return choices[index]
            }
            return choices.firstOrNull { lower.contains(it.first.lowercase()) }
        }
    }
}

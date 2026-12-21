package com.example.voiceassistant

import android.content.Context
import android.provider.ContactsContract

/** Relation words such as "father" or "mummy", mapped to contact relation labels. */
object ContactRelations {
    private val groups = listOf(
        listOf("father", "dad", "papa", "pita", "pitaji"),
        listOf("mother", "mom", "mum", "mummy", "mata", "maa"),
        listOf("brother", "bhai", "bhaiya"),
        listOf("sister", "behen", "behan", "didi"),
        listOf("wife", "patni", "biwi"),
        listOf("husband", "pati"),
        listOf("son", "beta"),
        listOf("daughter", "beti"),
        listOf("friend", "dost")
    )

    /** Aliases for a relation word, or null when the text is not a relation word. */
    fun aliasesFor(query: String): List<String>? {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return null
        return groups.firstOrNull { group -> group.any { it == q } }
    }

    /** True when the stored relation label (for example "father") matches the spoken word. */
    fun matchesRelation(label: String, query: String): Boolean {
        val l = label.trim().lowercase()
        val aliases = aliasesFor(query)
        if (aliases != null) {
            return aliases.any { l == it || l.contains(it) }
        }
        val q = query.trim().lowercase()
        return q.isNotEmpty() && (l == q || l.contains(q))
    }
}

/**
 * Finds phone contacts by name or by relation ("father", "mummy").
 * Uses only the READ_CONTACTS permission that the user grants in Settings.
 */
object ContactLookup {

    fun find(context: Context, query: String): List<Pair<String, String>> {
        val direct = findByName(context, query)
        if (direct.isNotEmpty()) return direct
        return findByRelation(context, query)
    }

    private fun findByName(context: Context, query: String): List<Pair<String, String>> {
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

    private fun findByRelation(context: Context, query: String): List<Pair<String, String>> {
        val resolver = context.contentResolver
        val contactIds = mutableListOf<Long>()
        val relationCursor = try {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Relation.NAME
                ),
                "${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(ContactsContract.CommonDataKinds.Relation.CONTENT_ITEM_TYPE),
                null
            )
        } catch (e: Exception) {
            null
        }
        relationCursor?.use {
            while (it.moveToNext()) {
                val id = it.getLong(0)
                val label = it.getString(1) ?: ""
                if (ContactRelations.matchesRelation(label, query)) contactIds.add(id)
            }
        }
        if (contactIds.isEmpty()) return emptyList()

        val contacts = mutableListOf<Pair<String, String>>()
        for (id in contactIds.distinct()) {
            val phoneCursor = resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(id.toString()),
                null
            )
            phoneCursor?.use {
                while (it.moveToNext()) {
                    val name = it.getString(0)
                    val number = it.getString(1)
                    if (!number.isNullOrBlank()) contacts.add(name to number)
                }
            }
        }
        return contacts.distinctBy { it.second }
    }
}

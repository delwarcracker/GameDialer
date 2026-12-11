package com.gamedialer.app.auth

import android.Manifest
import android.accounts.Account
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.gamedialer.app.ui.ContactItem

data class ContactImportResult(
    val importedCount: Int,
    val skippedDuplicates: Int,
    val message: String
)

object GoogleContactImporter {

    fun getDeviceGoogleAccounts(context: Context, signedInEmail: String? = null): List<String> {
        val found = LinkedHashSet<String>()
        if (!signedInEmail.isNullOrBlank() && signedInEmail.contains("@")) {
            found.add(signedInEmail.trim())
        }
        try {
            val am = AccountManager.get(context)
            am.getAccountsByType("com.google").forEach { acct ->
                if (acct.name.isNotBlank()) found.add(acct.name.trim())
            }
        } catch (_: Throwable) {
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            == PackageManager.PERMISSION_GRANTED
        ) {
            try {
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.ACCOUNT_NAME),
                    "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                    arrayOf("com.google"),
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(0)?.trim()
                        if (!name.isNullOrBlank()) found.add(name)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return found.toList()
    }

    fun countGoogleSyncedContacts(context: Context): Int {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return 0
        }
        return try {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(ContactsContract.RawContacts._ID),
                "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ? AND ${ContactsContract.RawContacts.DELETED} = 0",
                arrayOf("com.google"),
                null
            )?.use { it.count } ?: 0
        } catch (_: Throwable) {
            0
        }
    }

    fun requestGoogleSync(account: Account): Boolean {
        return try {
            val extras = Bundle().apply {
                putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
                putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
            }
            try {
                ContentResolver.setSyncAutomatically(account, ContactsContract.AUTHORITY, true)
            } catch (_: Throwable) {
            }
            ContentResolver.requestSync(account, ContactsContract.AUTHORITY, extras)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        existingContacts: List<ContactItem>,
        targetGoogleAccountName: String? = null
    ): ContactImportResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ContactImportResult(0, 0, "Write Contacts permission needed to save imported contacts.")
        }

        val rawText = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
            return ContactImportResult(0, 0, e.localizedMessage ?: "Unable to read selected file.")
        } ?: return ContactImportResult(0, 0, "Selected file is empty or unreadable.")

        val parsed = if (rawText.contains("BEGIN:VCARD", ignoreCase = true)) {
            parseVCard(rawText)
        } else {
            parseGoogleCsv(rawText)
        }

        if (parsed.isEmpty()) {
            return ContactImportResult(
                0,
                0,
                "No contacts found. Export .vcf or Google .csv from Google Contacts."
            )
        }

        val existingKeys = existingContacts.map { c ->
            normalizeDigits(c.number)
        }.filter { it.isNotBlank() }.toMutableSet()

        var imported = 0
        var skipped = 0

        for (item in parsed) {
            val norm = normalizeDigits(item.number)
            if (norm.isBlank() || !existingKeys.add(norm)) {
                skipped++
                continue
            }
            if (insertContact(context, item.name, item.number, targetGoogleAccountName)) {
                imported++
            }
        }

        val msg = when {
            imported > 0 -> "Imported $imported contacts ($skipped duplicates skipped)."
            skipped > 0 -> "All $skipped contacts are already on your phone."
            else -> "Could not insert contacts from file."
        }
        return ContactImportResult(imported, skipped, msg)
    }

    private fun insertContact(
        context: Context,
        displayName: String,
        phoneNumber: String,
        googleAccountName: String?
    ): Boolean {
        return try {
            val ops = ArrayList<ContentProviderOperation>()
            val rawBuilder = ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
            if (!googleAccountName.isNullOrBlank()) {
                rawBuilder
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, "com.google")
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, googleAccountName)
            } else {
                rawBuilder
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
            }
            ops.add(rawBuilder.build())

            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                    .withValue(
                        ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                        displayName.ifBlank { phoneNumber }
                    )
                    .build()
            )

            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phoneNumber)
                    .withValue(
                        ContactsContract.CommonDataKinds.Phone.TYPE,
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    )
                    .build()
            )

            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseVCard(text: String): List<ContactItem> {
        val unfolded = text.replace("\r\n ", "")
            .replace("\r\n\t", "")
            .replace("\n ", "")
            .replace("\n\t", "")

        val results = mutableListOf<ContactItem>()
        val cards = unfolded.split(Regex("(?i)BEGIN:VCARD"))
        for (card in cards) {
            if (!card.contains("END:VCARD", ignoreCase = true)) continue
            var fnName = ""
            var nFallback = ""
            val phones = mutableListOf<String>()

            card.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                val colonIdx = line.indexOf(':')
                if (colonIdx <= 0) return@forEach
                val key = line.substring(0, colonIdx).uppercase()
                val value = line.substring(colonIdx + 1).trim()
                when {
                    key == "FN" || key.startsWith("FN;") -> {
                        if (value.isNotBlank()) fnName = value
                    }
                    key == "N" || key.startsWith("N;") -> {
                        val parts = value.split(';').map { it.trim() }.filter { it.isNotBlank() }
                        if (parts.isNotEmpty()) {
                            nFallback = parts.reversed().joinToString(" ")
                        }
                    }
                    key == "TEL" || key.startsWith("TEL;") -> {
                        val cleaned = value.removePrefix("tel:").trim()
                        if (cleaned.isNotBlank()) phones.add(cleaned)
                    }
                }
            }

            val finalName = fnName.ifBlank { nFallback }
            phones.forEach { num ->
                results.add(ContactItem(finalName.ifBlank { num }, num))
            }
        }
        return results
    }

    private fun parseGoogleCsv(text: String): List<ContactItem> {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) return emptyList()

        val headers = splitCsvLine(lines.first()).map { it.trim().lowercase() }
        val nameIdx = headers.indexOfFirst { it == "name" }
        val firstIdx = headers.indexOfFirst { it == "first name" || it == "given name" }
        val lastIdx = headers.indexOfFirst { it == "last name" || it == "family name" }
        val phoneCols = headers.mapIndexedNotNull { idx, h ->
            if (h.contains("phone") && (h.contains("value") || h == "phone" || h == "mobile")) idx else null
        }.ifEmpty {
            headers.mapIndexedNotNull { idx, h -> if (h.contains("phone")) idx else null }
        }

        if (phoneCols.isEmpty()) return emptyList()

        val results = mutableListOf<ContactItem>()
        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            val nameVal = when {
                nameIdx in cols.indices && cols[nameIdx].isNotBlank() -> cols[nameIdx].trim()
                else -> listOfNotNull(
                    cols.getOrNull(firstIdx)?.trim()?.takeIf { it.isNotBlank() },
                    cols.getOrNull(lastIdx)?.trim()?.takeIf { it.isNotBlank() }
                ).joinToString(" ")
            }
            for (pIdx in phoneCols) {
                val rawPhone = cols.getOrNull(pIdx)?.trim().orEmpty()
                rawPhone.split(":::").map { it.trim() }.filter { it.isNotBlank() }.forEach { num ->
                    results.add(ContactItem(nameVal.ifBlank { num }, num))
                }
            }
        }
        return results
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    private fun normalizeDigits(number: String): String {
        val digits = number.filter(Char::isDigit)
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }
}

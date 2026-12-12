package com.gamedialer.app.telecom

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.util.LruCache
import androidx.core.content.ContextCompat

data class ContactLookupResult(
    val name: String? = null,
    val photoUri: String? = null,
    val contactId: Long = 0L,
    val photo: Bitmap? = null
)

object ContactPhotoHelper {

    private val photoCache = object : LruCache<String, Bitmap>(64) {}

    fun normalizeTail(number: String): String {
        val digits = number.filter(Char::isDigit)
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    fun getCachedPhoto(key: String): Bitmap? =
        if (key.isBlank()) null else photoCache.get(key)

    fun loadBitmap(
        context: Context,
        photoUriStr: String? = null,
        contactId: Long = 0L,
        number: String = "",
        maxDim: Int = 256
    ): Bitmap? {
        val cacheKey = when {
            !photoUriStr.isNullOrBlank() -> "uri:$photoUriStr@$maxDim"
            contactId > 0L -> "cid:$contactId@$maxDim"
            number.isNotBlank() -> "num:${normalizeTail(number).ifBlank { number }}@$maxDim"
            else -> return null
        }
        photoCache.get(cacheKey)?.let { return it }

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }

        val resolver = context.contentResolver
        var bmp: Bitmap? = null

        // 1. Direct PHOTO_URI / PHOTO_THUMBNAIL_URI stream
        if (!photoUriStr.isNullOrBlank()) {
            bmp = decodeUriStream(resolver, Uri.parse(photoUriStr), maxDim)
        }

        // 2. Contact ID high-res -> thumbnail -> Data Photo.PHOTO BLOB
        if (bmp == null && contactId > 0L) {
            bmp = loadByContactId(resolver, contactId, maxDim)
        }

        // 3. Lookup via PhoneLookup / Phone table if only number was provided
        if (bmp == null && number.isNotBlank()) {
            val resolved = lookupContactDetails(context, number)
            if (!resolved.photoUri.isNullOrBlank()) {
                bmp = decodeUriStream(resolver, Uri.parse(resolved.photoUri), maxDim)
            }
            if (bmp == null && resolved.contactId > 0L) {
                bmp = loadByContactId(resolver, resolved.contactId, maxDim)
            }
        }

        if (bmp != null) {
            photoCache.put(cacheKey, bmp)
        }
        return bmp
    }

    fun lookupContactDetails(context: Context, number: String): ContactLookupResult {
        if (number.isBlank()) return ContactLookupResult()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return ContactLookupResult()
        }

        val resolver = context.contentResolver
        var bestName: String? = null
        var bestPhotoUri: String? = null
        var bestContactId = 0L

        runCatching {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            resolver.query(
                lookupUri,
                arrayOf(
                    ContactsContract.PhoneLookup.CONTACT_ID,
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    bestContactId = cursor.getLong(0)
                    bestName = cursor.getString(1)?.takeIf { it.isNotBlank() }
                    bestPhotoUri = cursor.getString(2)?.takeIf { it.isNotBlank() }
                        ?: cursor.getString(3)?.takeIf { it.isNotBlank() }
                }
            }
        }

        if (bestName == null || (bestPhotoUri == null && bestContactId <= 0L)) {
            val targetDigits = number.filter(Char::isDigit)
            val targetTail = if (targetDigits.length >= 10) targetDigits.takeLast(10) else targetDigits
            if (targetDigits.length >= 7) {
                runCatching {
                    resolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(
                            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                            ContactsContract.CommonDataKinds.Phone.NUMBER,
                            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
                        ),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        val cidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
                        val thumbIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                        if (nameIdx >= 0 && numIdx >= 0) {
                            while (cursor.moveToNext()) {
                                val cNum = cursor.getString(numIdx).orEmpty().filter(Char::isDigit)
                                if (cNum.isBlank()) continue
                                val cTail = if (cNum.length >= 10) cNum.takeLast(10) else cNum
                                if (cNum == targetDigits || cTail == targetTail) {
                                    if (bestContactId <= 0L && cidIdx >= 0) {
                                        bestContactId = cursor.getLong(cidIdx)
                                    }
                                    if (bestName == null) {
                                        bestName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() }
                                    }
                                    if (bestPhotoUri == null) {
                                        val p = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                                        val t = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                                        bestPhotoUri = p?.takeIf { it.isNotBlank() } ?: t?.takeIf { it.isNotBlank() }
                                    }
                                    if (bestName != null && (bestPhotoUri != null || bestContactId > 0L)) {
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val bmp = when {
            !bestPhotoUri.isNullOrBlank() -> decodeUriStream(resolver, Uri.parse(bestPhotoUri), 256)
                ?: if (bestContactId > 0L) loadByContactId(resolver, bestContactId, 256) else null
            bestContactId > 0L -> loadByContactId(resolver, bestContactId, 256)
            else -> null
        }

        return ContactLookupResult(
            name = bestName,
            photoUri = bestPhotoUri,
            contactId = bestContactId,
            photo = bmp
        )
    }

    private fun loadByContactId(
        resolver: android.content.ContentResolver,
        contactId: Long,
        maxDim: Int
    ): Bitmap? {
        val contactUri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        // High-res photo stream
        runCatching {
            ContactsContract.Contacts.openContactPhotoInputStream(resolver, contactUri, true)?.use { stream ->
                decodeScaledStream(stream, maxDim)?.let { return it }
            }
        }
        // Standard thumbnail photo stream
        runCatching {
            ContactsContract.Contacts.openContactPhotoInputStream(resolver, contactUri, false)?.use { stream ->
                decodeScaledStream(stream, maxDim)?.let { return it }
            }
        }
        // Direct Data table Photo BLOB fallback (handles OEM/synced contacts)
        runCatching {
            resolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Photo.PHOTO),
                "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                arrayOf(contactId.toString(), ContactsContract.CommonDataKinds.Photo.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val bytes = cursor.getBlob(0)
                    if (bytes != null && bytes.isNotEmpty()) {
                        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (raw != null) return scaleBitmap(raw, maxDim)
                    }
                }
            }
        }
        return null
    }

    private fun decodeUriStream(
        resolver: android.content.ContentResolver,
        uri: Uri,
        maxDim: Int
    ): Bitmap? = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            decodeScaledStream(stream, maxDim)
        }
    }.getOrNull()

    private fun decodeScaledStream(stream: java.io.InputStream, maxDim: Int): Bitmap? {
        val raw = BitmapFactory.decodeStream(stream) ?: return null
        return scaleBitmap(raw, maxDim)
    }

    private fun scaleBitmap(raw: Bitmap, maxDim: Int): Bitmap {
        if (raw.width <= maxDim && raw.height <= maxDim) return raw
        val scale = maxDim.toFloat() / maxOf(raw.width, raw.height).toFloat()
        val w = (raw.width * scale).toInt().coerceAtLeast(1)
        val h = (raw.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(raw, w, h, true).also {
            if (it !== raw) raw.recycle()
        }
    }
}

package com.saeed.simplesms.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import com.saeed.simplesms.util.TextNormalizer
import java.util.concurrent.ConcurrentHashMap

class SmsRepository(private val context: Context) {

    private val contactCache = ConcurrentHashMap<String, String>()

    fun resolveContactName(address: String): String? {
        if (address.isBlank()) return null
        contactCache[address]?.let { return it.ifEmpty { null } }
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0) ?: ""
                    contactCache[address] = name
                    name.ifEmpty { null }
                } else {
                    contactCache[address] = ""
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun getThreads(): List<SmsThread> {
        val threadMap = LinkedHashMap<Long, MutableList<TempRow>>()
        val projection = arrayOf(
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ
        )
        try {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null, null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val idxThread = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val idxAddr = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val idxBody = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val idxDate = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val idxRead = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val tId = cursor.getLong(idxThread)
                    val addr = cursor.getString(idxAddr) ?: "?"
                    val body = cursor.getString(idxBody) ?: ""
                    val date = cursor.getLong(idxDate)
                    val read = cursor.getInt(idxRead) == 1
                    threadMap.getOrPut(tId) { mutableListOf() }
                        .add(TempRow(tId, addr, body, date, read))
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }

        return threadMap.map { (tId, rows) ->
            val latest = rows.first()
            val unread = rows.count { !it.read }
            SmsThread(
                threadId = tId,
                address = latest.address,
                contactName = resolveContactName(latest.address),
                snippet = latest.body,
                date = latest.date,
                unreadCount = unread
            )
        }
    }

    fun getMessages(threadId: Long, addressFallback: String): List<SmsMessageItem> {
        val list = mutableListOf<SmsMessageItem>()
        val selection = if (threadId > 0) "${Telephony.Sms.THREAD_ID} = ?" else "${Telephony.Sms.ADDRESS} = ?"
        val args = arrayOf(if (threadId > 0) threadId.toString() else addressFallback)

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ
        )
        try {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                selection, args,
                "${Telephony.Sms.DATE} ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                val idxThread = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
                val idxAddr = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                val idxBody = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                val idxDate = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                val idxType = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)
                val idxRead = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val type = cursor.getInt(idxType)
                    val isSent = type == Telephony.Sms.MESSAGE_TYPE_SENT ||
                            type == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
                            type == Telephony.Sms.MESSAGE_TYPE_QUEUED
                    list.add(
                        SmsMessageItem(
                            id = cursor.getLong(idxId),
                            threadId = cursor.getLong(idxThread),
                            address = cursor.getString(idxAddr) ?: addressFallback,
                            body = cursor.getString(idxBody) ?: "",
                            date = cursor.getLong(idxDate),
                            isSent = isSent,
                            read = cursor.getInt(idxRead) == 1
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun sendSms(rawAddress: String, body: String, subId: Int = SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
        val address = TextNormalizer.normalizePhoneNumber(rawAddress).ifBlank { rawAddress }
        val smsManager = getSmsManager(subId)
        val parts = smsManager.divideMessage(body)
        if (parts.size > 1) {
            smsManager.sendMultipartTextMessage(address, null, parts, null, null)
        } else {
            smsManager.sendTextMessage(address, null, body, null, null)
        }
        saveSentSmsIfDefault(address, body, subId)
    }

    private fun getSmsManager(subId: Int): SmsManager {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = context.getSystemService(SmsManager::class.java)
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                base.createForSubscriptionId(subId)
            } else base
        } else {
            @Suppress("DEPRECATION")
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                SmsManager.getSmsManagerForSubscriptionId(subId)
            } else SmsManager.getDefault()
        }
    }

    private fun saveSentSmsIfDefault(address: String, body: String, subId: Int) {
        try {
            if (Telephony.Sms.getDefaultSmsPackage(context) == context.packageName) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                        put(Telephony.Sms.SUBSCRIPTION_ID, subId)
                    }
                }
                context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            }
        } catch (_: Exception) {
        }
    }

    fun markThreadAsRead(threadId: Long) {
        if (threadId <= 0) return
        try {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            context.contentResolver.update(
                Telephony.Sms.Inbox.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        } catch (_: Exception) {
        }
    }

    fun deleteThread(threadId: Long): Boolean {
        if (threadId <= 0) return false
        return try {
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            ) > 0
        } catch (_: Exception) {
            false
        }
    }

    private data class TempRow(
        val threadId: Long,
        val address: String,
        val body: String,
        val date: Long,
        val read: Boolean
    )
}

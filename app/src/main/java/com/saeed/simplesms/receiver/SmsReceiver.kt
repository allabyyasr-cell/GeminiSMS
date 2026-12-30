package com.saeed.simplesms.receiver

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.saeed.simplesms.SmsApp
import com.saeed.simplesms.data.SmsRepository
import com.saeed.simplesms.util.NotificationHelper

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val grouped = LinkedHashMap<String, StringBuilder>()
        var timestamp = System.currentTimeMillis()
        for (msg in messages) {
            val sender = msg.displayOriginatingAddress ?: continue
            timestamp = msg.timestampMillis
            grouped.getOrPut(sender) { StringBuilder() }.append(msg.displayMessageBody ?: "")
        }

        val repo = SmsRepository(context)
        for ((sender, bodyBuilder) in grouped) {
            val body = bodyBuilder.toString()
            try {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, sender)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, timestamp)
                    put(Telephony.Sms.READ, 0)
                    put(Telephony.Sms.SEEN, 0)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                }
                context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
            } catch (_: Exception) {
            }

            val displayName = repo.resolveContactName(sender) ?: sender
            NotificationHelper.showIncomingSms(context, sender, displayName, body)
        }

        context.sendBroadcast(Intent(SmsApp.ACTION_SMS_UPDATED).setPackage(context.packageName))
    }
}

package com.saeed.simplesms.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.saeed.simplesms.data.SmsRepository

class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "android.intent.action.RESPOND_VIA_MESSAGE") {
            val address = intent.data?.schemeSpecificPart?.substringBefore("?")
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!address.isNullOrBlank() && !text.isNullOrBlank()) {
                SmsRepository(applicationContext).sendSms(address, text)
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

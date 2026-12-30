package com.saeed.simplesms.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telephony.SmsMessage
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.saeed.simplesms.R
import com.saeed.simplesms.SmsApp
import com.saeed.simplesms.data.SmsRepository
import com.saeed.simplesms.databinding.ActivityChatBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatActivity : AppCompatActivity() {

    private lateinit var b: ActivityChatBinding
    private lateinit var repo: SmsRepository
    private lateinit var adapter: MessageAdapter

    private var threadId: Long = -1L
    private var address: String = ""
    private var displayName: String = ""

    private var activeSims: List<SubscriptionInfo> = emptyList()
    private var selectedSimIndex = 0

    private val smsUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { loadMessages() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        b = ActivityChatBinding.inflate(layoutInflater)
        setContentView(b.root)

        repo = SmsRepository(this)
        parseIntent(intent)

        b.tvContactName.text = displayName
        b.tvContactNumber.text = address
        b.tvContactNumber.visibility = if (displayName == address) View.GONE else View.VISIBLE

        b.btnBack.setOnClickListener { finish() }
        b.btnCall.setOnClickListener {
            if (address.isNotBlank()) startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$address")))
        }
        b.btnDelete.setOnClickListener { confirmDeleteThread() }

        adapter = MessageAdapter { textToCopy ->
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("SMS", textToCopy))
            Toast.makeText(this, getString(R.string.copied_toast), Toast.LENGTH_SHORT).show()
        }

        b.recyclerMessages.layoutManager = LinearLayoutManager(this).apply { stackFromEnd = true }
        b.recyclerMessages.adapter = adapter

        setupSimSelector()
        setupComposer()
        loadMessages()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this, smsUpdateReceiver, IntentFilter(SmsApp.ACTION_SMS_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(smsUpdateReceiver)
    }

    private fun parseIntent(intent: Intent) {
        threadId = intent.getLongExtra(EXTRA_THREAD_ID, -1L)
        address = intent.getStringExtra(EXTRA_ADDRESS)
            ?: intent.data?.schemeSpecificPart?.substringBefore("?").orEmpty()
        displayName = intent.getStringExtra(EXTRA_NAME)
            ?: repo.resolveContactName(address)
            ?: address
        val prefill = intent.getStringExtra("sms_body") ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!prefill.isNullOrBlank()) b.etMessage.setText(prefill)
    }

    private fun setupSimSelector() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            b.chipSim.visibility = View.GONE
            return
        }
        val subMgr = getSystemService(SubscriptionManager::class.java)
        activeSims = try { subMgr.activeSubscriptionInfoList.orEmpty() } catch (_: Exception) { emptyList() }

        if (activeSims.size > 1) {
            b.chipSim.visibility = View.VISIBLE
            updateSimLabel()
            b.chipSim.setOnClickListener {
                selectedSimIndex = (selectedSimIndex + 1) % activeSims.size
                updateSimLabel()
            }
        } else {
            b.chipSim.visibility = View.GONE
        }
    }

    private fun updateSimLabel() {
        val sim = activeSims[selectedSimIndex]
        b.chipSim.text = "SIM ${sim.simSlotIndex + 1}"
    }

    private fun setupComposer() {
        b.etMessage.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val text = s?.toString().orEmpty()
                if (text.isEmpty()) {
                    b.tvCharCounter.visibility = View.GONE
                } else {
                    val info = SmsMessage.calculateLength(text, false)
                    b.tvCharCounter.visibility = View.VISIBLE
                    b.tvCharCounter.text = "${info[2]} / ${info[0]}"
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        b.btnSend.setOnClickListener {
            val body = b.etMessage.text?.toString()?.trim().orEmpty()
            if (body.isEmpty() || address.isBlank()) return@setOnClickListener
            val subId = activeSims.getOrNull(selectedSimIndex)?.subscriptionId
                ?: SubscriptionManager.INVALID_SUBSCRIPTION_ID

            b.btnSend.isEnabled = false
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try { repo.sendSms(address, body, subId); true } catch (_: Exception) { false }
                }
                b.btnSend.isEnabled = true
                if (ok) {
                    b.etMessage.setText("")
                    loadMessages()
                } else {
                    Toast.makeText(this@ChatActivity, getString(R.string.send_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadMessages() {
        lifecycleScope.launch {
            val msgs = withContext(Dispatchers.IO) {
                if (threadId > 0) repo.markThreadAsRead(threadId)
                repo.getMessages(threadId, address)
            }
            if (threadId <= 0 && msgs.isNotEmpty()) threadId = msgs.last().threadId
            adapter.submitList(msgs) {
                if (msgs.isNotEmpty()) b.recyclerMessages.scrollToPosition(msgs.size - 1)
            }
        }
    }

    private fun confirmDeleteThread() {
        if (threadId <= 0) return
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_thread_title))
            .setMessage(getString(R.string.delete_thread_msg))
            .setPositiveButton(getString(R.string.btn_delete)) { _, _ ->
                lifecycleScope.launch {
                    val deleted = withContext(Dispatchers.IO) { repo.deleteThread(threadId) }
                    if (deleted) finish() else Toast.makeText(
                        this@ChatActivity, getString(R.string.default_required_delete), Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    companion object {
        const val EXTRA_THREAD_ID = "extra_thread_id"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_NAME = "extra_name"
    }
}

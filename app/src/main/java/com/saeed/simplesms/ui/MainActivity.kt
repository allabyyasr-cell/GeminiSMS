package com.saeed.simplesms.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.saeed.simplesms.R
import com.saeed.simplesms.SmsApp
import com.saeed.simplesms.data.SmsRepository
import com.saeed.simplesms.data.SmsThread
import com.saeed.simplesms.databinding.ActivityMainBinding
import com.saeed.simplesms.databinding.DialogNewMessageBinding
import com.saeed.simplesms.util.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var repo: SmsRepository
    private lateinit var adapter: ThreadAdapter
    private var allThreads: List<SmsThread> = emptyList()

    private val smsUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { loadThreads() }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { loadThreads() }

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        updateDefaultBanner()
        loadThreads()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        repo = SmsRepository(this)
        adapter = ThreadAdapter { thread ->
            startActivity(Intent(this, ChatActivity::class.java).apply {
                putExtra(ChatActivity.EXTRA_THREAD_ID, thread.threadId)
                putExtra(ChatActivity.EXTRA_ADDRESS, thread.address)
                putExtra(ChatActivity.EXTRA_NAME, thread.displayName)
            })
        }

        b.recyclerThreads.layoutManager = LinearLayoutManager(this)
        b.recyclerThreads.adapter = adapter
        b.swipeRefresh.setOnRefreshListener { loadThreads() }

        b.btnSetDefault.setOnClickListener { requestDefaultSmsRole() }
        b.btnThemeToggle.setOnClickListener { SmsApp.toggleDarkMode(this) }
        b.btnXiaomiSettings.setOnClickListener { openAppSettings() }
        b.fabNewMessage.setOnClickListener { showNewMessageDialog() }

        b.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?) = false
            override fun onQueryTextChange(newText: String?): Boolean {
                filterThreads(newText.orEmpty())
                return true
            }
        })

        requestRequiredPermissions()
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

    override fun onResume() {
        super.onResume()
        updateDefaultBanner()
        loadThreads()
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_PHONE_STATE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray()) else loadThreads()
    }

    private fun updateDefaultBanner() {
        val isDefault = Telephony.Sms.getDefaultSmsPackage(this) == packageName
        b.cardDefaultBanner.visibility = if (isDefault) View.GONE else View.VISIBLE
    }

    private fun requestDefaultSmsRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager.isRoleAvailable(RoleManager.ROLE_SMS) && !roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
                roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS))
            }
        } else {
            val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
            }
            roleLauncher.launch(intent)
        }
    }

    private fun openAppSettings() {
        Toast.makeText(this, getString(R.string.hyperos_hint), Toast.LENGTH_LONG).show()
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        })
    }

    private fun loadThreads() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) {
            b.swipeRefresh.isRefreshing = false
            return
        }
        b.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { repo.getThreads() }
            allThreads = list
            filterThreads(b.searchView.query?.toString().orEmpty())
            b.swipeRefresh.isRefreshing = false
            b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun filterThreads(query: String) {
        val q = TextNormalizer.normalizeForSearch(query.trim())
        val filtered = if (q.isEmpty()) {
            allThreads
        } else {
            allThreads.filter {
                TextNormalizer.normalizeForSearch(it.displayName).contains(q) ||
                    TextNormalizer.normalizeForSearch(it.address).contains(q) ||
                    TextNormalizer.normalizeForSearch(it.snippet).contains(q)
            }
        }
        adapter.submitList(filtered)
    }

    private fun showNewMessageDialog() {
        val dialogBinding = DialogNewMessageBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.new_chat))
            .setView(dialogBinding.root)
            .setPositiveButton(getString(R.string.btn_open)) { _, _ ->
                val number = TextNormalizer.normalizePhoneNumber(dialogBinding.etPhone.text?.toString().orEmpty())
                if (number.isNotEmpty()) {
                    startActivity(Intent(this, ChatActivity::class.java).apply {
                        putExtra(ChatActivity.EXTRA_ADDRESS, number)
                        putExtra(ChatActivity.EXTRA_NAME, number)
                    })
                }
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }
}

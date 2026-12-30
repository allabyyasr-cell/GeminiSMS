package com.saeed.simplesms.data

data class SmsThread(
    val threadId: Long,
    val address: String,
    val contactName: String?,
    val snippet: String,
    val date: Long,
    val unreadCount: Int
) {
    val displayName: String get() = contactName?.takeIf { it.isNotBlank() } ?: address
}

data class SmsMessageItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val isSent: Boolean,
    val read: Boolean
)

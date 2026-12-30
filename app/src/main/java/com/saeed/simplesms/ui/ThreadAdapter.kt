package com.saeed.simplesms.ui

import android.graphics.Typeface
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.saeed.simplesms.data.SmsThread
import com.saeed.simplesms.databinding.ItemThreadBinding

class ThreadAdapter(
    private val onClick: (SmsThread) -> Unit
) : ListAdapter<SmsThread, ThreadAdapter.VH>(DIFF) {

    inner class VH(val b: ItemThreadBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(ItemThreadBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val b = holder.b
        val name = item.displayName
        b.tvAvatar.text = name.firstOrNull()?.uppercase() ?: "#"
        b.tvName.text = name
        b.tvSnippet.text = item.snippet
        b.tvDate.text = DateUtils.getRelativeTimeSpanString(
            item.date,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        )

        val isUnread = item.unreadCount > 0
        b.tvName.setTypeface(null, if (isUnread) Typeface.BOLD else Typeface.NORMAL)
        b.tvSnippet.setTypeface(null, if (isUnread) Typeface.BOLD else Typeface.NORMAL)
        b.tvUnreadBadge.visibility = if (isUnread) View.VISIBLE else View.GONE
        b.tvUnreadBadge.text = item.unreadCount.toString()

        b.root.setOnClickListener { onClick(item) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SmsThread>() {
            override fun areItemsTheSame(a: SmsThread, b: SmsThread) = a.threadId == b.threadId
            override fun areContentsTheSame(a: SmsThread, b: SmsThread) = a == b
        }
    }
}

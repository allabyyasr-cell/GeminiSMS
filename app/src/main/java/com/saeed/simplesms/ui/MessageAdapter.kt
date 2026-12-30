package com.saeed.simplesms.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.saeed.simplesms.R
import com.saeed.simplesms.data.SmsMessageItem
import com.saeed.simplesms.databinding.ItemMessageReceivedBinding
import com.saeed.simplesms.databinding.ItemMessageSentBinding
import com.saeed.simplesms.util.OtpExtractor
import java.text.DateFormat
import java.util.Date

class MessageAdapter(
    private val onCopyText: (String) -> Unit
) : ListAdapter<SmsMessageItem, RecyclerView.ViewHolder>(DIFF) {

    private val timeFmt = DateFormat.getTimeInstance(DateFormat.SHORT)

    override fun getItemViewType(position: Int): Int = if (getItem(position).isSent) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == 1) {
            SentVH(ItemMessageSentBinding.inflate(inflater, parent, false))
        } else {
            ReceivedVH(ItemMessageReceivedBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = getItem(position)
        val time = timeFmt.format(Date(msg.date))
        if (holder is SentVH) {
            holder.b.tvBody.text = msg.body
            holder.b.tvTime.text = time
            holder.b.root.setOnLongClickListener { onCopyText(msg.body); true }
        } else if (holder is ReceivedVH) {
            holder.b.tvBody.text = msg.body
            holder.b.tvTime.text = time
            val otp = OtpExtractor.extract(msg.body)
            if (otp != null) {
                holder.b.btnCopyOtp.visibility = View.VISIBLE
                holder.b.btnCopyOtp.text = holder.itemView.context.getString(R.string.copy_otp_format, otp)
                holder.b.btnCopyOtp.setOnClickListener { onCopyText(otp) }
            } else {
                holder.b.btnCopyOtp.visibility = View.GONE
            }
            holder.b.root.setOnLongClickListener { onCopyText(msg.body); true }
        }
    }

    inner class SentVH(val b: ItemMessageSentBinding) : RecyclerView.ViewHolder(b.root)
    inner class ReceivedVH(val b: ItemMessageReceivedBinding) : RecyclerView.ViewHolder(b.root)

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SmsMessageItem>() {
            override fun areItemsTheSame(a: SmsMessageItem, b: SmsMessageItem) = a.id == b.id
            override fun areContentsTheSame(a: SmsMessageItem, b: SmsMessageItem) = a == b
        }
    }
}

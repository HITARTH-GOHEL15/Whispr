package com.app.whispr.ui.chat

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.app.whispr.data.remote.dto.Message
import com.app.whispr.databinding.ItemMessageReceivedBinding
import com.app.whispr.databinding.ItemMessageSendBinding

class ChatAdapter(
    private val currentUserEmail: String
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val messages = mutableListOf<Message>()

    companion object {
        private const val RECEIVED_VIEW = 0
        private const val SEND_VIEW = 1
    }

    override fun getItemCount(): Int = messages.size

    private fun isMyMessage(message: Message): Boolean {
        return message.sender?.email?.trim()
            ?.equals(currentUserEmail.trim(), ignoreCase = true) == true
    }

    override fun getItemViewType(position: Int): Int {
        return if (isMyMessage(messages[position])) {
            SEND_VIEW
        } else {
            RECEIVED_VIEW
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): RecyclerView.ViewHolder {

        val inflater = LayoutInflater.from(parent.context)

        return when (viewType) {
            SEND_VIEW -> SendMessageHolder(
                ItemMessageSendBinding.inflate(
                    inflater,
                    parent,
                    false
                )
            )

            else -> ReceivedMessageHolder(
                ItemMessageReceivedBinding.inflate(
                    inflater,
                    parent,
                    false
                )
            )
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int
    ) {
        val message = messages[position]

        when (holder) {
            is SendMessageHolder -> holder.bind(message)
            is ReceivedMessageHolder -> holder.bind(message)
        }
    }

    fun submitMessages(newMessages: List<Message>) {
        messages.clear()

        newMessages.forEach { message ->
            if (findMessageIndex(message) == -1) {
                messages.add(message)
            }
        }

        notifyDataSetChanged()
    }

    fun addMessage(message: Message) {
        val existingIndex = findMessageIndex(message)

        if (existingIndex != -1) {
            messages[existingIndex] = message
            notifyItemChanged(existingIndex)
            return
        }

        messages.add(message)
        notifyItemInserted(messages.lastIndex)
    }

    private fun findMessageIndex(message: Message): Int {
        return messages.indexOfFirst { existing ->

            val sameClientId =
                !message.clientId.isNullOrBlank() &&
                        !existing.clientId.isNullOrBlank() &&
                        message.clientId == existing.clientId

            val sameServerId =
                message.id != null &&
                        existing.id != null &&
                        message.id == existing.id

            sameClientId || sameServerId || existing == message
        }
    }

    inner class SendMessageHolder(
        private val binding: ItemMessageSendBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: Message) {
            val content = getMessageContent(item)

            binding.tvMessage.text = content
            binding.tvMessage.visibility =
                if (content.isBlank()) View.GONE else View.VISIBLE

            binding.tvTime.text = item.createdAt.orEmpty()

            bindAttachment(
                item = item,
                layout = binding.layoutAttachment,
                attachmentName = binding.tvAttachmentName,
                attachmentInfo = binding.tvAttachmentInfo,
                attachmentIcon = binding.tvAttachmentIcon,
                openAttachment = binding.tvOpenAttachment
            )
        }
    }

    inner class ReceivedMessageHolder(
        private val binding: ItemMessageReceivedBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: Message) {
            val content = getMessageContent(item)

            binding.tvMessage.text = content
            binding.tvMessage.visibility =
                if (content.isBlank()) View.GONE else View.VISIBLE

            binding.tvTime.text = item.createdAt.orEmpty()

            val senderName = item.sender?.name.orEmpty()

            binding.tvSender.text = senderName
            binding.tvSender.visibility =
                if (senderName.isBlank()) View.GONE else View.VISIBLE

            bindAttachment(
                item = item,
                layout = binding.layoutAttachment,
                attachmentName = binding.tvAttachmentName,
                attachmentInfo = binding.tvAttachmentInfo,
                attachmentIcon = binding.tvAttachmentIcon,
                openAttachment = binding.tvOpenAttachment
            )
        }
    }

    private fun bindAttachment(
        item: Message,
        layout: View,
        attachmentName: TextView,
        attachmentInfo: TextView,
        attachmentIcon: TextView,
        openAttachment: TextView
    ) {
        val attachment = item.attachment

        if (attachment == null) {
            layout.visibility = View.GONE
            openAttachment.setOnClickListener(null)
            return
        }

        layout.visibility = View.VISIBLE

        attachmentName.text =
            attachment.name?.takeIf { it.isNotBlank() }
                ?: "Unknown attachment"

        val mimeType = attachment.mimeType.orEmpty()
        val size = attachment.size ?: 0

        attachmentInfo.text = buildString {
            if (mimeType.isNotBlank()) {
                append(mimeType)
            }

            if (size > 0) {
                if (isNotEmpty()) append(" • ")

                append(
                    Formatter.formatFileSize(
                        layout.context,
                        size.toLong()
                    )
                )
            }
        }

        attachmentIcon.text = when {
            mimeType.startsWith("image/") -> "🖼️"
            mimeType.startsWith("video/") -> "🎬"
            mimeType.startsWith("audio/") -> "🎵"
            mimeType == "application/pdf" -> "📕"
            mimeType.contains("word") -> "📘"
            mimeType.contains("spreadsheet") -> "📗"
            else -> "📎"
        }

        val attachmentUrl = attachment.url

        openAttachment.visibility =
            if (attachmentUrl.isNullOrBlank()) {
                View.GONE
            } else {
                View.VISIBLE
            }

        openAttachment.setOnClickListener {
            val url = attachmentUrl
                ?: return@setOnClickListener

            val uri = Uri.parse(url)

            if (uri.scheme != "https" && uri.scheme != "http") {
                Toast.makeText(
                    layout.context,
                    "Invalid attachment URL",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val intent = Intent(Intent.ACTION_VIEW, uri)

            try {
                layout.context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(
                    layout.context,
                    "No application available to open this file",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun getMessageContent(message: Message): String {
        return when {
            !message.content.isNullOrBlank() ->
                message.content.orEmpty()

            !message.sticker?.emoji.isNullOrBlank() ->
                message.sticker?.emoji.orEmpty()

            else -> ""
        }
    }
}

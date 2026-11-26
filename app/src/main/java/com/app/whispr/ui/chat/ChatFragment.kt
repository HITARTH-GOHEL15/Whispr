package com.app.whispr.ui.chat

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.app.whispr.data.remote.websocket.ChatConnectionState
import com.app.whispr.databinding.FragmentChatBinding
import com.app.whispr.ui.viewModel.WebSocketViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ChatFragment : Fragment() {

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!

    private val viewModel: WebSocketViewModel by activityViewModels()

    private lateinit var chatAdapter: ChatAdapter

    private var groupName: String = ""
    private var groupSlug: String = ""
    private var email: String = ""



    private val attachmentPicker =
        registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            uri?.let { handleSelectedAttachment(it) }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        _binding = FragmentChatBinding.inflate(
            inflater,
            container,
            false
        )

        return binding.root
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        readArguments()
        setupToolbar()
        setupRecyclerView()
        setupSendButton()
        setupEmojiButton()
        setupAttachmentButton()
        observeChatState()

        connectToRoom()

    }

    private fun readArguments() {
        arguments?.let {
            groupName = it.getString("groupName").orEmpty()
            groupSlug = it.getString("groupSlug").orEmpty()
            email = it.getString("email").orEmpty()
        }

        binding.tvChatName.text = groupName
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener {
            viewModel.leaveRoom()
            findNavController().popBackStack()
        }
    }

    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter(
            currentUserEmail = email
        )

        binding.rvMessages.apply {
            layoutManager = LinearLayoutManager(
                requireContext()
            ).apply {
                stackFromEnd = true
            }

            adapter = chatAdapter
        }
    }

    private fun connectToRoom() {
        if (groupSlug.isBlank() || email.isBlank()) {
            Toast.makeText(
                requireContext(),
                "Missing room or user information",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        viewModel.connectToRoom(
            room = groupSlug,
            email = email
        )
    }

    private fun setupSendButton() {
        binding.btnSend.setOnClickListener {

            val message = binding.etMessage.text
                ?.toString()
                ?.trim()
                .orEmpty()

            if (message.isBlank()) {
                return@setOnClickListener
            }

            if (viewModel.uiState.value.connectionState !=
                ChatConnectionState.JOINED
            ) {
                Toast.makeText(
                    requireContext(),
                    "Please wait until connected",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            viewModel.sendMessage(message)

            binding.etMessage.text?.clear()
        }
    }

    private fun setupEmojiButton() {
        binding.btnEmojis.setOnClickListener {
            showEmojiPicker()
        }
    }

    private fun setupAttachmentButton() {
        binding.btnAttachment.setOnClickListener {
            attachmentPicker.launch("*/*")
        }
    }

    private fun handleSelectedAttachment(uri: Uri) {
        val cursor = requireContext().contentResolver.query(
            uri,
            null,
            null,
            null,
            null
        )

        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex =
                    it.getColumnIndex(OpenableColumns.DISPLAY_NAME)

                val sizeIndex =
                    it.getColumnIndex(OpenableColumns.SIZE)

                val fileName =
                    if (nameIndex >= 0) it.getString(nameIndex)
                    else "Unknown file"

                val fileSize =
                    if (sizeIndex >= 0 && !it.isNull(sizeIndex)) {
                        Formatter.formatFileSize(requireContext(), it.getLong(sizeIndex))
                    } else {
                        "Unknown size"
                    }

                val message = "📎 $fileName • $fileSize"

                // Use your existing ViewModel send method.
                viewModel.sendMessage(message)
            }
        }
    }

    private fun showEmojiPicker() {
        val emojis = arrayOf(
            "😀", "😂", "🥹", "😍", "🥰",
            "😎", "😭", "😊", "😘", "🤔",
            "❤️", "🔥", "✨", "👍", "👏",
            "🥳", "🙌", "💯", "🙏", "👀",
            "😴", "🤝", "💀", "🤣", "😇"
        )

        AlertDialog.Builder(requireContext())
            .setTitle("Choose an emoji")
            .setItems(emojis) { _, position ->

                val emoji = emojis[position]
                val editText = binding.etMessage

                val start = editText.selectionStart
                    .coerceAtLeast(0)

                val end = editText.selectionEnd
                    .coerceAtLeast(0)

                editText.text?.replace(
                    minOf(start, end),
                    maxOf(start, end),
                    emoji
                )
            }
            .show()
    }

    private fun observeChatState() {
        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                viewModel.uiState.collect { state ->

                    // Connection status
                    binding.tvConnectionStatus.text =
                        when (state.connectionState) {

                            ChatConnectionState.CONNECTED ->
                                "Connected"

                            ChatConnectionState.JOINED ->
                                "Connected to room"

                            ChatConnectionState.CONNECTING ->
                                "Connecting..."

                            ChatConnectionState.RECONNECTING ->
                                "Reconnecting..."

                            ChatConnectionState.LEAVING ->
                                "Leaving..."

                            ChatConnectionState.DISCONNECTED ->
                                "Disconnected"
                        }

                    // Messages
                    chatAdapter.submitMessages(state.messages)

                    if (state.messages.isNotEmpty()) {
                        binding.rvMessages.scrollToPosition(
                            state.messages.lastIndex
                        )
                    }

                    // Online members
                    binding.tvOnlineMembers.text =
                        "● ${state.onlineMembers.size} people online"

                    // Typing status
                    if (state.typingUsers.isNotEmpty()) {
                        binding.tvTyping.visibility = View.VISIBLE
                        binding.tvTyping.text = "Someone is typing..."
                    } else {
                        binding.tvTyping.visibility = View.GONE
                    }

                    // Error
                    state.error?.let { error ->

                        Toast.makeText(
                            requireContext(),
                            error,
                            Toast.LENGTH_SHORT
                        ).show()

                        viewModel.clearError()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        _binding = null
    }
}

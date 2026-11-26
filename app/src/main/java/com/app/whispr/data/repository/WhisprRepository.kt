package com.app.whispr.data.repository

import com.app.whispr.api.ChatApi
import com.app.whispr.data.remote.dto.GroupDetailResponseDto
import com.app.whispr.data.remote.dto.GroupMessagesDto
import com.app.whispr.data.remote.dto.GroupRequest
import com.app.whispr.data.remote.dto.GroupResponseDto
import com.app.whispr.data.remote.websocket.ChatConnectionState
import com.app.whispr.data.remote.websocket.ChatEvent
import com.app.whispr.data.remote.websocket.ChatWebSocketClient
import com.app.whispr.utils.resource.Resource
import com.app.whispr.utils.resource.ResponseHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WhisprRepository @Inject constructor(
    private val api: ChatApi,
    private val webSocketClient: ChatWebSocketClient,
    private val responseHandler: ResponseHandler
) {



    fun getGroups(): Flow<Resource<GroupResponseDto>> = flow {
        emit(Resource.loading())

        try {
            val response = responseHandler.handleResponse(
                api.getGroups()
            )
            emit(response)

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            emit(responseHandler.handleException(e))
        }
    }

    fun getGroupMessages(
        slug: String
    ): Flow<Resource<GroupMessagesDto>> = flow {
        emit(Resource.loading())

        try {
            val response = responseHandler.handleResponse(
                api.getGroupMessages(slug)
            )
            emit(response)

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            emit(responseHandler.handleException(e))
        }
    }

    fun getGroupDetails(
        slug: String
    ): Flow<Resource<GroupDetailResponseDto>> = flow {
        emit(Resource.loading())

        try {
            val response = responseHandler.handleResponse(
                api.getGroupDetails(slug)
            )
            emit(response)

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            emit(responseHandler.handleException(e))
        }
    }

    fun createGroup(
        name: String,
        slug: String,
        description: String? = "",
        email: String
    ): Flow<Resource<GroupResponseDto>> = flow {
        emit(Resource.loading())

        try {
            val response = responseHandler.handleResponse(
                api.createGroups(
                    groupRequest = GroupRequest(
                        name = name,
                        slug = slug,
                        description = description,
                        email = email
                    )
                )
            )
            emit(response)

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            emit(responseHandler.handleException(e))
        }
    }

    val connectionState: StateFlow<ChatConnectionState>
        get() = webSocketClient.connectionState

    val socketEvents: SharedFlow<ChatEvent>
        get() = webSocketClient.events

    fun connectToRoom(
        room: String,
        email: String
    ) {
        webSocketClient.connect(
            room = room,
            email = email
        )
    }


    fun sendMessage(content: String): String? {
        return webSocketClient.sendMessage(content)
    }

    fun sendAttachment(attachmentId: String, caption: String = ""): String? {
        return webSocketClient.sendAttachment(attachmentId, caption)
    }

    fun sendTyping(isTyping: Boolean) {
        webSocketClient.sendTyping(isTyping)
    }

    fun loadOlderMessages(
        beforeId: Long,
        limit: Int = 50
    ) {
        webSocketClient.loadHistory(
            beforeId = beforeId,
            limit = limit
        )
    }

    fun leaveRoom() {
        webSocketClient.leaveRoom()
    }

    fun disconnectWebSocket() {
        webSocketClient.disconnect()
    }
}
package com.security.chat.multiplatform.features.call.domain.entity

public value class CallPresence(
    val connectionId: Long?,
    val isFocused: Boolean,
    val participants: List<CallParticipant>,
    val isCallInProgress: Boolean,
)

public value class CallRoomConnection(
    val connection: CallPeerConnection,
    val isInitiator: Boolean,
)

public value class CallRoomSnapshot(
    val callId: String?,
    val participantSessionId: String?,
    val connections: List<CallRoomConnection>,
    val iceServers: List<CallIceServer>,
    val participantUserIds: Set<String>,
)

public sealed interface CallRoomEvent {
    public value class Snapshot(val snapshot: CallRoomSnapshot) : CallRoomEvent
    public value class Joined(val requestId: String, val snapshot: CallRoomSnapshot) : CallRoomEvent
    public value class Signal(val callId: String, val signal: CallSignal) : CallRoomEvent
    public value class SignalRejected(val connection: CallPeerConnection, val code: String) :
        CallRoomEvent

    public value class Revoked(val reason: String) : CallRoomEvent
    public value class Error(val code: String, val message: String) : CallRoomEvent
}

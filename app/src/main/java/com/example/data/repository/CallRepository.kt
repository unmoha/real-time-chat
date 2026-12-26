package com.example.data.repository

import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.sanitizeFirestoreId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CallRepository(
    private val db: FirebaseFirestore,
    private val currentUserId: String,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun observeCallHistory(): Flow<List<CallRecord>> =
        db.collection("calls")
            .whereArrayContains("participantUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallRecord::class.java, est)
                    .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }

    fun observeCall(callId: String): Flow<CallRecord?> =
        db.collection("calls").document(callId)
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(CallRecord::class.java, est) else null }

    suspend fun initiateCall(
        callerName: String,
        calleeUid: String,
        calleeName: String,
        conversationId: String?,
        callType: CallType,
        extraParticipants: List<String> = emptyList(),
    ): Result<String> {
        val callId = sanitizeFirestoreId("call_${UUID.randomUUID().toString().replace("-", "").take(14)}")
        val roomName = sanitizeFirestoreId("room_${callId}")
        val participants = (listOf(currentUserId, calleeUid) + extraParticipants).distinct().take(16)
        return try {
            val payload = mapOf(
                "callerUid" to currentUserId,
                "callerName" to callerName.take(80).ifBlank { "Caller" },
                "calleeUid" to calleeUid.take(128).ifBlank { currentUserId },
                "calleeName" to calleeName.take(80).ifBlank { "Participant" },
                "conversationId" to conversationId?.take(128)?.ifBlank { null },
                "callType" to callType.name,
                "roomName" to roomName,
                "status" to CallStatus.RINGING.name,
                "participantUids" to participants,
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("calls").document(callId).set(payload).await()
            Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        status: CallStatus,
        durationSeconds: Long = 0L,
    ): Result<Unit> = try {
        val isTerminal = status in setOf(CallStatus.ENDED, CallStatus.REJECTED, CallStatus.MISSED, CallStatus.FAILED)
        val payload = buildMap<String, Any> {
            put("status", status.name)
            put("durationSeconds", durationSeconds.coerceIn(0L, 86400L))
            put("updatedAt", FieldValue.serverTimestamp())
            if (isTerminal) {
                put("endedAt", FieldValue.serverTimestamp())
            }
        }
        db.collection("calls").document(callId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }
}

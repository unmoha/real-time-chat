package com.example.data.repository

import com.example.data.model.ContactEntry
import com.example.data.model.OnlineState
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore,
    private val currentUserId: String,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<Unit> {
        val uid = firebaseUser.uid
        if (uid != currentUserId || uid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user mismatch"))
        }
        return try {
            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("profiles").document(uid)
            val userSnap = userRef.get().await()
            val baseName = firebaseUser.displayName?.take(80)?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")?.take(80)?.takeIf { it.isNotBlank() }
                ?: "Connectly User"
            val defaultUsername = (firebaseUser.email?.substringBefore("@") ?: "user_${uid.take(6)}")
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "_")
                .take(30)
                .let { if (it.length < 3) "user_${uid.take(5)}" else it }
            val photoUrl = firebaseUser.photoUrl?.toString()?.take(500).orEmpty()

            if (!userSnap.exists()) {
                val userPayload = mapOf(
                    "uid" to uid,
                    "email" to (firebaseUser.email?.take(160)),
                    "displayName" to baseName,
                    "username" to defaultUsername,
                    "bio" to "",
                    "avatarUrl" to photoUrl,
                    "showLastSeen" to true,
                    "showPhone" to false,
                    "showReadReceipts" to true,
                    "discoverable" to true,
                    "blockedUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(userPayload).await()
            }

            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val profilePayload = mapOf(
                    "uid" to uid,
                    "displayName" to baseName,
                    "username" to defaultUsername,
                    "bio" to "",
                    "avatarUrl" to photoUrl,
                    "onlineState" to OnlineState.ONLINE.name,
                    "showLastSeen" to true,
                    "discoverable" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                profileRef.set(profilePayload).await()
            } else {
                profileRef.update(
                    mapOf(
                        "onlineState" to OnlineState.ONLINE.name,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observePrivateUser(): Flow<PrivateUser?> =
        db.collection("users").document(currentUserId)
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(PrivateUser::class.java, est) else null }

    fun observeDiscoverableProfiles(): Flow<List<PublicProfile>> =
        db.collection("profiles")
            .whereEqualTo("discoverable", true)
            .limit(30)
            .snapshots()
            .map { snap ->
                snap.toObjects(PublicProfile::class.java, est)
                    .filter { it.uid.isNotBlank() && it.uid != currentUserId }
            }

    fun observeContacts(): Flow<List<ContactEntry>> =
        db.collection("users").document(currentUserId).collection("contacts")
            .snapshots()
            .map { snap -> snap.toObjects(ContactEntry::class.java, est) }

    fun observeBillingEntitlement(): Flow<com.example.data.model.BillingEntitlement> =
        db.collection("users").document(currentUserId)
            .collection("billing").document("entitlement")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(com.example.data.model.BillingEntitlement::class.java, est)
                        ?: com.example.data.model.BillingEntitlement()
                } else {
                    com.example.data.model.BillingEntitlement()
                }
            }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        phone: String,
    ): Result<Unit> = try {
        val cleanName = displayName.trim().take(80)
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "_").take(40)
        require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
        require(cleanUsername.length >= 2) { "Username must be at least 2 characters" }

        val batch = db.batch()
        val userRef = db.collection("users").document(currentUserId)
        val profileRef = db.collection("profiles").document(currentUserId)
        batch.update(
            userRef,
            mapOf(
                "displayName" to cleanName,
                "username" to cleanUsername,
                "bio" to bio.trim().take(300),
                "phone" to phone.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            profileRef,
            mapOf(
                "displayName" to cleanName,
                "username" to cleanUsername,
                "bio" to bio.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$currentUserId")
        Result.failure(e)
    }

    suspend fun updatePrivacy(
        showLastSeen: Boolean,
        showPhone: Boolean,
        showReadReceipts: Boolean,
        discoverable: Boolean,
    ): Result<Unit> = try {
        val batch = db.batch()
        batch.update(
            db.collection("users").document(currentUserId),
            mapOf(
                "showLastSeen" to showLastSeen,
                "showPhone" to showPhone,
                "showReadReceipts" to showReadReceipts,
                "discoverable" to discoverable,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            db.collection("profiles").document(currentUserId),
            mapOf(
                "showLastSeen" to showLastSeen,
                "discoverable" to discoverable,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$currentUserId")
        Result.failure(e)
    }

    suspend fun setOnlineState(state: OnlineState): Result<Unit> = try {
        db.collection("profiles").document(currentUserId).update(
            mapOf(
                "onlineState" to state.name,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "profiles/$currentUserId")
        Result.failure(e)
    }

    suspend fun toggleBlockUser(targetUid: String, currentlyBlocked: Boolean): Result<Unit> = try {
        val op = if (currentlyBlocked) FieldValue.arrayRemove(targetUid) else FieldValue.arrayUnion(targetUid)
        db.collection("users").document(currentUserId).update(
            mapOf(
                "blockedUids" to op,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$currentUserId")
        Result.failure(e)
    }

    suspend fun saveContact(profile: PublicProfile): Result<Unit> = try {
        require(profile.uid.isNotBlank() && profile.uid != currentUserId) { "Invalid contact" }
        val ref = db.collection("users").document(currentUserId)
            .collection("contacts").document(profile.uid)
        val payload = mapOf(
            "contactUid" to profile.uid,
            "displayName" to profile.displayName.take(80).ifBlank { "User" },
            "username" to profile.username.take(40).ifBlank { "user" },
            "nickname" to "",
            "avatarUrl" to profile.avatarUrl.take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        ref.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$currentUserId/contacts/${profile.uid}")
        Result.failure(e)
    }

    suspend fun removeContact(contactUid: String): Result<Unit> = try {
        db.collection("users").document(currentUserId)
            .collection("contacts").document(contactUid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$currentUserId/contacts/$contactUid")
        Result.failure(e)
    }
}

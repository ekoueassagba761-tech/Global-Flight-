package com.example.data.repository

import com.example.data.model.AirspaceHub
import com.example.data.model.AuthValidationRules
import com.example.data.model.AviationRole
import com.example.data.model.ProfileBounds
import com.example.data.model.SpotterLogDraft
import com.example.data.model.SpotterLogEntry
import com.example.data.model.SpotterLogPage
import com.example.data.model.UnitSystem
import com.example.data.model.UserProfile
import com.example.data.model.UserProfileDraft
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class UserProfileRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireVerifiedUserId(): String {
        val user = auth.currentUser ?: throw SecurityException("User must be signed in")
        if (!com.example.data.model.isAccountVerified(user)) {
            throw SecurityException("Account verification required before accessing profile data")
        }
        return user.uid
    }

    fun observeProfile(uid: String): Flow<UserProfile?> =
        firestore.collection(COLLECTION_USERS)
            .document(uid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }

    private fun buildSpotterLogsQuery(
        uid: String,
        airportFilter: String?
    ): Query {
        val base = firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_SPOTTER_LOGS)
        val cleanAirport = airportFilter?.trim()?.uppercase()?.take(ProfileBounds.MAX_HOME_AIRPORT)
            ?.takeIf { it.isNotEmpty() }
        val filtered = if (cleanAirport != null) {
            base.whereEqualTo("airportIcao", cleanAirport)
        } else {
            base
        }
        return filtered.orderBy("createdAt", Query.Direction.DESCENDING)
    }

    fun observeSpotterLogsPage(
        uid: String,
        airportFilter: String? = null,
        pageSize: Long = SPOTTER_LOG_PAGE_SIZE
    ): Flow<SpotterLogPage> {
        val safePageSize = pageSize.coerceIn(1L, MAX_PAGE_SIZE)
        return buildSpotterLogsQuery(uid, airportFilter)
            .limit(safePageSize + 1L)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { querySnapshot ->
                val docs = querySnapshot.documents
                val hasMore = docs.size > safePageSize
                val pageDocs = if (hasMore) docs.take(safePageSize.toInt()) else docs
                SpotterLogPage(
                    entries = pageDocs.mapNotNull { doc ->
                        doc.toObject(
                            SpotterLogEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    },
                    lastVisibleSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            }
    }

    suspend fun loadMoreSpotterLogs(
        uid: String,
        airportFilter: String? = null,
        startAfterSnapshot: DocumentSnapshot,
        pageSize: Long = SPOTTER_LOG_PAGE_SIZE
    ): Result<SpotterLogPage> {
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_SPOTTER_LOGS"
        val safePageSize = pageSize.coerceIn(1L, MAX_PAGE_SIZE)
        return try {
            val verifiedUid = requireVerifiedUserId()
            if (verifiedUid != uid) {
                return Result.failure(SecurityException("Authenticated user mismatch"))
            }
            val querySnapshot = buildSpotterLogsQuery(uid, airportFilter)
                .startAfter(startAfterSnapshot)
                .limit(safePageSize + 1L)
                .get()
                .await()
            val docs = querySnapshot.documents
            val hasMore = docs.size > safePageSize
            val pageDocs = if (hasMore) docs.take(safePageSize.toInt()) else docs
            Result.success(
                SpotterLogPage(
                    entries = pageDocs.mapNotNull { doc ->
                        doc.toObject(
                            SpotterLogEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    },
                    lastVisibleSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultProfileIfMissing(user: FirebaseUser): Result<Unit> {
        val path = "$COLLECTION_USERS/${user.uid}"
        return try {
            val uid = requireVerifiedUserId()
            if (uid != user.uid) {
                return Result.failure(SecurityException("Authenticated user mismatch"))
            }
            val docRef = firestore.collection(COLLECTION_USERS).document(uid)
            // Check local persistence cache first to avoid unnecessary server read on every screen open
            val cached = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
            if (cached?.exists() == true) {
                return Result.success(Unit)
            }
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val defaultName = user.displayName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(ProfileBounds.MAX_DISPLAY_NAME)
                    ?: "Global Aviator"
                val suffix = uid.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "001" }
                val draft = UserProfileDraft(
                    displayName = defaultName,
                    callsign = "GF-$suffix",
                    role = AviationRole.SPOTTER,
                    homeAirport = "",
                    preferredHubId = AirspaceHub.GLOBAL.id,
                    bio = "",
                    preferredUnitSystem = UnitSystem.AVIATION
                ).normalized()
                docRef.set(draft.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        rawDraft: UserProfileDraft,
        hasExistingProfile: Boolean? = null
    ): Result<Unit> {
        val uid = try {
            requireVerifiedUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "$COLLECTION_USERS/$uid"
        val draft = rawDraft.normalized()

        if (draft.displayName.length !in ProfileBounds.MIN_DISPLAY_NAME..ProfileBounds.MAX_DISPLAY_NAME) {
            return Result.failure(
                IllegalArgumentException("Display name must be 1 to ${ProfileBounds.MAX_DISPLAY_NAME} characters.")
            )
        }
        if (draft.callsign.length !in ProfileBounds.MIN_CALLSIGN..ProfileBounds.MAX_CALLSIGN) {
            return Result.failure(
                IllegalArgumentException("Callsign must be ${ProfileBounds.MIN_CALLSIGN} to ${ProfileBounds.MAX_CALLSIGN} characters.")
            )
        }

        return try {
            val docRef = firestore.collection(COLLECTION_USERS).document(uid)
            val exists = hasExistingProfile
                ?: (runCatching { docRef.get(Source.CACHE).await().exists() }.getOrNull() == true ||
                    docRef.get().await().exists())
            if (exists) {
                docRef.update(draft.toUpdateMap()).await()
            } else {
                docRef.set(draft.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addSpotterLog(rawDraft: SpotterLogDraft): Result<Unit> {
        val uid = try {
            requireVerifiedUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val draft = rawDraft.normalized()
        if (draft.callsign.length !in ProfileBounds.MIN_LOG_CALLSIGN..ProfileBounds.MAX_LOG_CALLSIGN) {
            return Result.failure(
                IllegalArgumentException("Flight callsign must be 1 to ${ProfileBounds.MAX_LOG_CALLSIGN} characters.")
            )
        }
        val entryId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_SPOTTER_LOGS/$entryId"
        return try {
            val userRef = firestore.collection(COLLECTION_USERS).document(uid)
            val logRef = userRef.collection(SUBCOLLECTION_SPOTTER_LOGS).document(entryId)
            val batch = firestore.batch()
            batch.set(logRef, draft.toCreateMap(uid))
            batch.update(
                userRef,
                mapOf(
                    "spotterLogCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpotterLog(
        entryId: String,
        currentKnownLogCount: Int? = null
    ): Result<Unit> {
        val uid = try {
            requireVerifiedUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (entryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid spotter log ID"))
        }
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_SPOTTER_LOGS/$entryId"
        return try {
            val userRef = firestore.collection(COLLECTION_USERS).document(uid)
            val logRef = userRef.collection(SUBCOLLECTION_SPOTTER_LOGS).document(entryId)
            val knownCount = currentKnownLogCount ?: runCatching {
                userRef.get(Source.CACHE).await().getLong("spotterLogCount")?.toInt()
            }.getOrNull() ?: 0

            val batch = firestore.batch()
            batch.delete(logRef)
            if (knownCount > 0) {
                batch.update(
                    userRef,
                    mapOf(
                        "spotterLogCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSpotterLogsBatch(
        entryIds: List<String>,
        currentKnownLogCount: Int? = null
    ): Result<Unit> {
        val uid = try {
            requireVerifiedUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanIds = entryIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_SPOTTER_LOGS"
        return try {
            val userRef = firestore.collection(COLLECTION_USERS).document(uid)
            val knownCount = currentKnownLogCount ?: runCatching {
                userRef.get(Source.CACHE).await().getLong("spotterLogCount")?.toInt()
            }.getOrNull() ?: 0

            var remainingDecrement = knownCount.coerceAtLeast(0)
            cleanIds.chunked(MAX_BATCH_LOG_DELETES).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { entryId ->
                    batch.delete(userRef.collection(SUBCOLLECTION_SPOTTER_LOGS).document(entryId))
                }
                val chunkDecrement = minOf(chunk.size, remainingDecrement)
                if (chunkDecrement > 0) {
                    batch.update(
                        userRef,
                        mapOf(
                            "spotterLogCount" to FieldValue.increment(-chunkDecrement.toLong()),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    remainingDecrement -= chunkDecrement
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnUserData(username: String?): Result<Unit> {
        val uid = try {
            requireVerifiedUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "$COLLECTION_USERS/$uid"
        return try {
            val batch = firestore.batch()
            batch.delete(firestore.collection(COLLECTION_USERS).document(uid))
            val cleanUsername = username?.let(AuthValidationRules::normalizeUsername).orEmpty()
            if (AuthValidationRules.isValidUsername(cleanUsername)) {
                batch.delete(firestore.collection(COLLECTION_USERNAMES).document(cleanUsername))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_USERNAMES = "usernames"
        private const val SUBCOLLECTION_SPOTTER_LOGS = "spotter_logs"
        const val SPOTTER_LOG_PAGE_SIZE = 15L
        private const val MAX_PAGE_SIZE = 50L
        private const val MAX_BATCH_LOG_DELETES = 450
    }
}

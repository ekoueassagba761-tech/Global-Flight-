package com.example.data.repository

import com.example.data.model.AppConfig
import com.example.data.model.OWNER_ADMIN_EMAIL
import com.example.data.model.ProBillingCycle
import com.example.data.model.ProEntitlement
import com.example.data.model.ProEntitlementPage
import com.example.data.model.isVerifiedOwner
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AppConfigRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeAppConfig(): Flow<AppConfig> {
        if (!com.example.data.model.isAccountVerified(auth.currentUser)) {
            return flowOf(AppConfig())
        }
        return firestore.collection(COLLECTION_APP_CONFIG)
            .document(DOC_GLOBAL)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                if (!snapshot.exists()) {
                    AppConfig()
                } else {
                    snapshot.toObject(
                        AppConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: AppConfig()
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(AppConfig())
            }
    }

    fun observeUserProEntitlement(uid: String?): Flow<ProEntitlement?> {
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isEmpty() || !ProEntitlement.isValidTargetUid(cleanUid)) {
            return flowOf(null)
        }
        return firestore.collection(COLLECTION_PRO_ENTITLEMENTS)
            .document(cleanUid)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        ProEntitlement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(null)
            }
    }

    private fun buildOwnerEntitlementsQuery(activeOnly: Boolean): Query {
        val base = firestore.collection(COLLECTION_PRO_ENTITLEMENTS)
        val filtered = if (activeOnly) {
            base.whereEqualTo("entitlementActive", true)
        } else {
            base
        }
        return filtered.orderBy("updatedAt", Query.Direction.DESCENDING)
    }

    fun observeProEntitlementsForOwner(
        activeOnly: Boolean = false,
        pageSize: Long = PRO_ENTITLEMENTS_PAGE_SIZE
    ): Flow<ProEntitlementPage> {
        if (!isVerifiedOwner(auth.currentUser)) {
            return flowOf(ProEntitlementPage())
        }
        val safePageSize = pageSize.coerceIn(1L, MAX_ENTITLEMENTS_PAGE_SIZE)
        return buildOwnerEntitlementsQuery(activeOnly)
            .limit(safePageSize + 1L)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val docs = snapshot.documents
                val hasMore = docs.size > safePageSize
                val pageDocs = if (hasMore) docs.take(safePageSize.toInt()) else docs
                ProEntitlementPage(
                    entries = pageDocs.mapNotNull { doc ->
                        doc.toObject(
                            ProEntitlement::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    },
                    lastVisibleSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(ProEntitlementPage())
            }
    }

    suspend fun loadMoreProEntitlementsForOwner(
        activeOnly: Boolean,
        startAfterSnapshot: DocumentSnapshot,
        pageSize: Long = PRO_ENTITLEMENTS_PAGE_SIZE
    ): Result<ProEntitlementPage> {
        val currentUser = auth.currentUser
        if (!isVerifiedOwner(currentUser)) {
            return Result.failure(
                SecurityException("Only verified owner ($OWNER_ADMIN_EMAIL) can list Pro entitlements.")
            )
        }
        val safePageSize = pageSize.coerceIn(1L, MAX_ENTITLEMENTS_PAGE_SIZE)
        return try {
            val snapshot = buildOwnerEntitlementsQuery(activeOnly)
                .startAfter(startAfterSnapshot)
                .limit(safePageSize + 1L)
                .get()
                .await()
            val docs = snapshot.documents
            val hasMore = docs.size > safePageSize
            val pageDocs = if (hasMore) docs.take(safePageSize.toInt()) else docs
            Result.success(
                ProEntitlementPage(
                    entries = pageDocs.mapNotNull { doc ->
                        doc.toObject(
                            ProEntitlement::class.java,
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
            handleFirestoreError(e, OperationType.LIST, COLLECTION_PRO_ENTITLEMENTS)
            Result.failure(e)
        }
    }

    suspend fun publishConfig(draft: AppConfig): Result<Unit> {
        val currentUser = auth.currentUser
        if (!isVerifiedOwner(currentUser)) {
            return Result.failure(
                SecurityException("Only verified owner ($OWNER_ADMIN_EMAIL) can modify app configuration.")
            )
        }
        val uid = currentUser!!.uid
        val validatedSponsorUrl = AppConfig.validateOptionalHttpsUrl(draft.sponsorUrl)
            ?: return Result.failure(
                IllegalArgumentException("Sponsor URL must be empty or a valid https:// URL (max 300 chars).")
            )
        val validatedCheckoutUrl = AppConfig.validateOptionalHttpsUrl(draft.proCheckoutUrl)
            ?: return Result.failure(
                IllegalArgumentException("Pro checkout URL must be empty or a valid https:// URL (max 300 chars).")
            )

        val clean = draft.copy(
            sponsorUrl = validatedSponsorUrl,
            proCheckoutUrl = validatedCheckoutUrl
        ).normalized()
        val path = "$COLLECTION_APP_CONFIG/$DOC_GLOBAL"
        return try {
            firestore.collection(COLLECTION_APP_CONFIG)
                .document(DOC_GLOBAL)
                .set(clean.toWriteMap(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setProEntitlement(
        targetUserId: String,
        cycle: ProBillingCycle,
        active: Boolean
    ): Result<Unit> {
        val currentUser = auth.currentUser
        if (!isVerifiedOwner(currentUser)) {
            return Result.failure(
                SecurityException("Only verified owner ($OWNER_ADMIN_EMAIL) can manage Pro entitlements.")
            )
        }
        val cleanTarget = targetUserId.trim()
        if (!ProEntitlement.isValidTargetUid(cleanTarget)) {
            return Result.failure(
                IllegalArgumentException("Target user UID must be 1–128 alphanumeric, underscore, dot, or hyphen characters.")
            )
        }
        val path = "$COLLECTION_PRO_ENTITLEMENTS/$cleanTarget"
        return try {
            firestore.collection(COLLECTION_PRO_ENTITLEMENTS)
                .document(cleanTarget)
                .set(
                    ProEntitlement.toWriteMap(
                        targetUserId = cleanTarget,
                        cycle = cycle,
                        active = active,
                        ownerUid = currentUser!!.uid
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProEntitlement(targetUserId: String): Result<Unit> {
        val currentUser = auth.currentUser
        if (!isVerifiedOwner(currentUser)) {
            return Result.failure(
                SecurityException("Only verified owner ($OWNER_ADMIN_EMAIL) can revoke Pro entitlements.")
            )
        }
        val cleanTarget = targetUserId.trim()
        if (!ProEntitlement.isValidTargetUid(cleanTarget)) {
            return Result.failure(
                IllegalArgumentException("Invalid target user UID.")
            )
        }
        val path = "$COLLECTION_PRO_ENTITLEMENTS/$cleanTarget"
        return try {
            firestore.collection(COLLECTION_PRO_ENTITLEMENTS)
                .document(cleanTarget)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_APP_CONFIG = "app_config"
        private const val DOC_GLOBAL = "global"
        private const val COLLECTION_PRO_ENTITLEMENTS = "pro_entitlements"
        const val PRO_ENTITLEMENTS_PAGE_SIZE = 20L
        private const val MAX_ENTITLEMENTS_PAGE_SIZE = 50L
    }
}

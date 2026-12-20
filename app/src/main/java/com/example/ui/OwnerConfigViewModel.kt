package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppConfig
import com.example.data.model.AppConfigBounds
import com.example.data.model.EffectiveAccessPolicy
import com.example.data.model.OwnerPreviewMode
import com.example.data.model.ProBillingCycle
import com.example.data.model.ProEntitlement
import com.example.data.model.isVerifiedOwner
import com.example.data.remote.NetworkConnectivityObserver
import com.example.data.repository.AppConfigRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OwnerEditorUiState(
    val draft: AppConfig = AppConfig(),
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isUpdatingMember: Boolean = false,
    val memberStatusMessage: String? = null,
    val memberErrorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerConfigViewModel(
    appContext: Context,
    private val databaseId: String,
    injectedRepository: AppConfigRepository? = null
) : ViewModel() {

    private val currentUserFlow = MutableStateFlow<FirebaseUser?>(null)
    private val previewModeFlow = MutableStateFlow(OwnerPreviewMode.OWNER_FULL)

    private val _activeProOnly = MutableStateFlow(false)
    val activeProOnly: StateFlow<Boolean> = _activeProOnly.asStateFlow()

    private val _extraEntitlements = MutableStateFlow<List<ProEntitlement>>(emptyList())
    private val _extraEntitlementsCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _extraEntitlementsHasMore = MutableStateFlow<Boolean?>(null)
    private val _firstPageEntitlementsCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _firstPageEntitlementsHasMore = MutableStateFlow(false)
    private val _isLoadingMoreEntitlements = MutableStateFlow(false)
    val isLoadingMoreEntitlements: StateFlow<Boolean> = _isLoadingMoreEntitlements.asStateFlow()

    private val repositoryFlow: Flow<AppConfigRepository> = flow {
        val repo = injectedRepository ?: withContext(Dispatchers.IO) {
            AppConfigRepository(FirebaseFirestore.getInstance(databaseId))
        }
        emit(repo)
    }.shareIn(
        scope = viewModelScope,
        started = SharingStarted.Lazily,
        replay = 1
    )

    val isOnline: StateFlow<Boolean> = NetworkConnectivityObserver
        .observeIsOnline(appContext.applicationContext)
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val liveConfig: StateFlow<AppConfig> = currentUserFlow
        .map { user -> com.example.data.model.isAccountVerified(user) }
        .distinctUntilChanged()
        .flatMapLatest { verified ->
            if (!verified) {
                flowOf(AppConfig())
            } else {
                repositoryFlow.flatMapLatest { repository -> repository.observeAppConfig() }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppConfig()
        )

    private val userEntitlement: StateFlow<ProEntitlement?> = currentUserFlow
        .map { user -> if (isVerifiedOwner(user)) null else user?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) {
                flowOf(null)
            } else {
                repositoryFlow.flatMapLatest { repository ->
                    repository.observeUserProEntitlement(uid)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val ownerProEntitlements: StateFlow<List<ProEntitlement>> = combine(
        currentUserFlow
            .map { user -> if (isVerifiedOwner(user)) user?.uid else null }
            .distinctUntilChanged(),
        _activeProOnly
    ) { ownerUid, activeOnly ->
        ownerUid to activeOnly
    }.flatMapLatest { (ownerUid, activeOnly) ->
        _extraEntitlements.value = emptyList()
        _extraEntitlementsCursor.value = null
        _extraEntitlementsHasMore.value = null
        _firstPageEntitlementsCursor.value = null
        _firstPageEntitlementsHasMore.value = false
        if (ownerUid == null) {
            flowOf(emptyList())
        } else {
            repositoryFlow.flatMapLatest { repository ->
                repository.observeProEntitlementsForOwner(activeOnly = activeOnly)
            }.map { page ->
                _firstPageEntitlementsCursor.value = page.lastVisibleSnapshot
                _firstPageEntitlementsHasMore.value = page.hasMore
                page.entries
            }
        }
    }.combine(_extraEntitlements) { firstPage, extra ->
        (firstPage + extra).distinctBy { it.userId.ifBlank { it.id } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hasMoreEntitlements: StateFlow<Boolean> = combine(
        _firstPageEntitlementsHasMore,
        _extraEntitlementsHasMore
    ) { firstHasMore, extraHasMore ->
        extraHasMore ?: firstHasMore
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val accessPolicy: StateFlow<EffectiveAccessPolicy> = combine(
        currentUserFlow,
        previewModeFlow,
        isOnline,
        liveConfig,
        userEntitlement
    ) { user, mode, online, config, entitlement ->
        val owner = isVerifiedOwner(user)
        EffectiveAccessPolicy(
            isOwner = owner,
            previewAsUser = owner && mode == OwnerPreviewMode.FREE_USER,
            previewAsPro = owner && mode == OwnerPreviewMode.PRO_USER,
            isProUser = entitlement?.entitlementActive == true,
            isOnline = online,
            config = config,
            userEntitlement = entitlement
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EffectiveAccessPolicy()
    )

    private val _editorState = MutableStateFlow(OwnerEditorUiState())
    val editorState: StateFlow<OwnerEditorUiState> = _editorState.asStateFlow()

    init {
        viewModelScope.launch {
            liveConfig.collect { remote ->
                _editorState.update { current ->
                    if (!current.isDirty) current.copy(draft = remote) else current
                }
            }
        }
    }

    fun updateCurrentUser(user: FirebaseUser?) {
        currentUserFlow.value = user
        if (!isVerifiedOwner(user)) {
            previewModeFlow.value = OwnerPreviewMode.OWNER_FULL
        }
    }

    fun setPreviewMode(mode: OwnerPreviewMode) {
        if (isVerifiedOwner(currentUserFlow.value)) {
            previewModeFlow.value = mode
        }
    }

    fun updateDraft(transform: (AppConfig) -> AppConfig) {
        _editorState.update { state ->
            state.copy(
                draft = transform(state.draft),
                isDirty = true,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun resetDraftToLive() {
        _editorState.update {
            it.copy(
                draft = liveConfig.value,
                isDirty = false,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun publishConfig() {
        val candidate = _editorState.value.draft
        val validatedSponsorUrl = AppConfig.validateOptionalHttpsUrl(candidate.sponsorUrl)
        if (validatedSponsorUrl == null) {
            _editorState.update {
                it.copy(
                    errorMessage = "Invalid partner URL: leave blank or enter an https:// URL (max ${AppConfigBounds.MAX_URL} chars)."
                )
            }
            return
        }
        val validatedCheckoutUrl = AppConfig.validateOptionalHttpsUrl(candidate.proCheckoutUrl)
        if (validatedCheckoutUrl == null) {
            _editorState.update {
                it.copy(
                    errorMessage = "Invalid Pro checkout URL: leave blank or enter an https:// URL (max ${AppConfigBounds.MAX_URL} chars)."
                )
            }
            return
        }

        val normalized = candidate.copy(
            sponsorUrl = validatedSponsorUrl,
            proCheckoutUrl = validatedCheckoutUrl
        ).normalized()
        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true, statusMessage = null, errorMessage = null) }
            val repository = repositoryFlow.first()
            repository.publishConfig(normalized).fold(
                onSuccess = {
                    _editorState.update {
                        it.copy(
                            draft = normalized,
                            isDirty = false,
                            isSaving = false,
                            statusMessage = "published"
                        )
                    }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to publish configuration"
                        )
                    }
                }
            )
        }
    }

    fun grantOrUpdateProMember(
        targetUid: String,
        cycle: ProBillingCycle,
        active: Boolean
    ) {
        val cleanUid = targetUid.trim()
        if (!ProEntitlement.isValidTargetUid(cleanUid)) {
            _editorState.update {
                it.copy(
                    memberStatusMessage = null,
                    memberErrorMessage = "Enter a valid Firebase User UID (1–128 chars)."
                )
            }
            return
        }
        val currentUser = currentUserFlow.value
        if (isVerifiedOwner(currentUser) && cleanUid == currentUser?.uid) {
            _editorState.update {
                it.copy(
                    memberStatusMessage = null,
                    memberErrorMessage = "Owner already has full access without Premium. Enter a regular user's UID."
                )
            }
            return
        }
        viewModelScope.launch {
            _editorState.update {
                it.copy(
                    isUpdatingMember = true,
                    memberStatusMessage = null,
                    memberErrorMessage = null
                )
            }
            val repository = repositoryFlow.first()
            repository.setProEntitlement(cleanUid, cycle, active).fold(
                onSuccess = {
                    _editorState.update {
                        it.copy(
                            isUpdatingMember = false,
                            memberStatusMessage = if (active) {
                                "Pro ($cycle) activated for $cleanUid"
                            } else {
                                "Pro paused for $cleanUid"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            isUpdatingMember = false,
                            memberErrorMessage = err.localizedMessage ?: "Failed to update Pro entitlement"
                        )
                    }
                }
            )
        }
    }

    fun revokeProMember(targetUid: String) {
        val cleanUid = targetUid.trim()
        if (!ProEntitlement.isValidTargetUid(cleanUid)) return
        viewModelScope.launch {
            _editorState.update {
                it.copy(
                    isUpdatingMember = true,
                    memberStatusMessage = null,
                    memberErrorMessage = null
                )
            }
            val repository = repositoryFlow.first()
            repository.deleteProEntitlement(cleanUid).fold(
                onSuccess = {
                    _extraEntitlements.update { list ->
                        list.filterNot { (it.userId.ifBlank { it.id }) == cleanUid }
                    }
                    _editorState.update {
                        it.copy(
                            isUpdatingMember = false,
                            memberStatusMessage = "Pro access removed for $cleanUid"
                        )
                    }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            isUpdatingMember = false,
                            memberErrorMessage = err.localizedMessage ?: "Failed to revoke Pro access"
                        )
                    }
                }
            )
        }
    }

    fun setActiveProOnly(activeOnly: Boolean) {
        if (_activeProOnly.value != activeOnly) {
            _activeProOnly.value = activeOnly
        }
    }

    fun loadMoreEntitlements() {
        val cursor = _extraEntitlementsCursor.value ?: _firstPageEntitlementsCursor.value ?: return
        if (_isLoadingMoreEntitlements.value) return
        viewModelScope.launch {
            _isLoadingMoreEntitlements.value = true
            val repository = repositoryFlow.first()
            repository.loadMoreProEntitlementsForOwner(
                activeOnly = _activeProOnly.value,
                startAfterSnapshot = cursor
            ).fold(
                onSuccess = { page ->
                    _extraEntitlements.update { list ->
                        (list + page.entries).distinctBy { it.userId.ifBlank { it.id } }
                    }
                    _extraEntitlementsCursor.value = page.lastVisibleSnapshot
                    _extraEntitlementsHasMore.value = page.hasMore
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            memberErrorMessage = err.localizedMessage
                                ?: "Failed to load more Pro members"
                        )
                    }
                }
            )
            _isLoadingMoreEntitlements.value = false
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            databaseId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                OwnerConfigViewModel(
                    appContext = context.applicationContext,
                    databaseId = databaseId
                )
            }
        }
    }
}

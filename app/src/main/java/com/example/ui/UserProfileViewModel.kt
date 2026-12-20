package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AirspaceHub
import com.example.data.model.AviationRole
import com.example.data.model.ProfileBounds
import com.example.data.model.SpotterLogDraft
import com.example.data.model.SpotterLogEntry
import com.example.data.model.UnitSystem
import com.example.data.model.UserProfile
import com.example.data.model.UserProfileDraft
import com.example.data.repository.UserProfileRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ProfileDataState {
    data object Loading : ProfileDataState
    data class Success(
        val profile: UserProfile?,
        val spotterLogs: List<SpotterLogEntry>,
        val airportFilter: String? = null,
        val hasMoreLogs: Boolean = false,
        val isLoadingMoreLogs: Boolean = false,
        val isClearingLogs: Boolean = false,
        val totalLogCount: Int = spotterLogs.size
    ) : ProfileDataState

    data class Error(val message: String) : ProfileDataState
}

data class ProfileEditorUiState(
    val displayName: String = "",
    val callsign: String = "",
    val role: AviationRole = AviationRole.SPOTTER,
    val homeAirport: String = "",
    val preferredHubId: String = AirspaceHub.GLOBAL.id,
    val bio: String = "",
    val preferredUnitSystem: UnitSystem = UnitSystem.AVIATION,
    val isEditing: Boolean = false,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val showAddLogDialog: Boolean = false,
    val isSubmittingLog: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class UserProfileViewModel(
    private val uid: String,
    private val authUser: FirebaseUser,
    private val repository: UserProfileRepository
) : ViewModel() {

    private var hasSyncedInitialProfile = false
    private var latestProfile: UserProfile? = null
    private var latestLogsSnapshot: List<SpotterLogEntry> = emptyList()
    private var firstPageCursor: DocumentSnapshot? = null

    private val _airportFilter = MutableStateFlow<String?>(null)
    private val _extraLogPages = MutableStateFlow<List<SpotterLogEntry>>(emptyList())
    private val _extraPageCursor = MutableStateFlow<DocumentSnapshot?>(null)
    private val _extraHasMore = MutableStateFlow<Boolean?>(null)
    private val _isLoadingMoreLogs = MutableStateFlow(false)
    private val _isClearingLogs = MutableStateFlow(false)

    private val _editorState = MutableStateFlow(
        ProfileEditorUiState(
            displayName = authUser.displayName?.take(ProfileBounds.MAX_DISPLAY_NAME).orEmpty(),
            callsign = "GF-${uid.filter { it.isLetterOrDigit() }.take(5).uppercase().ifEmpty { "001" }}"
        )
    )
    val editorState: StateFlow<ProfileEditorUiState> = _editorState.asStateFlow()

    private val pagedLogsFlow = _airportFilter.flatMapLatest { filter ->
        _extraLogPages.value = emptyList()
        _extraPageCursor.value = null
        _extraHasMore.value = null
        firstPageCursor = null
        repository.observeSpotterLogsPage(uid, airportFilter = filter)
            .map { page ->
                firstPageCursor = page.lastVisibleSnapshot
                filter to page
            }
    }

    val dataState: StateFlow<ProfileDataState> = combine(
        repository.observeProfile(uid),
        pagedLogsFlow,
        _extraLogPages,
        _extraHasMore,
        combine(_isLoadingMoreLogs, _isClearingLogs) { loadingMore, clearing ->
            loadingMore to clearing
        }
    ) { profile, filterAndPage, extraEntries, extraHasMore, flags ->
        val (activeFilter, firstPage) = filterAndPage
        latestProfile = profile
        if (profile != null && (!_editorState.value.isEditing || !hasSyncedInitialProfile)) {
            hasSyncedInitialProfile = true
            syncEditorFromProfile(profile)
        }
        val mergedLogs = (firstPage.entries + extraEntries).distinctBy {
            it.id.ifBlank { "${it.callsign}_${it.createdAt?.seconds ?: 0L}" }
        }
        latestLogsSnapshot = mergedLogs
        val hasMore = extraHasMore ?: firstPage.hasMore
        val totalCount = maxOf(profile?.spotterLogCount ?: 0, mergedLogs.size)
        ProfileDataState.Success(
            profile = profile,
            spotterLogs = mergedLogs,
            airportFilter = activeFilter,
            hasMoreLogs = hasMore,
            isLoadingMoreLogs = flags.first,
            isClearingLogs = flags.second,
            totalLogCount = totalCount
        ) as ProfileDataState
    }.catch { error ->
        val fsException = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        when {
            fsException != null -> emit(
                ProfileDataState.Error(fsException.localizedMessage ?: "Firestore access error")
            )
            error is CancellationException -> throw error
            else -> emit(
                ProfileDataState.Error(error.localizedMessage ?: "Unable to sync user profile")
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileDataState.Loading
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfileIfMissing(authUser)
        }
    }

    private fun syncEditorFromProfile(profile: UserProfile) {
        _editorState.update { state ->
            if (state.isEditing) return@update state
            state.copy(
                displayName = profile.displayName,
                callsign = profile.callsign,
                role = profile.parsedRole,
                homeAirport = profile.homeAirport,
                preferredHubId = profile.parsedHub.id,
                bio = profile.bio,
                preferredUnitSystem = profile.parsedUnitSystem
            )
        }
    }

    fun startEditing(currentProfile: UserProfile?) {
        _editorState.update { state ->
            state.copy(
                isEditing = true,
                statusMessage = null,
                errorMessage = null,
                displayName = currentProfile?.displayName ?: state.displayName,
                callsign = currentProfile?.callsign ?: state.callsign,
                role = currentProfile?.parsedRole ?: state.role,
                homeAirport = currentProfile?.homeAirport ?: state.homeAirport,
                preferredHubId = currentProfile?.parsedHub?.id ?: state.preferredHubId,
                bio = currentProfile?.bio ?: state.bio,
                preferredUnitSystem = currentProfile?.parsedUnitSystem ?: state.preferredUnitSystem
            )
        }
    }

    fun cancelEditing(currentProfile: UserProfile?) {
        _editorState.update { state ->
            state.copy(
                isEditing = false,
                errorMessage = null,
                displayName = currentProfile?.displayName ?: state.displayName,
                callsign = currentProfile?.callsign ?: state.callsign,
                role = currentProfile?.parsedRole ?: state.role,
                homeAirport = currentProfile?.homeAirport ?: state.homeAirport,
                preferredHubId = currentProfile?.parsedHub?.id ?: state.preferredHubId,
                bio = currentProfile?.bio ?: state.bio,
                preferredUnitSystem = currentProfile?.parsedUnitSystem ?: state.preferredUnitSystem
            )
        }
    }

    fun onDisplayNameChange(value: String) {
        _editorState.update {
            it.copy(
                displayName = value.take(ProfileBounds.MAX_DISPLAY_NAME),
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun onCallsignChange(value: String) {
        val filtered = value.uppercase()
            .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .take(ProfileBounds.MAX_CALLSIGN)
        _editorState.update {
            it.copy(callsign = filtered, errorMessage = null, statusMessage = null)
        }
    }

    fun onHomeAirportChange(value: String) {
        val filtered = value.uppercase()
            .filter { it.isLetterOrDigit() }
            .take(ProfileBounds.MAX_HOME_AIRPORT)
        _editorState.update {
            it.copy(homeAirport = filtered, errorMessage = null, statusMessage = null)
        }
    }

    fun onBioChange(value: String) {
        _editorState.update {
            it.copy(
                bio = value.take(ProfileBounds.MAX_BIO),
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun onRoleChange(role: AviationRole) {
        _editorState.update { it.copy(role = role, errorMessage = null, statusMessage = null) }
    }

    fun onPreferredHubChange(hub: AirspaceHub) {
        _editorState.update { it.copy(preferredHubId = hub.id, errorMessage = null, statusMessage = null) }
    }

    fun onPreferredUnitsChange(unitSystem: UnitSystem) {
        _editorState.update {
            it.copy(preferredUnitSystem = unitSystem, errorMessage = null, statusMessage = null)
        }
    }

    fun saveProfile() {
        val snapshot = _editorState.value
        val draft = UserProfileDraft(
            displayName = snapshot.displayName,
            callsign = snapshot.callsign,
            role = snapshot.role,
            homeAirport = snapshot.homeAirport,
            preferredHubId = snapshot.preferredHubId,
            bio = snapshot.bio,
            preferredUnitSystem = snapshot.preferredUnitSystem
        ).normalized()

        if (draft.displayName.length !in ProfileBounds.MIN_DISPLAY_NAME..ProfileBounds.MAX_DISPLAY_NAME) {
            _editorState.update {
                it.copy(errorMessage = "Display name must contain 1 to ${ProfileBounds.MAX_DISPLAY_NAME} characters.")
            }
            return
        }
        if (draft.callsign.length !in ProfileBounds.MIN_CALLSIGN..ProfileBounds.MAX_CALLSIGN) {
            _editorState.update {
                it.copy(errorMessage = "Callsign must contain ${ProfileBounds.MIN_CALLSIGN} to ${ProfileBounds.MAX_CALLSIGN} characters.")
            }
            return
        }

        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            val result = repository.saveProfile(
                rawDraft = draft,
                hasExistingProfile = latestProfile != null
            )
            result.fold(
                onSuccess = {
                    _editorState.update {
                        it.copy(
                            isSaving = false,
                            isEditing = false,
                            displayName = draft.displayName,
                            callsign = draft.callsign,
                            homeAirport = draft.homeAirport,
                            preferredHubId = draft.preferredHubId,
                            bio = draft.bio,
                            statusMessage = "saved"
                        )
                    }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.localizedMessage ?: "Failed to save profile"
                        )
                    }
                }
            )
        }
    }

    fun openAddLogDialog() {
        _editorState.update { it.copy(showAddLogDialog = true, errorMessage = null) }
    }

    fun dismissAddLogDialog() {
        _editorState.update { it.copy(showAddLogDialog = false) }
    }

    fun addSpotterLog(
        callsign: String,
        aircraftType: String,
        airportIcao: String,
        notes: String
    ) {
        val draft = SpotterLogDraft(
            callsign = callsign,
            aircraftType = aircraftType,
            airportIcao = airportIcao,
            notes = notes
        ).normalized()

        if (draft.callsign.length !in ProfileBounds.MIN_LOG_CALLSIGN..ProfileBounds.MAX_LOG_CALLSIGN) {
            _editorState.update {
                it.copy(errorMessage = "Flight callsign is required (max ${ProfileBounds.MAX_LOG_CALLSIGN} chars).")
            }
            return
        }

        viewModelScope.launch {
            _editorState.update { it.copy(isSubmittingLog = true, errorMessage = null) }
            val result = repository.addSpotterLog(draft)
            result.fold(
                onSuccess = {
                    _editorState.update {
                        it.copy(
                            isSubmittingLog = false,
                            showAddLogDialog = false
                        )
                    }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(
                            isSubmittingLog = false,
                            errorMessage = err.localizedMessage ?: "Failed to save spotter log"
                        )
                    }
                }
            )
        }
    }

    fun deleteSpotterLog(entryId: String) {
        viewModelScope.launch {
            val result = repository.deleteSpotterLog(
                entryId = entryId,
                currentKnownLogCount = latestProfile?.spotterLogCount
            )
            result.fold(
                onSuccess = {
                    _extraLogPages.update { extra -> extra.filterNot { it.id == entryId } }
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to delete entry")
                    }
                }
            )
        }
    }

    fun setAirportFilter(icao: String?) {
        val clean = icao?.trim()?.uppercase()?.take(ProfileBounds.MAX_HOME_AIRPORT)?.ifEmpty { null }
        if (_airportFilter.value != clean) {
            _airportFilter.value = clean
        }
    }

    fun loadMoreLogs() {
        val cursor = _extraPageCursor.value ?: firstPageCursor ?: return
        if (_isLoadingMoreLogs.value) return
        viewModelScope.launch {
            _isLoadingMoreLogs.value = true
            repository.loadMoreSpotterLogs(
                uid = uid,
                airportFilter = _airportFilter.value,
                startAfterSnapshot = cursor
            ).fold(
                onSuccess = { page ->
                    _extraLogPages.update { current ->
                        (current + page.entries).distinctBy { it.id }
                    }
                    _extraPageCursor.value = page.lastVisibleSnapshot
                    _extraHasMore.value = page.hasMore
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to load more logs")
                    }
                }
            )
            _isLoadingMoreLogs.value = false
        }
    }

    fun clearLoadedLogs() {
        val ids = latestLogsSnapshot.map { it.id }.filter { it.isNotBlank() }
        if (ids.isEmpty() || _isClearingLogs.value) return
        viewModelScope.launch {
            _isClearingLogs.value = true
            repository.deleteSpotterLogsBatch(
                entryIds = ids,
                currentKnownLogCount = latestProfile?.spotterLogCount
            ).fold(
                onSuccess = {
                    _extraLogPages.value = emptyList()
                    _extraPageCursor.value = null
                    _extraHasMore.value = null
                },
                onFailure = { err ->
                    _editorState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Failed to clear logs")
                    }
                }
            )
            _isClearingLogs.value = false
        }
    }

    fun dismissStatus() {
        _editorState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun provideFactory(
            uid: String,
            authUser: FirebaseUser,
            repository: UserProfileRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                UserProfileViewModel(
                    uid = uid,
                    authUser = authUser,
                    repository = repository
                )
            }
        }
    }
}

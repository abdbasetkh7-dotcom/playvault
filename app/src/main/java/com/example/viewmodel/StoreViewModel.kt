package com.example.viewmodel

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkDownloadManager
import com.example.data.GameRepository
import com.example.model.ApkDownloadState
import com.example.model.Game
import com.example.model.GameCategory
import com.example.model.GameDraft
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AdminActionState {
    data object Idle : AdminActionState
    data object Saving : AdminActionState
    data class Success(val message: String) : AdminActionState
    data class Error(val message: String) : AdminActionState
}

class StoreViewModel(
    private val repository: GameRepository,
    private val downloadManager: ApkDownloadManager,
    val currentUserId: String,
    val currentUserEmail: String?,
    val isAdmin: Boolean,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<GameCategory?>(null)
    val selectedCategory: StateFlow<GameCategory?> = _selectedCategory.asStateFlow()

    private val _adminActionState = MutableStateFlow<AdminActionState>(AdminActionState.Idle)
    val adminActionState: StateFlow<AdminActionState> = _adminActionState.asStateFlow()

    val downloadStates: StateFlow<Map<String, ApkDownloadState>> = downloadManager.downloadStates

    val gamesState: StateFlow<UiState<List<Game>>> = repository.observeGames()
        .map<List<Game>, UiState<List<Game>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing games", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load games from store"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val filteredGamesState: StateFlow<UiState<List<Game>>> = combine(
        gamesState,
        _searchQuery,
        _selectedCategory
    ) { state, query, category ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val trimmed = query.trim().lowercase()
                val filtered = state.data.filter { game ->
                    val matchesCategory = category == null ||
                        game.category.equals(category.label, ignoreCase = true)
                    val matchesQuery = trimmed.isEmpty() ||
                        game.title.lowercase().contains(trimmed) ||
                        game.category.lowercase().contains(trimmed) ||
                        game.description.lowercase().contains(trimmed)
                    matchesCategory && matchesQuery
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onCategorySelected(category: GameCategory?) {
        _selectedCategory.value = category
    }

    fun startDownload(game: Game) {
        downloadManager.startDownload(game)
    }

    fun cancelDownload(gameId: String) {
        downloadManager.cancelDownload(gameId)
    }

    fun canInstallPackages(): Boolean = downloadManager.canInstallPackages()

    fun buildInstallPermissionIntent(): Intent = downloadManager.buildInstallPermissionIntent()

    fun launchApkInstaller(localUri: Uri): Result<Unit> = downloadManager.launchApkInstaller(localUri)

    fun addGame(draft: GameDraft) {
        if (!isAdmin) {
            _adminActionState.value = AdminActionState.Error("Unauthorized: Admin access required.")
            return
        }
        viewModelScope.launch {
            _adminActionState.value = AdminActionState.Saving
            repository.addGame(draft)
                .onSuccess {
                    _adminActionState.value = AdminActionState.Success("Game \"${draft.title.trim()}\" published.")
                }
                .onFailure { error ->
                    _adminActionState.value = AdminActionState.Error(
                        error.localizedMessage ?: "Failed to add game."
                    )
                }
        }
    }

    fun updateGame(gameId: String, draft: GameDraft) {
        if (!isAdmin) {
            _adminActionState.value = AdminActionState.Error("Unauthorized: Admin access required.")
            return
        }
        viewModelScope.launch {
            _adminActionState.value = AdminActionState.Saving
            repository.updateGame(gameId, draft)
                .onSuccess {
                    _adminActionState.value = AdminActionState.Success("Game \"${draft.title.trim()}\" updated.")
                }
                .onFailure { error ->
                    _adminActionState.value = AdminActionState.Error(
                        error.localizedMessage ?: "Failed to update game."
                    )
                }
        }
    }

    fun deleteGame(game: Game) {
        if (!isAdmin) {
            _adminActionState.value = AdminActionState.Error("Unauthorized: Admin access required.")
            return
        }
        viewModelScope.launch {
            _adminActionState.value = AdminActionState.Saving
            repository.deleteGame(game.id)
                .onSuccess {
                    _adminActionState.value = AdminActionState.Success("Game \"${game.title}\" deleted.")
                }
                .onFailure { error ->
                    _adminActionState.value = AdminActionState.Error(
                        error.localizedMessage ?: "Failed to delete game."
                    )
                }
        }
    }

    fun clearAdminActionState() {
        _adminActionState.value = AdminActionState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        downloadManager.release()
    }

    private companion object {
        const val TAG = "StoreViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

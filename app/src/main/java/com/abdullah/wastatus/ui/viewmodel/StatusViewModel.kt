package com.abdullah.wastatus.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abdullah.wastatus.data.datasource.AndroidStatusDataSource
import com.abdullah.wastatus.data.model.MediaType
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount
import com.abdullah.wastatus.data.preferences.PreferencesRepository
import com.abdullah.wastatus.data.repository.StatusRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatusViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = PreferencesRepository(application)
    private val dataSource = AndroidStatusDataSource(application)
    private val repository = StatusRepository(dataSource, preferencesRepository)

    val selectedAccount: StateFlow<WhatsAppAccount> = repository.selectedAccountFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WhatsAppAccount.WHATSAPP
    )

    private val _uiState = MutableStateFlow<StatusUiState>(StatusUiState.Loading)
    val uiState: StateFlow<StatusUiState> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _selectedTab = MutableStateFlow(0) // 0: Images, 1: Videos, 2: Saved
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _selectedItems = MutableStateFlow<Set<StatusModel>>(emptySet())
    val selectedItems: StateFlow<Set<StatusModel>> = _selectedItems.asStateFlow()

    private val _eventChannel = Channel<UiEvent>(Channel.BUFFERED)
    val eventFlow = _eventChannel.receiveAsFlow()

    private var cachedImageStatuses: List<StatusModel> = emptyList()
    private var cachedVideoStatuses: List<StatusModel> = emptyList()
    private var cachedSavedStatuses: List<StatusModel> = emptyList()

    init {
        viewModelScope.launch {
            combine(
                repository.selectedAccountFlow,
                repository.getTreeUriFlow(WhatsAppAccount.WHATSAPP),
                repository.getTreeUriFlow(WhatsAppAccount.BUSINESS)
            ) { account, waUri, w4bUri ->
                Triple(account, waUri, w4bUri)
            }.collect { (account, waUri, w4bUri) ->
                val currentUri = if (account == WhatsAppAccount.WHATSAPP) waUri else w4bUri
                loadStatuses(account, currentUri)
            }
        }
    }

    fun setSelectedAccount(account: WhatsAppAccount) {
        viewModelScope.launch {
            repository.setSelectedAccount(account)
            clearSelection()
        }
    }

    fun setSelectedTab(tab: Int) {
        _selectedTab.value = tab
        clearSelection()
    }

    fun onTreeUriGranted(account: WhatsAppAccount, uri: Uri) {
        viewModelScope.launch {
            repository.saveTreeUri(account, uri.toString())
            loadStatuses(account, uri.toString())
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val account = selectedAccount.value
            val uriString = repository.getTreeUriFlow(account).first()
            loadStatuses(account, uriString)
            _isRefreshing.value = false
        }
    }

    private suspend fun loadStatuses(account: WhatsAppAccount, treeUriString: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && treeUriString.isNullOrBlank()) {
            _uiState.value = StatusUiState.NeedPermission(account)
            return
        }

        // Stale-while-revalidate: show cached items instantly if available
        if (cachedImageStatuses.isEmpty() && cachedVideoStatuses.isEmpty() && cachedSavedStatuses.isEmpty()) {
            _uiState.value = StatusUiState.Loading
        } else {
            _uiState.value = StatusUiState.Success(
                imageStatuses = cachedImageStatuses,
                videoStatuses = cachedVideoStatuses,
                savedStatuses = cachedSavedStatuses
            )
        }

        try {
            val fetchedStatuses = repository.getStatuses(account, treeUriString)
            val savedStatuses = repository.getSavedStatuses()

            cachedImageStatuses = fetchedStatuses.filter { it.mediaType == MediaType.IMAGE }
            cachedVideoStatuses = fetchedStatuses.filter { it.mediaType == MediaType.VIDEO }
            cachedSavedStatuses = savedStatuses

            if (cachedImageStatuses.isEmpty() && cachedVideoStatuses.isEmpty() && cachedSavedStatuses.isEmpty()) {
                _uiState.value = StatusUiState.Empty(account)
            } else {
                _uiState.value = StatusUiState.Success(
                    imageStatuses = cachedImageStatuses,
                    videoStatuses = cachedVideoStatuses,
                    savedStatuses = cachedSavedStatuses
                )
            }
        } catch (e: SecurityException) {
            repository.clearTreeUri(account)
            _uiState.value = StatusUiState.NeedPermission(account)
        } catch (e: Exception) {
            if (cachedImageStatuses.isEmpty() && cachedVideoStatuses.isEmpty() && cachedSavedStatuses.isEmpty()) {
                _uiState.value = StatusUiState.Error(e.message ?: "Failed to load statuses")
            }
        }
    }

    fun saveSingleStatus(status: StatusModel) {
        viewModelScope.launch {
            val result = repository.saveStatus(status)
            result.onSuccess {
                _eventChannel.send(UiEvent.ShowSnackbar("Saved to gallery!"))
                refresh()
            }.onFailure {
                _eventChannel.send(UiEvent.ShowSnackbar("Failed to save media."))
            }
        }
    }

    fun deleteSavedStatus(status: StatusModel) {
        viewModelScope.launch {
            val result = repository.deleteSavedStatus(status)
            result.onSuccess {
                _eventChannel.send(UiEvent.ShowSnackbar("Deleted successfully."))
                refresh()
            }.onFailure {
                _eventChannel.send(UiEvent.ShowSnackbar("Failed to delete item."))
            }
        }
    }

    fun toggleSelection(status: StatusModel) {
        val current = _selectedItems.value.toMutableSet()
        if (current.contains(status)) {
            current.remove(status)
        } else {
            current.add(status)
        }
        _selectedItems.value = current
    }

        fun clearSelection() {
        _selectedItems.value = emptySet()
    }

    fun saveSelectedItems() {
        viewModelScope.launch {
            val itemsToSave = _selectedItems.value.toList()
            var successCount = 0
            for (item in itemsToSave) {
                if (repository.saveStatus(item).isSuccess) {
                    successCount++
                }
            }
            _eventChannel.send(UiEvent.ShowSnackbar("Saved $successCount item(s) to gallery"))
            clearSelection()
            refresh()
        }
    }

    fun shareStatus(status: StatusModel, targetPackage: String? = null) {
        viewModelScope.launch {
            val stagedResult = repository.stageForSharing(status)
            stagedResult.onSuccess { contentUri ->
                val mimeType = if (status.mediaType == MediaType.VIDEO) "video/*" else "image/*"
                _eventChannel.send(UiEvent.ShareIntent(contentUri, mimeType, targetPackage))
            }.onFailure {
                _eventChannel.send(UiEvent.ShowSnackbar("Failed to prepare file for sharing."))
            }
        }
    }
}

package com.abdullah.wastatus.ui.viewmodel

import android.net.Uri
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount

sealed interface StatusUiState {
    data object Loading : StatusUiState
    data class NeedPermission(val account: WhatsAppAccount) : StatusUiState
    data class Success(
        val imageStatuses: List<StatusModel> = emptyList(),
        val videoStatuses: List<StatusModel> = emptyList(),
        val savedStatuses: List<StatusModel> = emptyList()
    ) : StatusUiState
    data class Empty(val account: WhatsAppAccount) : StatusUiState
    data class Error(val message: String) : StatusUiState
}

sealed interface UiEvent {
    data class ShowSnackbar(val message: String) : UiEvent
    data class ShareIntent(val uri: Uri, val mimeType: String, val packageName: String? = null) : UiEvent
}

package com.abdullah.wastatus.data.repository

import android.net.Uri
import com.abdullah.wastatus.data.datasource.StatusDataSource
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount
import com.abdullah.wastatus.data.preferences.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class StatusRepository(
    private val dataSource: StatusDataSource,
    private val preferencesRepository: PreferencesRepository
) {
    val selectedAccountFlow: Flow<WhatsAppAccount> = preferencesRepository.selectedAccountFlow

    fun getTreeUriFlow(account: WhatsAppAccount): Flow<String?> =
        preferencesRepository.getTreeUriFlow(account)

    suspend fun setSelectedAccount(account: WhatsAppAccount) {
        preferencesRepository.setSelectedAccount(account)
    }

    suspend fun saveTreeUri(account: WhatsAppAccount, uriString: String) {
        preferencesRepository.saveTreeUri(account, uriString)
    }

    suspend fun clearTreeUri(account: WhatsAppAccount) {
        preferencesRepository.clearTreeUri(account)
    }

    suspend fun getStatuses(account: WhatsAppAccount, treeUriString: String?): List<StatusModel> {
        return dataSource.getStatuses(account, treeUriString)
    }

    suspend fun getSavedStatuses(): List<StatusModel> {
        return dataSource.getSavedStatuses()
    }

    suspend fun saveStatus(status: StatusModel): Result<Boolean> {
        return dataSource.saveStatus(status)
    }

    suspend fun deleteSavedStatus(status: StatusModel): Result<Boolean> {
        return dataSource.deleteSavedStatus(status)
    }

    suspend fun stageForSharing(status: StatusModel): Result<Uri> {
        return dataSource.stageForSharing(status)
    }
}

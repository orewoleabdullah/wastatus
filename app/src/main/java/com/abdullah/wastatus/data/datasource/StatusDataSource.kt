package com.abdullah.wastatus.data.datasource

import android.net.Uri
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount

interface StatusDataSource {
    suspend fun getStatuses(account: WhatsAppAccount, treeUriString: String?): List<StatusModel>
    suspend fun getSavedStatuses(): List<StatusModel>
    suspend fun saveStatus(status: StatusModel): Result<Boolean>
    suspend fun deleteSavedStatus(status: StatusModel): Result<Boolean>
    suspend fun isStatusSaved(fileName: String): Boolean
    suspend fun stageForSharing(status: StatusModel): Result<Uri>
}

package com.abdullah.wastatus.data.model

import android.net.Uri

enum class MediaType {
    IMAGE,
    VIDEO
}

data class StatusModel(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val mediaType: MediaType,
    val formattedSize: String,
    val lastModified: Long,
    val formattedDuration: String? = null,
    val isSaved: Boolean = false,
    val account: WhatsAppAccount = WhatsAppAccount.WHATSAPP
)

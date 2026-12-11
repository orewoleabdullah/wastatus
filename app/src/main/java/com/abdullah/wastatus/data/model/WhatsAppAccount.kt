package com.abdullah.wastatus.data.model

enum class WhatsAppAccount(
    val displayName: String,
    val packageName: String,
    val relativeStatusPathAndroid11: String,
    val relativeStatusPathLegacy: String,
    val initialUriAndroid11: String
) {
    WHATSAPP(
        displayName = "WhatsApp",
        packageName = "com.whatsapp",
        relativeStatusPathAndroid11 = "Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        relativeStatusPathLegacy = "WhatsApp/Media/.Statuses",
        initialUriAndroid11 = "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fmedia%2Fcom.whatsapp%2FWhatsApp%2FMedia%2F.Statuses"
    ),
    BUSINESS(
        displayName = "WhatsApp Business",
        packageName = "com.whatsapp.w4b",
        relativeStatusPathAndroid11 = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
        relativeStatusPathLegacy = "WhatsApp Business/Media/.Statuses",
        initialUriAndroid11 = "content://com.android.externalstorage.documents/document/primary%3AAndroid%2Fmedia%2Fcom.whatsapp.w4b%2FWhatsApp%20Business%2FMedia%2F.Statuses"
    );

    companion object {
        fun fromName(name: String?): WhatsAppAccount {
            return entries.firstOrNull { it.name == name } ?: WHATSAPP
        }
    }
}

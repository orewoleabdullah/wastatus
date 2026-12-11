package com.abdullah.wastatus.data.datasource

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.abdullah.wastatus.data.model.MediaType
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale

class AndroidStatusDataSource(
    private val context: Context
) : StatusDataSource {

    private companion object {
        private const val TAG = "StatusDebug"
    }

    override suspend fun getStatuses(
        account: WhatsAppAccount,
        treeUriString: String?
    ): List<StatusModel> = withContext(Dispatchers.IO) {
        Log.d(TAG, "getStatuses called for ${account.displayName}, treeUri: $treeUriString, SDK: ${Build.VERSION.SDK_INT}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (treeUriString.isNullOrBlank()) {
                Log.d(TAG, "treeUriString is null or blank for ${account.displayName}")
                return@withContext emptyList()
            }
            getStatusesFromSafTree(account, treeUriString)
        } else {
            getStatusesFromLegacyFile(account)
        }
    }

    private suspend fun getStatusesFromSafTree(
        account: WhatsAppAccount,
        treeUriString: String
    ): List<StatusModel> = withContext(Dispatchers.IO) {
        val resultList = mutableListOf<StatusModel>()
        val startTime = System.currentTimeMillis()
        try {
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                ?: run {
                    Log.e(TAG, "Failed to get tree document ID for $treeUriString")
                    return@withContext emptyList()
                }

            Log.d(TAG, "Bulk SAF Query starting. treeUri: $treeUri, parentDocId: $parentDocId")

            var childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )

            var cursor: android.database.Cursor? = null

            // If parentDocId already ends with .Statuses, query children immediately in 1 query!
            if (parentDocId.endsWith(".Statuses")) {
                cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
            } else {
                cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                if (cursor != null) {
                    var statusesSubFolderDocId: String? = null
                    val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val docId = if (idIndex >= 0) cursor.getString(idIndex) else null
                        val displayName = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                        val mimeType = if (mimeIndex >= 0) cursor.getString(mimeIndex) else null

                        if (displayName == ".Statuses" && mimeType == DocumentsContract.Document.MIME_TYPE_DIR && docId != null) {
                            statusesSubFolderDocId = docId
                            break
                        }
                    }
                    cursor.close()

                    if (statusesSubFolderDocId != null) {
                        Log.d(TAG, "Found '.Statuses' subfolder docId: $statusesSubFolderDocId. Querying subfolder...")
                        childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, statusesSubFolderDocId)
                        cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                    } else {
                        cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
                    }
                }
            }

            val savedFileNames = getSavedFileNames()

            cursor?.use { c ->
                val idCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
                val modCol = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (c.moveToNext()) {
                    val docId = c.getString(idCol) ?: continue
                    val name = c.getString(nameCol) ?: continue
                    val mimeType = c.getString(mimeCol)
                    val size = c.getLong(sizeCol)
                    val lastModified = c.getLong(modCol)

                    if (name == ".nomedia" || mimeType == DocumentsContract.Document.MIME_TYPE_DIR || size <= 0) continue

                    val mediaType = getMediaTypeFromName(name, mimeType) ?: continue
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    val isSaved = savedFileNames.contains(name)

                    resultList.add(
                        StatusModel(
                            id = docUri.toString(),
                            uri = docUri,
                            fileName = name,
                            mediaType = mediaType,
                            formattedSize = formatFileSize(size),
                            lastModified = lastModified,
                            formattedDuration = null,
                            isSaved = isSaved,
                            account = account
                        )
                    )
                }
            }
            val elapsed = System.currentTimeMillis() - startTime
            Log.d(TAG, "Bulk SAF query finished in ${elapsed}ms. Loaded ${resultList.size} items.")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException in getStatusesFromSafTree: ${e.message}", e)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Exception in getStatusesFromSafTree: ${e.message}", e)
        }
        resultList.sortedByDescending { it.lastModified }
    }

    private suspend fun getStatusesFromLegacyFile(account: WhatsAppAccount): List<StatusModel> =
        withContext(Dispatchers.IO) {
            val resultList = mutableListOf<StatusModel>()
            val primaryStorage = Environment.getExternalStorageDirectory()
            val candidates = listOf(
                File(primaryStorage, account.relativeStatusPathLegacy),
                File(primaryStorage, account.relativeStatusPathAndroid11)
            )

            val statusDir = candidates.firstOrNull { it.exists() && it.isDirectory }
                ?: run {
                    Log.d(TAG, "Legacy status directory not found for ${account.displayName}")
                    return@withContext emptyList()
                }

            Log.d(TAG, "Reading legacy status directory: ${statusDir.absolutePath}")
            val files = statusDir.listFiles() ?: return@withContext emptyList()
            val savedFileNames = getSavedFileNames()

            for (file in files) {
                if (file.isDirectory || file.name == ".nomedia") continue
                val name = file.name
                val mediaType = getMediaTypeFromName(name, null) ?: continue
                val size = file.length()
                if (size <= 0) continue

                val fileUri = Uri.fromFile(file)
                val isSaved = savedFileNames.contains(name)

                resultList.add(
                    StatusModel(
                        id = file.absolutePath,
                        uri = fileUri,
                        fileName = name,
                        mediaType = mediaType,
                        formattedSize = formatFileSize(size),
                        lastModified = file.lastModified(),
                        formattedDuration = null,
                        isSaved = isSaved,
                        account = account
                    )
                )
            }
            Log.d(TAG, "Loaded ${resultList.size} legacy status items.")
            resultList.sortedByDescending { it.lastModified }
        }

    override suspend fun getSavedStatuses(): List<StatusModel> = withContext(Dispatchers.IO) {
        val resultList = mutableListOf<StatusModel>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resultList.addAll(queryMediaStoreSavedItems(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, MediaType.IMAGE))
            resultList.addAll(queryMediaStoreSavedItems(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, MediaType.VIDEO))
        } else {
            val picturesFolder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "StatusSaver")
            val moviesFolder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "StatusSaver")
            resultList.addAll(readSavedFilesFromDir(picturesFolder, MediaType.IMAGE))
            resultList.addAll(readSavedFilesFromDir(moviesFolder, MediaType.VIDEO))
        }
        resultList.sortedByDescending { it.lastModified }
    }

    private fun queryMediaStoreSavedItems(collectionUri: Uri, mediaType: MediaType): List<StatusModel> {
        val list = mutableListOf<StatusModel>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val folderName = if (mediaType == MediaType.IMAGE) "Pictures/StatusSaver%" else "Movies/StatusSaver%"
        val selectionArgs = arrayOf(folderName)

        context.contentResolver.query(
            collectionUri,
            projection,
            selection,
            selectionArgs,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val name = cursor.getString(nameColumn) ?: continue
                val size = cursor.getLong(sizeColumn)
                val dateModified = cursor.getLong(dateColumn) * 1000
                val contentUri = Uri.withAppendedPath(collectionUri, id.toString())

                list.add(
                    StatusModel(
                        id = contentUri.toString(),
                        uri = contentUri,
                        fileName = name,
                        mediaType = mediaType,
                        formattedSize = formatFileSize(size),
                        lastModified = dateModified,
                        formattedDuration = null,
                        isSaved = true
                    )
                )
            }
        }
        return list
    }

    private fun readSavedFilesFromDir(directory: File, mediaType: MediaType): List<StatusModel> {
        if (!directory.exists() || !directory.isDirectory) return emptyList()
        val list = mutableListOf<StatusModel>()
        val files = directory.listFiles() ?: return emptyList()
        for (file in files) {
            if (file.isDirectory || file.name == ".nomedia") continue
            val name = file.name
            val size = file.length()
            if (size <= 0) continue
            val uri = Uri.fromFile(file)
            list.add(
                StatusModel(
                    id = file.absolutePath,
                    uri = uri,
                    fileName = name,
                    mediaType = mediaType,
                    formattedSize = formatFileSize(size),
                    lastModified = file.lastModified(),
                    formattedDuration = null,
                    isSaved = true
                )
            )
        }
        return list
    }

    private fun getSavedFileNames(): Set<String> {
        val names = mutableSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            names.addAll(getMediaStoreDisplayNames(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/StatusSaver%"))
            names.addAll(getMediaStoreDisplayNames(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/StatusSaver%"))
        } else {
            val pDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "StatusSaver")
            val mDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "StatusSaver")
            pDir.listFiles()?.forEach { if (it.isFile) names.add(it.name) }
            mDir.listFiles()?.forEach { if (it.isFile) names.add(it.name) }
        }
        return names
    }

    private fun getMediaStoreDisplayNames(collectionUri: Uri, relativePathFilter: String): Set<String> {
        val set = mutableSetOf<String>()
        val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf(relativePathFilter)
        context.contentResolver.query(collectionUri, projection, selection, selectionArgs, null)?.use { cursor ->
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameCol)
                if (!name.isNullOrBlank()) set.add(name)
            }
        }
        return set
    }

    override suspend fun saveStatus(status: StatusModel): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val isVideo = status.mediaType == MediaType.VIDEO
            val subDir = if (isVideo) "Movies/StatusSaver" else "Pictures/StatusSaver"
            val mimeType = if (isVideo) "video/mp4" else getMimeType(status.fileName)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, status.fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, subDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val insertedUri = context.contentResolver.insert(collection, contentValues)
                    ?: throw IllegalStateException("Failed to create MediaStore entry")

                context.contentResolver.openOutputStream(insertedUri)?.use { outStream ->
                    openInputStream(status.uri)?.use { inStream ->
                        inStream.copyTo(outStream)
                    }
                }

                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(insertedUri, contentValues, null, null)
                Log.d(TAG, "Saved status via MediaStore: ${status.fileName}")
                true
            } else {
                val parentDir = if (isVideo) {
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "StatusSaver")
                } else {
                    File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "StatusSaver")
                }
                if (!parentDir.exists()) parentDir.mkdirs()

                val destFile = File(parentDir, status.fileName)
                FileOutputStream(destFile).use { outStream ->
                    openInputStream(status.uri)?.use { inStream ->
                        inStream.copyTo(outStream)
                    }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(destFile.absolutePath),
                    arrayOf(mimeType),
                    null
                )
                Log.d(TAG, "Saved status via File API: ${destFile.absolutePath}")
                true
            }
        }
    }

    override suspend fun deleteSavedStatus(status: StatusModel): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(status.uri.path ?: status.id)
            if (status.uri.scheme == "content") {
                val deletedRows = context.contentResolver.delete(status.uri, null, null)
                deletedRows > 0
            } else if (file.exists() && file.delete()) {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    null,
                    null
                )
                true
            } else false
        }
    }

    override suspend fun isStatusSaved(fileName: String): Boolean = withContext(Dispatchers.IO) {
        getSavedFileNames().contains(fileName)
    }

    override suspend fun stageForSharing(status: StatusModel): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val shareFolder = File(context.cacheDir, "shared")
            if (!shareFolder.exists()) shareFolder.mkdirs()

            val tempFile = File(shareFolder, status.fileName)
            FileOutputStream(tempFile).use { outStream ->
                openInputStream(status.uri)?.use { inStream ->
                    inStream.copyTo(outStream)
                }
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
        }
    }

    private fun openInputStream(uri: Uri): InputStream? {
        return if (uri.scheme == "content") {
            context.contentResolver.openInputStream(uri)
        } else {
            val path = uri.path ?: return null
            FileInputStream(File(path))
        }
    }

    private fun getMediaTypeFromName(name: String, mimeType: String?): MediaType? {
        val lower = name.lowercase(Locale.ROOT)
        when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") -> return MediaType.IMAGE
            lower.endsWith(".mp4") || lower.endsWith(".3gp") || lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".avi") -> return MediaType.VIDEO
        }
        if (mimeType != null) {
            if (mimeType.startsWith("image/")) return MediaType.IMAGE
            if (mimeType.startsWith("video/")) return MediaType.VIDEO
        }
        return null
    }

    private fun getMimeType(fileName: String): String {
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".mp4") -> "video/mp4"
            lower.endsWith(".3gp") -> "video/3gpp"
            lower.endsWith(".mkv") -> "video/x-matroska"
            lower.endsWith(".webm") -> "video/webm"
            else -> "image/jpeg"
        }
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val exp = (Math.log(bytes.toDouble()) / Math.log(1024.0)).toInt()
        val pre = "KMGTPE"[exp - 1]
        return String.format(Locale.ROOT, "%.1f %cB", bytes / Math.pow(1024.0, exp.toDouble()), pre)
    }
}

package com.abdullah.wastatus

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.abdullah.wastatus.data.model.WhatsAppAccount
import com.abdullah.wastatus.ui.screens.StatusSaverApp
import com.abdullah.wastatus.ui.theme.WaStatusTheme
import com.abdullah.wastatus.ui.viewmodel.StatusViewModel

class MainActivity : ComponentActivity() {

    private companion object {
        private const val TAG = "StatusDebug"
    }

    private val viewModel: StatusViewModel by viewModels()
    private var pendingAccountForPicker: WhatsAppAccount = WhatsAppAccount.WHATSAPP

    private val documentTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        Log.d(TAG, "OpenDocumentTree result returned URI: $uri for account: ${pendingAccountForPicker.displayName}")
        if (uri != null) {
            try {
                val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(uri, takeFlags)
                Log.d(TAG, "Successfully acquired persistable URI permission for $uri")
                viewModel.onTreeUriGranted(pendingAccountForPicker, uri)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist SAF permission: ${e.message}", e)
                Toast.makeText(this, "Failed to persist folder permission", Toast.LENGTH_SHORT).show()
            }
        } else {
            Log.d(TAG, "Folder access selection was cancelled or returned null")
            Toast.makeText(this, "Folder access not granted", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WaStatusTheme {
                StatusSaverApp(
                    viewModel = viewModel,
                    onGrantFolderAccess = { account ->
                        launchFolderPicker(account)
                    },
                    onOpenWhatsApp = { account ->
                        openWhatsAppApplication(account.packageName)
                    },
                    onShareMedia = { uri, mimeType, packageName ->
                        shareMediaIntent(uri, mimeType, packageName)
                    }
                )
            }
        }
    }

    private fun launchFolderPicker(account: WhatsAppAccount) {
        pendingAccountForPicker = account
        Log.d(TAG, "launchFolderPicker called for ${account.displayName}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val initialUri = Uri.parse(account.initialUriAndroid11)
            Log.d(TAG, "Launching OpenDocumentTree with initialUri: $initialUri")
            documentTreeLauncher.launch(initialUri)
        } else {
            documentTreeLauncher.launch(null)
        }
    }

    private fun openWhatsAppApplication(packageName: String) {
        Log.d(TAG, "Attempting to open package: $packageName")
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            startActivity(launchIntent)
        } else {
            Toast.makeText(this, "App not installed on device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareMediaIntent(uri: Uri, mimeType: String, packageName: String?) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (!packageName.isNullOrBlank()) {
                setPackage(packageName)
            }
        }
        try {
            if (!packageName.isNullOrBlank()) {
                startActivity(intent)
            } else {
                startActivity(Intent.createChooser(intent, "Share Status"))
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Target app not available", Toast.LENGTH_SHORT).show()
        }
    }
}

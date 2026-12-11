package com.abdullah.wastatus.ui.screens

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount
import com.abdullah.wastatus.ui.components.StatusTopBar
import com.abdullah.wastatus.ui.theme.WhatsAppGreen
import com.abdullah.wastatus.ui.viewmodel.StatusUiState
import com.abdullah.wastatus.ui.viewmodel.StatusViewModel
import com.abdullah.wastatus.ui.viewmodel.UiEvent
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusSaverApp(
    viewModel: StatusViewModel,
    onGrantFolderAccess: (WhatsAppAccount) -> Unit,
    onOpenWhatsApp: (WhatsAppAccount) -> Unit,
    onShareMedia: (Uri, String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedAccount by viewModel.selectedAccount.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val selectedItems by viewModel.selectedItems.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var viewingStatus by remember { mutableStateOf<Pair<List<StatusModel>, Int>?>(null) }

    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0) { 3 }
    val context = LocalContext.current

    BackHandler(enabled = true) {
        if (viewingStatus != null) {
            viewingStatus = null
        } else {
            (context as? Activity)?.moveTaskToBack(true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.ShareIntent -> onShareMedia(event.uri, event.mimeType, event.packageName)
            }
        }
    }

    if (viewingStatus != null) {
        val (currentList, initialIndex) = viewingStatus!!
        StatusViewerScreen(
            statuses = currentList,
            initialIndex = initialIndex,
            isSavedTab = pagerState.currentPage == 2,
            onBackClick = { viewingStatus = null },
            onSaveClick = { viewModel.saveSingleStatus(it) },
            onDeleteClick = {
                viewModel.deleteSavedStatus(it)
                viewingStatus = null
            },
            onShareClick = { viewModel.shareStatus(it) },
            onRepostClick = { status, account -> viewModel.shareStatus(status, account.packageName) }
        )
        return
    }

    Scaffold(
        topBar = {
            StatusTopBar(
                selectedAccount = selectedAccount,
                onAccountSelected = { viewModel.setSelectedAccount(it) },
                onRefresh = { viewModel.refresh() },
                onOpenWhatsApp = onOpenWhatsApp
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val (imageCount, videoCount, savedCount) = when (val state = uiState) {
                is StatusUiState.Success -> Triple(state.imageStatuses.size, state.videoStatuses.size, state.savedStatuses.size)
                else -> Triple(0, 0, 0)
            }

            val tabTitles = listOf(
                "IMAGES (${imageCount})",
                "VIDEOS (${videoCount})",
                "SAVED (${savedCount})"
            )

            TabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = Color.White,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                        height = 3.dp,
                        color = WhatsAppGreen
                    )
                }
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(index) }
                            viewModel.setSelectedTab(index)
                        },
                        text = {
                            Text(
                                text = title,
                                fontWeight = if (pagerState.currentPage == index) FontWeight.Bold else FontWeight.Medium,
                                color = if (pagerState.currentPage == index) Color.White else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    )
                }
            }

            Crossfade(targetState = uiState, label = "UiStateCrossfade") { state ->
                when (state) {
                    is StatusUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = WhatsAppGreen)
                        }
                    }
                    is StatusUiState.NeedPermission -> {
                        PermissionScreen(
                            account = state.account,
                            onGrantFolderAccess = { onGrantFolderAccess(state.account) }
                        )
                    }
                    is StatusUiState.Empty -> {
                        StatusGridScreen(
                            statuses = emptyList(),
                            isRefreshing = isRefreshing,
                            selectedItems = selectedItems,
                            account = state.account,
                            onRefresh = { viewModel.refresh() },
                            onOpenWhatsApp = onOpenWhatsApp,
                            onSaveSingle = { viewModel.saveSingleStatus(it) },
                            onStatusClick = {},
                            onStatusLongClick = {},
                            onSaveSelected = {},
                            onClearSelection = { viewModel.clearSelection() },
                            emptyMessage = "No statuses found for ${state.account.displayName}.\nPlease view statuses in ${state.account.displayName} first!"
                        )
                    }
                    is StatusUiState.Error -> {
                        StatusGridScreen(
                            statuses = emptyList(),
                            isRefreshing = isRefreshing,
                            selectedItems = selectedItems,
                            account = selectedAccount,
                            onRefresh = { viewModel.refresh() },
                            onOpenWhatsApp = onOpenWhatsApp,
                            onSaveSingle = { viewModel.saveSingleStatus(it) },
                            onStatusClick = {},
                            onStatusLongClick = {},
                            onSaveSelected = {},
                            onClearSelection = { viewModel.clearSelection() },
                            emptyMessage = "Error: ${state.message}"
                        )
                    }
                    is StatusUiState.Success -> {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val currentList = when (page) {
                                0 -> state.imageStatuses
                                1 -> state.videoStatuses
                                else -> state.savedStatuses
                            }

                            StatusGridScreen(
                                statuses = currentList,
                                isRefreshing = isRefreshing,
                                selectedItems = selectedItems,
                                account = selectedAccount,
                                onRefresh = { viewModel.refresh() },
                                onOpenWhatsApp = onOpenWhatsApp,
                                onSaveSingle = { viewModel.saveSingleStatus(it) },
                                onStatusClick = { status ->
                                    val idx = currentList.indexOf(status)
                                    if (idx >= 0) {
                                        viewingStatus = Pair(currentList, idx)
                                    }
                                },
                                onStatusLongClick = { viewModel.toggleSelection(it) },
                                onSaveSelected = { viewModel.saveSelectedItems() },
                                onClearSelection = { viewModel.clearSelection() },
                                emptyMessage = when (page) {
                                    0 -> "No status images available."
                                    1 -> "No status videos available."
                                    else -> "No saved statuses in gallery yet."
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.abdullah.wastatus.ui.screens

import android.net.Uri
import android.util.Log
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.abdullah.wastatus.data.model.MediaType
import com.abdullah.wastatus.data.model.StatusModel
import com.abdullah.wastatus.data.model.WhatsAppAccount
import com.abdullah.wastatus.ui.theme.DarkBackground
import com.abdullah.wastatus.ui.theme.DarkHeaderSurface
import com.abdullah.wastatus.ui.theme.WhatsAppGreen

@Composable
fun StatusViewerScreen(
    statuses: List<StatusModel>,
    initialIndex: Int,
    isSavedTab: Boolean,
    onBackClick: () -> Unit,
    onSaveClick: (StatusModel) -> Unit,
    onDeleteClick: (StatusModel) -> Unit,
    onShareClick: (StatusModel) -> Unit,
    onRepostClick: (StatusModel, WhatsAppAccount) -> Unit,
    modifier: Modifier = Modifier
) {
    if (statuses.isEmpty()) return

    val initialPage = initialIndex.coerceIn(0, statuses.size - 1)
    val pagerState = rememberPagerState(initialPage = initialPage) { statuses.size }
    val currentStatus = statuses[pagerState.currentPage]

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(DarkHeaderSurface.copy(alpha = 0.9f))) {
                // Segmented story progress indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(statuses.size) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .background(
                                    if (index <= pagerState.currentPage) WhatsAppGreen else Color.White.copy(alpha = 0.3f),
                                    RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }

                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = currentStatus.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${pagerState.currentPage + 1} of ${statuses.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        },
        bottomBar = {
            ViewerFloatingBottomBar(
                status = currentStatus,
                isSavedTab = isSavedTab,
                onSave = { onSaveClick(currentStatus) },
                onDelete = { onDeleteClick(currentStatus) },
                onShare = { onShareClick(currentStatus) },
                onRepost = { onRepostClick(currentStatus, currentStatus.account) }
            )
        },
        containerColor = DarkBackground,
        modifier = modifier
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            val status = statuses[page]
            val isSettledPage = (page == pagerState.settledPage)

            if (status.mediaType == MediaType.VIDEO) {
                VideoPlayerItem(
                    uri = status.uri,
                    isSettledPage = isSettledPage
                )
            } else {
                ZoomableImageItem(uri = status.uri, fileName = status.fileName)
            }
        }
    }
}

@Composable
fun ZoomableImageItem(
    uri: Uri,
    fileName: String
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 4f)
                    if (scale > 1f) {
                        offsetX += pan.x
                        offsetY += pan.y
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(uri)
                .crossfade(true)
                .build(),
            contentDescription = fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY
                )
        )
    }
}

@Composable
fun VideoPlayerItem(
    uri: Uri,
    isSettledPage: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var exoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(uri) {
        Log.d("StatusDebug", "Creating ExoPlayer for video URI: $uri")
        val player = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Log.e("StatusDebug", "ExoPlayer PlaybackException for $uri: ${error.message}", error)
                }
            })
        }
        exoPlayer = player

        onDispose {
            Log.d("StatusDebug", "Releasing ExoPlayer for video URI: $uri")
            player.stop()
            player.release()
            exoPlayer = null
        }
    }

    LaunchedEffect(isSettledPage) {
        exoPlayer?.let { player ->
            if (isSettledPage) {
                Log.d("StatusDebug", "Starting video playback for settled page: $uri")
                player.playWhenReady = true
                player.play()
            } else {
                Log.d("StatusDebug", "Pausing video playback for non-settled page: $uri")
                player.playWhenReady = false
                player.pause()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    Log.d("StatusDebug", "Lifecycle ON_PAUSE: pausing video $uri")
                    exoPlayer?.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isSettledPage) {
                        Log.d("StatusDebug", "Lifecycle ON_RESUME: playing settled video $uri")
                        exoPlayer?.play()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        exoPlayer?.let { player ->
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                update = { view ->
                    view.player = player
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ViewerFloatingBottomBar(
    status: StatusModel,
    isSavedTab: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onRepost: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = DarkHeaderSurface.copy(alpha = 0.92f),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isSavedTab) {
                    IconButton(onClick = onSave) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.Download, contentDescription = "Save", tint = Color.White)
                            Text(text = "Save", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                } else {
                    IconButton(onClick = onDelete) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                            Text(text = "Delete", style = MaterialTheme.typography.labelSmall, color = Color.Red)
                        }
                    }
                }

                IconButton(onClick = onShare) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Share", tint = Color.White)
                        Text(text = "Share", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }

                IconButton(onClick = onRepost) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.Repeat, contentDescription = "Repost", tint = WhatsAppGreen)
                        Text(text = "Repost", style = MaterialTheme.typography.labelSmall, color = WhatsAppGreen)
                    }
                }
            }
        }
    }
}

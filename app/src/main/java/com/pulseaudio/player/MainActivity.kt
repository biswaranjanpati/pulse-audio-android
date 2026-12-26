package com.pulseaudio.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.pulseaudio.player.ui.AudioViewModel
import com.pulseaudio.player.ui.screens.MainScreen
import com.pulseaudio.player.ui.theme.PulseAudioTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AudioViewModel by viewModels()

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[audioPermission] == true || hasAudioPermission()
        viewModel.onPermissionResult(granted)
    }

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.addSafFolder(uri)
        }
    }

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.playExternalUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val granted = hasAudioPermission()
        viewModel.onPermissionResult(granted)
        if (!granted) {
            requestRequiredPermissions()
        }

        handleIncomingAudioIntent(intent)

        setContent {
            PulseAudioTheme {
                val state by viewModel.uiState.collectAsState()
                MainScreen(
                    state = state,
                    loadArt = { track -> viewModel.loadAlbumArt(track) },
                    onRequestPermission = { requestRequiredPermissions() },
                    onOpenSettings = { openAppSettings() },
                    onRescan = { viewModel.scanAudio(triggerMediaScan = true) },
                    onPickFolder = { folderPickerLauncher.launch(null) },
                    onPickSingleFile = { filePickerLauncher.launch(arrayOf("audio/*")) },
                    onSelectTab = { viewModel.selectTab(it) },
                    onSelectCategory = { viewModel.selectCategory(it) },
                    onSelectSort = { viewModel.setSortOption(it) },
                    onToggleHideShortClips = { viewModel.toggleHideShortClips() },
                    onSearchChange = { viewModel.setSearchQuery(it) },
                    onOpenFolder = { viewModel.openFolder(it) },
                    onOpenArtist = { viewModel.openArtist(it) },
                    onPlayTrack = { track, list -> viewModel.playTrack(track, list) },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onNext = { viewModel.skipNext() },
                    onPrevious = { viewModel.skipPrevious() },
                    onSeekTo = { viewModel.seekTo(it) },
                    onSeekBy = { viewModel.seekBy(it) },
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = { viewModel.cycleRepeatMode() },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                    onSetSleepTimer = { viewModel.setSleepTimer(it) },
                    onShowNowPlaying = { viewModel.setShowNowPlaying(it) },
                    onShowQueue = { viewModel.setShowQueue(it) },
                    onPlayQueueIndex = { viewModel.playFromQueueIndex(it) },
                    onRemoveQueueIndex = { viewModel.removeFromQueue(it) },
                    onClearQueue = { viewModel.clearQueue() },
                    onShowInfo = { viewModel.setInfoTrack(it) },
                    onClearStatus = { viewModel.clearStatusMessage() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = hasAudioPermission()
        if (granted && !viewModel.uiState.value.hasPermission) {
            viewModel.onPermissionResult(true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingAudioIntent(intent)
    }

    private fun handleIncomingAudioIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.playExternalUri(uri)
            }
        }
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            audioPermission
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestRequiredPermissions() {
        val perms = mutableListOf(audioPermission)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        startActivity(intent)
    }
}

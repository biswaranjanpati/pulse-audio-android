package com.pulseaudio.player.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulseaudio.player.model.AudioCategory
import com.pulseaudio.player.model.AudioTrack
import com.pulseaudio.player.model.LibraryTab
import com.pulseaudio.player.model.SortOption
import com.pulseaudio.player.model.formatDuration
import com.pulseaudio.player.ui.AudioUiState
import com.pulseaudio.player.ui.components.AppIcons
import com.pulseaudio.player.ui.components.MiniPlayerBar
import com.pulseaudio.player.ui.components.TrackInfoDialog
import com.pulseaudio.player.ui.components.TrackRow
import com.pulseaudio.player.ui.theme.PulseColors

@Composable
fun MainScreen(
    state: AudioUiState,
    loadArt: suspend (AudioTrack) -> ImageBitmap?,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRescan: () -> Unit,
    onPickFolder: () -> Unit,
    onPickSingleFile: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectCategory: (AudioCategory) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleHideShortClips: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenFolder: (String?) -> Unit,
    onOpenArtist: (String?) -> Unit,
    onPlayTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onShowNowPlaying: (Boolean) -> Unit,
    onShowQueue: (Boolean) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onRemoveQueueIndex: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onShowInfo: (AudioTrack?) -> Unit,
    onClearStatus: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearStatus()
    }

    // Back gesture closes Now Playing sheet or drills back from folder/artist
    BackHandler(enabled = state.showNowPlaying || state.openedFolder != null || state.openedArtist != null) {
        when {
            state.showNowPlaying -> onShowNowPlaying(false)
            state.openedFolder != null -> onOpenFolder(null)
            state.openedArtist != null -> onOpenArtist(null)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PulseColors.Background)) {
        if (!state.hasPermission && state.allTracks.isEmpty()) {
            PermissionOnboarding(
                onRequestPermission = onRequestPermission,
                onOpenSettings = onOpenSettings,
                onPickSingleFile = onPickSingleFile
            )
        } else {
            Scaffold(
                containerColor = PulseColors.Background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PulseColors.Surface)
                            .navigationBarsPadding()
                    ) {
                        state.currentTrack?.let { current ->
                            MiniPlayerBar(
                                track = current,
                                isPlaying = state.isPlaying,
                                positionMs = state.positionMs,
                                durationMs = state.durationMs,
                                loadArt = loadArt,
                                onClick = { onShowNowPlaying(true) },
                                onTogglePlayPause = onTogglePlayPause,
                                onNext = onNext
                            )
                        }
                        BottomNavBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = onSelectTab
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                ) {
                    TopLibraryHeader(
                        trackCount = state.allTracks.size,
                        totalDurationMs = state.totalDurationMs,
                        isScanning = state.isScanning,
                        sortOption = state.sortOption,
                        hideShortClips = state.hideShortClips,
                        openedTitle = when {
                            state.openedFolder != null -> state.openedFolder.substringAfterLast('/')
                            state.openedArtist != null -> state.openedArtist
                            else -> null
                        },
                        onBack = {
                            if (state.openedFolder != null) onOpenFolder(null)
                            if (state.openedArtist != null) onOpenArtist(null)
                        },
                        onRescan = onRescan,
                        onPickFolder = onPickFolder,
                        onPickSingleFile = onPickSingleFile,
                        onSelectSort = onSelectSort,
                        onToggleHideShortClips = onToggleHideShortClips
                    )

                    SearchBar(
                        query = state.searchQuery,
                        onQueryChange = onSearchChange
                    )

                    if (state.selectedTab == LibraryTab.TRACKS && state.openedFolder == null && state.openedArtist == null) {
                        CategoryChipsRow(
                            selected = state.selectedCategory,
                            allTracks = state.allTracks,
                            onSelect = onSelectCategory
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            state.isScanning && state.allTracks.isEmpty() -> {
                                ScanningState()
                            }
                            state.openedFolder != null -> {
                                val folderTracks = state.folders.firstOrNull { it.path == state.openedFolder }?.tracks.orEmpty()
                                TrackListContent(
                                    tracks = folderTracks,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.isPlaying,
                                    favoriteIds = state.favoriteIds,
                                    emptyMessage = "No audio files in this folder.",
                                    loadArt = loadArt,
                                    onPlayTrack = { t -> onPlayTrack(t, folderTracks) },
                                    onToggleFavorite = onToggleFavorite,
                                    onShowInfo = onShowInfo,
                                    onPickFolder = onPickFolder
                                )
                            }
                            state.openedArtist != null -> {
                                val artistTracks = state.artists.firstOrNull { it.name == state.openedArtist }?.tracks.orEmpty()
                                TrackListContent(
                                    tracks = artistTracks,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.isPlaying,
                                    favoriteIds = state.favoriteIds,
                                    emptyMessage = "No tracks for this artist.",
                                    loadArt = loadArt,
                                    onPlayTrack = { t -> onPlayTrack(t, artistTracks) },
                                    onToggleFavorite = onToggleFavorite,
                                    onShowInfo = onShowInfo,
                                    onPickFolder = onPickFolder
                                )
                            }
                            state.selectedTab == LibraryTab.TRACKS -> {
                                val tracks = state.filteredTracks
                                TrackListContent(
                                    tracks = tracks,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.isPlaying,
                                    favoriteIds = state.favoriteIds,
                                    emptyMessage = if (state.searchQuery.isNotBlank()) {
                                        "No audio files match \"${state.searchQuery}\"."
                                    } else {
                                        "No audio files found yet. Tap Rescan or Add Folder to include hidden folders."
                                    },
                                    loadArt = loadArt,
                                    onPlayTrack = { t -> onPlayTrack(t, tracks) },
                                    onToggleFavorite = onToggleFavorite,
                                    onShowInfo = onShowInfo,
                                    onPickFolder = onPickFolder
                                )
                            }
                            state.selectedTab == LibraryTab.FOLDERS -> {
                                FolderListContent(
                                    folders = state.folders,
                                    onOpenFolder = onOpenFolder,
                                    onPickFolder = onPickFolder
                                )
                            }
                            state.selectedTab == LibraryTab.ARTISTS -> {
                                ArtistListContent(
                                    artists = state.artists,
                                    onOpenArtist = onOpenArtist
                                )
                            }
                            state.selectedTab == LibraryTab.FAVORITES -> {
                                val favs = state.favoriteTracks
                                TrackListContent(
                                    tracks = favs,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.isPlaying,
                                    favoriteIds = state.favoriteIds,
                                    emptyMessage = "Tap the heart icon on any audio file to save it here.",
                                    loadArt = loadArt,
                                    onPlayTrack = { t -> onPlayTrack(t, favs) },
                                    onToggleFavorite = onToggleFavorite,
                                    onShowInfo = onShowInfo,
                                    onPickFolder = onPickFolder
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Now Playing overlay
        AnimatedVisibility(
            visible = state.showNowPlaying && state.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            state.currentTrack?.let { current ->
                NowPlayingScreen(
                    track = current,
                    isPlaying = state.isPlaying,
                    isFavorite = current.id in state.favoriteIds,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    shuffleEnabled = state.shuffleEnabled,
                    repeatMode = state.repeatMode,
                    playbackSpeed = state.playbackSpeed,
                    sleepTimerRemainingSec = state.sleepTimerRemainingSec,
                    loadArt = loadArt,
                    onClose = { onShowNowPlaying(false) },
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onSeekBy = onSeekBy,
                    onToggleShuffle = onToggleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onToggleFavorite = { onToggleFavorite(current.id) },
                    onSetSpeed = onSetSpeed,
                    onSetSleepTimer = onSetSleepTimer,
                    onOpenQueue = { onShowQueue(true) },
                    onOpenInfo = { onShowInfo(current) }
                )
            }
        }

        if (state.showQueue) {
            QueueSheet(
                queue = state.queue,
                currentTrackId = state.currentTrack?.id,
                isPlaying = state.isPlaying,
                loadArt = loadArt,
                onPlayIndex = onPlayQueueIndex,
                onRemoveIndex = onRemoveQueueIndex,
                onClearQueue = onClearQueue,
                onDismiss = { onShowQueue(false) }
            )
        }

        state.infoTrack?.let { track ->
            TrackInfoDialog(
                track = track,
                onDismiss = { onShowInfo(null) },
                onPlayNow = { onPlayTrack(track, state.filteredTracks.ifEmpty { listOf(track) }) }
            )
        }
    }
}

@Composable
private fun TopLibraryHeader(
    trackCount: Int,
    totalDurationMs: Long,
    isScanning: Boolean,
    sortOption: SortOption,
    hideShortClips: Boolean,
    openedTitle: String?,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onPickFolder: () -> Unit,
    onPickSingleFile: () -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onToggleHideShortClips: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (openedTitle != null) 8.dp else 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (openedTitle != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "Back",
                    tint = PulseColors.TextPrimary
                )
            }
            Spacer(Modifier.width(2.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = openedTitle ?: "Pulse Audio",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 25.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isScanning) {
                    "Scanning mobile storage..."
                } else {
                    "$trackCount audio files • ${formatDuration(totalDurationMs)} total"
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
            )
        }

        IconButton(onClick = onRescan, enabled = !isScanning) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = PulseColors.Accent
                )
            } else {
                Icon(
                    imageVector = AppIcons.Refresh,
                    contentDescription = "Rescan audio files",
                    tint = PulseColors.Accent
                )
            }
        }

        Box {
            IconButton(onClick = { showSortMenu = true }) {
                Icon(
                    imageVector = AppIcons.Sort,
                    contentDescription = "Sort",
                    tint = PulseColors.TextSecondary
                )
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false },
                containerColor = PulseColors.SurfaceElevated
            ) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (option == sortOption) PulseColors.Accent else PulseColors.TextPrimary,
                                fontWeight = if (option == sortOption) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelectSort(option)
                            showSortMenu = false
                        }
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { showMoreMenu = true }) {
                Icon(
                    imageVector = AppIcons.MoreVert,
                    contentDescription = "More options",
                    tint = PulseColors.TextSecondary
                )
            }
            DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
                containerColor = PulseColors.SurfaceElevated
            ) {
                DropdownMenuItem(
                    text = { Text("Add folder (scan hidden/WhatsApp)", color = PulseColors.TextPrimary) },
                    leadingIcon = {
                        Icon(AppIcons.AddFolder, contentDescription = null, tint = PulseColors.Accent, modifier = Modifier.size(20.dp))
                    },
                    onClick = {
                        showMoreMenu = false
                        onPickFolder()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Open audio file directly", color = PulseColors.TextPrimary) },
                    leadingIcon = {
                        Icon(AppIcons.FileOpen, contentDescription = null, tint = PulseColors.AccentSecondary, modifier = Modifier.size(20.dp))
                    },
                    onClick = {
                        showMoreMenu = false
                        onPickSingleFile()
                    }
                )
                HorizontalDivider(color = PulseColors.Divider)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (hideShortClips) "Show clips under 5s" else "Hide clips under 5s",
                            color = PulseColors.TextPrimary
                        )
                    },
                    onClick = {
                        showMoreMenu = false
                        onToggleHideShortClips()
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search songs, recordings, folders...", color = PulseColors.TextMuted, fontSize = 14.sp) },
        leadingIcon = {
            Icon(AppIcons.Search, contentDescription = null, tint = PulseColors.TextMuted, modifier = Modifier.size(20.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(AppIcons.Close, contentDescription = "Clear search", tint = PulseColors.TextSecondary, modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = PulseColors.Surface,
            unfocusedContainerColor = PulseColors.Surface,
            focusedBorderColor = PulseColors.Accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
            focusedTextColor = PulseColors.TextPrimary,
            unfocusedTextColor = PulseColors.TextPrimary,
            cursorColor = PulseColors.Accent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    )
}

@Composable
private fun CategoryChipsRow(
    selected: AudioCategory,
    allTracks: List<AudioTrack>,
    onSelect: (AudioCategory) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(AudioCategory.entries) { category ->
            val count = if (category == AudioCategory.ALL) allTracks.size else allTracks.count { it.category == category }
            if (category != AudioCategory.ALL && count == 0) return@items
            val isSelected = category == selected
            Surface(
                color = if (isSelected) PulseColors.Accent else PulseColors.SurfaceCard,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelect(category) }
            ) {
                Text(
                    text = "${category.label} ($count)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = if (isSelected) Color(0xFF042F2E) else PulseColors.TextSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackListContent(
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    emptyMessage: String,
    loadArt: suspend (AudioTrack) -> ImageBitmap?,
    onPlayTrack: (AudioTrack) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onShowInfo: (AudioTrack) -> Unit,
    onPickFolder: () -> Unit
) {
    if (tracks.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = AppIcons.MusicNote,
                contentDescription = null,
                tint = PulseColors.TextMuted,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onPickFolder) {
                Icon(AppIcons.AddFolder, contentDescription = null, tint = PulseColors.Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add Folder", color = PulseColors.Accent)
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items = tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isCurrent = track.id == currentTrackId,
                isPlaying = isPlaying && track.id == currentTrackId,
                isFavorite = track.id in favoriteIds,
                loadArt = loadArt,
                onClick = { onPlayTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.id) },
                onShowInfo = { onShowInfo(track) }
            )
        }
    }
}

@Composable
private fun FolderListContent(
    folders: List<com.pulseaudio.player.model.FolderGroup>,
    onOpenFolder: (String) -> Unit,
    onPickFolder: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                color = PulseColors.AccentSoft,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onPickFolder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AppIcons.AddFolder,
                        contentDescription = null,
                        tint = PulseColors.Accent,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add another folder",
                            style = MaterialTheme.typography.titleMedium.copy(color = PulseColors.Accent, fontSize = 15.sp)
                        )
                        Text(
                            text = "Include hidden folders like WhatsApp Voice Notes",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                        )
                    }
                }
            }
        }

        items(items = folders, key = { it.path }) { folder ->
            Surface(
                color = PulseColors.SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenFolder(folder.path) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E293B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Folder,
                            contentDescription = null,
                            tint = PulseColors.AccentSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = folder.path,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = PulseColors.TextMuted),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${folder.tracks.size}",
                        style = MaterialTheme.typography.titleMedium.copy(color = PulseColors.Accent, fontSize = 14.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistListContent(
    artists: List<com.pulseaudio.player.model.ArtistGroup>,
    onOpenArtist: (String) -> Unit
) {
    if (artists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No artists found yet.", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items = artists, key = { it.name }) { artist ->
            Surface(
                color = PulseColors.SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onOpenArtist(artist.name) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Artist,
                            contentDescription = null,
                            tint = PulseColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artist.tracks.size} track${if (artist.tracks.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavBar(
    selectedTab: LibraryTab,
    onSelectTab: (LibraryTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        NavItem(LibraryTab.TRACKS, AppIcons.MusicNote, selectedTab == LibraryTab.TRACKS) { onSelectTab(LibraryTab.TRACKS) }
        NavItem(LibraryTab.FOLDERS, AppIcons.Folder, selectedTab == LibraryTab.FOLDERS) { onSelectTab(LibraryTab.FOLDERS) }
        NavItem(LibraryTab.ARTISTS, AppIcons.Artist, selectedTab == LibraryTab.ARTISTS) { onSelectTab(LibraryTab.ARTISTS) }
        NavItem(LibraryTab.FAVORITES, AppIcons.HeartFilled, selectedTab == LibraryTab.FAVORITES) { onSelectTab(LibraryTab.FAVORITES) }
    }
}

@Composable
private fun NavItem(
    tab: LibraryTab,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) PulseColors.AccentSoft else Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = tab.label,
                tint = if (selected) PulseColors.Accent else PulseColors.TextMuted,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) PulseColors.Accent else PulseColors.TextMuted,
                fontSize = 11.sp
            )
        )
    }
}

@Composable
private fun ScanningState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = PulseColors.Accent)
        Spacer(Modifier.height(14.dp))
        Text("Scanning all audio files on your phone...", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PermissionOnboarding(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickSingleFile: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0C2233), PulseColors.Background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(listOf(PulseColors.Accent, PulseColors.AccentSecondary))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFF042F2E),
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = "Welcome to Pulse Audio",
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Allow audio access so Pulse Audio can find and play all songs, call recordings, voice notes, WhatsApp audio, and downloaded files on your Samsung phone — completely offline.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PulseColors.Accent,
                    contentColor = Color(0xFF042F2E)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Allow Audio Access", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            OutlinedButton(
                onClick = onPickSingleFile,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Or Open an Audio File", color = PulseColors.TextPrimary)
            }

            Text(
                text = "Already denied? Open App Settings",
                style = MaterialTheme.typography.labelMedium.copy(color = PulseColors.AccentSecondary),
                modifier = Modifier
                    .clickable(onClick = onOpenSettings)
                    .padding(top = 6.dp)
            )
        }
    }
}

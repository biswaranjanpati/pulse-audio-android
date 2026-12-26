package com.pulseaudio.player.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.pulseaudio.player.data.AudioRepository
import com.pulseaudio.player.data.UserPreferences
import com.pulseaudio.player.model.ArtistGroup
import com.pulseaudio.player.model.AudioCategory
import com.pulseaudio.player.model.AudioTrack
import com.pulseaudio.player.model.FolderGroup
import com.pulseaudio.player.model.LibraryTab
import com.pulseaudio.player.model.SortOption
import com.pulseaudio.player.playback.PlaybackService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AudioUiState(
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val allTracks: List<AudioTrack> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val safFolderUris: Set<String> = emptySet(),
    val selectedTab: LibraryTab = LibraryTab.TRACKS,
    val selectedCategory: AudioCategory = AudioCategory.ALL,
    val sortOption: SortOption = SortOption.DATE_DESC,
    val searchQuery: String = "",
    val hideShortClips: Boolean = false,
    val openedFolder: String? = null,
    val openedArtist: String? = null,
    // Playback state
    val queue: List<AudioTrack> = emptyList(),
    val currentTrack: AudioTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int = 0,
    val statusMessage: String? = null,
    val showNowPlaying: Boolean = false,
    val showQueue: Boolean = false,
    val infoTrack: AudioTrack? = null
) {
    val filteredTracks: List<AudioTrack>
        get() {
            var list = allTracks
            if (hideShortClips) {
                list = list.filter { it.durationMs == 0L || it.durationMs >= 5000L }
            }
            if (selectedCategory != AudioCategory.ALL) {
                list = list.filter { it.category == selectedCategory }
            }
            val q = searchQuery.trim()
            if (q.isNotEmpty()) {
                list = list.filter {
                    it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.album.contains(q, ignoreCase = true) ||
                        it.folderName.contains(q, ignoreCase = true) ||
                        it.displayName.contains(q, ignoreCase = true)
                }
            }
            return when (sortOption) {
                SortOption.DATE_DESC -> list.sortedByDescending { it.dateAddedSec }
                SortOption.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                SortOption.ARTIST_ASC -> list.sortedBy { it.artist.lowercase() }
                SortOption.DURATION_DESC -> list.sortedByDescending { it.durationMs }
                SortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            }
        }

    val favoriteTracks: List<AudioTrack>
        get() {
            val q = searchQuery.trim()
            return allTracks
                .filter { it.id in favoriteIds }
                .filter {
                    q.isEmpty() ||
                        it.title.contains(q, ignoreCase = true) ||
                        it.artist.contains(q, ignoreCase = true) ||
                        it.folderName.contains(q, ignoreCase = true)
                }
        }

    val folders: List<FolderGroup>
        get() {
            val q = searchQuery.trim()
            return allTracks
                .let { list -> if (hideShortClips) list.filter { it.durationMs == 0L || it.durationMs >= 5000L } else list }
                .groupBy { it.folderPath }
                .map { (path, tracks) ->
                    FolderGroup(
                        path = path,
                        name = tracks.firstOrNull()?.folderName ?: path.substringAfterLast('/'),
                        tracks = tracks.sortedByDescending { it.dateAddedSec }
                    )
                }
                .filter {
                    q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.path.contains(q, ignoreCase = true)
                }
                .sortedByDescending { it.tracks.size }
        }

    val artists: List<ArtistGroup>
        get() {
            val q = searchQuery.trim()
            return allTracks
                .let { list -> if (hideShortClips) list.filter { it.durationMs == 0L || it.durationMs >= 5000L } else list }
                .groupBy { it.artist }
                .map { (artist, tracks) ->
                    ArtistGroup(
                        name = artist,
                        tracks = tracks.sortedBy { it.title.lowercase() }
                    )
                }
                .filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                .sortedBy { if (it.name == "Unknown Artist") "zzzz" else it.name.lowercase() }
        }

    val totalDurationMs: Long
        get() = allTracks.sumOf { it.durationMs }
}

class AudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = AudioRepository(appContext)
    private val prefs = UserPreferences(appContext)

    private val _uiState = MutableStateFlow(
        AudioUiState(
            favoriteIds = prefs.getFavoriteIds(),
            safFolderUris = prefs.getSafFolderUris(),
            sortOption = prefs.getSortOption(),
            hideShortClips = prefs.getHideShortClips(),
            playbackSpeed = prefs.getPlaybackSpeed()
        )
    )
    val uiState: StateFlow<AudioUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingPlayRequest: Pair<List<AudioTrack>, Int>? = null
    private val tracksById = mutableMapOf<String, AudioTrack>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else stopProgressPolling()
            syncCurrentPosition()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val track = mediaItem?.mediaId?.let { tracksById[it] }
                ?: _uiState.value.queue.firstOrNull { it.id == mediaItem?.mediaId }
            _uiState.update {
                it.copy(
                    currentTrack = track ?: it.currentTrack,
                    positionMs = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                    durationMs = controller?.duration?.takeIf { d -> d > 0L }
                        ?: track?.durationMs ?: 0L
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncCurrentPosition()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _uiState.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.update {
                it.copy(
                    statusMessage = "Couldn't play this file (${error.errorCodeName}). It may be moved or unsupported."
                )
            }
        }
    }

    init {
        connectMediaController()
    }

    private fun connectMediaController() {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.getOrNull()?.let { mediaController ->
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    mediaController.setPlaybackSpeed(_uiState.value.playbackSpeed)
                    _uiState.update {
                        it.copy(
                            isPlaying = mediaController.isPlaying,
                            shuffleEnabled = mediaController.shuffleModeEnabled,
                            repeatMode = mediaController.repeatMode
                        )
                    }
                    // Restore currently playing track if service was already alive
                    mediaController.currentMediaItem?.mediaId?.let { id ->
                        tracksById[id]?.let { track ->
                            _uiState.update { state -> state.copy(currentTrack = track) }
                        }
                    }
                    syncCurrentPosition()
                    if (mediaController.isPlaying) startProgressPolling()

                    pendingPlayRequest?.let { (tracks, index) ->
                        pendingPlayRequest = null
                        playQueueInternal(tracks, index)
                    }
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            scanAudio(triggerMediaScan = false)
        }
    }

    fun scanAudio(triggerMediaScan: Boolean = true) {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            if (triggerMediaScan) {
                repository.triggerMediaRescan()
                delay(700L)
            }
            val found = repository.scanAllAudio(_uiState.value.safFolderUris)
            tracksById.clear()
            found.forEach { tracksById[it.id] = it }
            _uiState.update { state ->
                val updatedCurrent = state.currentTrack?.let { cur -> tracksById[cur.id] ?: cur }
                state.copy(
                    isScanning = false,
                    allTracks = found,
                    currentTrack = updatedCurrent,
                    statusMessage = if (triggerMediaScan) "Found ${found.size} audio files" else state.statusMessage
                )
            }
        }
    }

    fun addSafFolder(uri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val updated = _uiState.value.safFolderUris + uri.toString()
        prefs.setSafFolderUris(updated)
        _uiState.update {
            it.copy(
                safFolderUris = updated,
                statusMessage = "Scanning added folder..."
            )
        }
        scanAudio(triggerMediaScan = false)
    }

    fun playExternalUri(uri: Uri) {
        viewModelScope.launch {
            val track = repository.trackFromExternalUri(uri)
            if (track != null) {
                tracksById[track.id] = track
                playTrack(track, listOf(track))
                _uiState.update { it.copy(showNowPlaying = true) }
            } else {
                _uiState.update { it.copy(statusMessage = "Unable to open selected audio file.") }
            }
        }
    }

    fun playTrack(track: AudioTrack, sourceList: List<AudioTrack>) {
        val list = if (sourceList.isEmpty()) listOf(track) else sourceList
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        list.forEach { tracksById[it.id] = it }
        if (controller == null) {
            pendingPlayRequest = list to idx
            _uiState.update {
                it.copy(
                    queue = list,
                    currentTrack = list[idx],
                    durationMs = list[idx].durationMs
                )
            }
            return
        }
        playQueueInternal(list, idx)
    }

    private fun playQueueInternal(tracks: List<AudioTrack>, startIndex: Int) {
        val player = controller ?: return
        val mediaItems = tracks.map { it.toMediaItem() }
        val safeIndex = startIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                queue = tracks,
                currentTrack = tracks[safeIndex],
                positionMs = 0L,
                durationMs = tracks[safeIndex].durationMs
            )
        }
        player.setMediaItems(mediaItems, safeIndex, 0L)
        player.setPlaybackSpeed(_uiState.value.playbackSpeed)
        player.prepare()
        player.play()
    }

    fun playFromQueueIndex(index: Int) {
        val player = controller ?: return
        val queue = _uiState.value.queue
        if (index !in queue.indices) return
        player.seekToDefaultPosition(index)
        player.play()
    }

    fun removeFromQueue(index: Int) {
        val player = controller ?: return
        val queue = _uiState.value.queue.toMutableList()
        if (index !in queue.indices) return
        queue.removeAt(index)
        player.removeMediaItem(index)
        _uiState.update {
            it.copy(
                queue = queue,
                currentTrack = if (queue.isEmpty()) null else player.currentMediaItem?.mediaId?.let { id -> tracksById[id] }
            )
        }
    }

    fun clearQueue() {
        val player = controller ?: return
        player.stop()
        player.clearMediaItems()
        _uiState.update {
            it.copy(
                queue = emptyList(),
                currentTrack = null,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L,
                showNowPlaying = false,
                showQueue = false
            )
        }
    }

    fun togglePlayPause() {
        val player = controller ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.mediaItemCount == 0 && _uiState.value.filteredTracks.isNotEmpty()) {
                playTrack(_uiState.value.filteredTracks.first(), _uiState.value.filteredTracks)
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.play()
            }
        }
    }

    fun skipNext() {
        val player = controller ?: return
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (player.mediaItemCount > 0) {
            player.seekToDefaultPosition(0)
            player.play()
        }
    }

    fun skipPrevious() {
        val player = controller ?: return
        if (player.currentPosition > 3000L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            player.play()
        } else if (player.mediaItemCount > 0) {
            player.seekTo(0L)
        }
    }

    fun seekBy(deltaMs: Long) {
        val player = controller ?: return
        val max = player.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
        val target = (player.currentPosition + deltaMs).coerceIn(0L, max.coerceAtLeast(0L))
        player.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun seekTo(positionMs: Long) {
        val player = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val player = controller ?: return
        val next = !player.shuffleModeEnabled
        player.shuffleModeEnabled = next
        _uiState.update {
            it.copy(
                shuffleEnabled = next,
                statusMessage = if (next) "Shuffle enabled" else "Shuffle off"
            )
        }
    }

    fun cycleRepeatMode() {
        val player = controller ?: return
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
        val msg = when (next) {
            Player.REPEAT_MODE_ALL -> "Repeat all"
            Player.REPEAT_MODE_ONE -> "Repeat one"
            else -> "Repeat off"
        }
        _uiState.update { it.copy(repeatMode = next, statusMessage = msg) }
    }

    fun setPlaybackSpeed(speed: Float) {
        prefs.setPlaybackSpeed(speed)
        controller?.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = 0, statusMessage = "Sleep timer off") }
            return
        }
        val totalSec = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSec, statusMessage = "Sleep timer set for $minutes min") }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining -= 1
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            controller?.pause()
            _uiState.update { it.copy(sleepTimerRemainingSec = 0, statusMessage = "Sleep timer paused playback") }
        }
    }

    fun toggleFavorite(trackId: String) {
        val current = _uiState.value.favoriteIds
        val updated = if (trackId in current) current - trackId else current + trackId
        prefs.setFavoriteIds(updated)
        _uiState.update { it.copy(favoriteIds = updated) }
    }

    fun selectTab(tab: LibraryTab) {
        _uiState.update { it.copy(selectedTab = tab, openedFolder = null, openedArtist = null) }
    }

    fun selectCategory(category: AudioCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun setSortOption(option: SortOption) {
        prefs.setSortOption(option)
        _uiState.update { it.copy(sortOption = option) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleHideShortClips() {
        val next = !_uiState.value.hideShortClips
        prefs.setHideShortClips(next)
        _uiState.update {
            it.copy(
                hideShortClips = next,
                statusMessage = if (next) "Hiding clips under 5s" else "Showing all audio clips"
            )
        }
    }

    fun openFolder(path: String?) {
        _uiState.update { it.copy(openedFolder = path) }
    }

    fun openArtist(name: String?) {
        _uiState.update { it.copy(openedArtist = name) }
    }

    fun setShowNowPlaying(show: Boolean) {
        _uiState.update { it.copy(showNowPlaying = show) }
    }

    fun setShowQueue(show: Boolean) {
        _uiState.update { it.copy(showQueue = show) }
    }

    fun setInfoTrack(track: AudioTrack?) {
        _uiState.update { it.copy(infoTrack = track) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    suspend fun loadAlbumArt(track: AudioTrack): ImageBitmap? = repository.loadAlbumArt(track)

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                syncCurrentPosition()
                delay(350L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun syncCurrentPosition() {
        val player = controller ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L } ?: _uiState.value.currentTrack?.durationMs ?: 0L
        _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
    }

    private fun AudioTrack.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    override fun onCleared() {
        stopProgressPolling()
        sleepTimerJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}

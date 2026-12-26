package com.pulseaudio.player.model

import android.net.Uri
import java.util.Locale

enum class AudioCategory(val label: String) {
    ALL("All"),
    MUSIC("Music"),
    RECORDINGS("Recordings"),
    WHATSAPP("WhatsApp"),
    DOWNLOADS("Downloads"),
    OTHER("Other")
}

enum class SortOption(val label: String) {
    DATE_DESC("Newest first"),
    TITLE_ASC("Title (A–Z)"),
    ARTIST_ASC("Artist (A–Z)"),
    DURATION_DESC("Longest first"),
    SIZE_DESC("Largest first")
}

enum class LibraryTab(val label: String) {
    TRACKS("Tracks"),
    FOLDERS("Folders"),
    ARTISTS("Artists"),
    FAVORITES("Favorites")
}

data class AudioTrack(
    val id: String,
    val mediaStoreId: Long?,
    val uri: Uri,
    val title: String,
    val displayName: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String,
    val folderPath: String,
    val folderName: String,
    val isFromSaf: Boolean = false
) {
    val extension: String
        get() {
            val dot = displayName.lastIndexOf('.')
            if (dot in 0 until displayName.lastIndex) {
                return displayName.substring(dot + 1).uppercase(Locale.ROOT).take(5)
            }
            return when {
                mimeType.contains("mpeg") -> "MP3"
                mimeType.contains("mp4") || mimeType.contains("m4a") -> "M4A"
                mimeType.contains("opus") -> "OPUS"
                mimeType.contains("ogg") -> "OGG"
                mimeType.contains("flac") -> "FLAC"
                mimeType.contains("wav") -> "WAV"
                mimeType.contains("aac") -> "AAC"
                mimeType.contains("amr") -> "AMR"
                else -> "AUDIO"
            }
        }

    val category: AudioCategory
        get() {
            val pathLower = folderPath.lowercase(Locale.ROOT)
            val nameLower = displayName.lowercase(Locale.ROOT)
            return when {
                pathLower.contains("whatsapp") || nameLower.startsWith("ptt-") || nameLower.startsWith("aud-") ->
                    AudioCategory.WHATSAPP
                pathLower.contains("recording") || pathLower.contains("call") || pathLower.contains("voice") ||
                    pathLower.contains("recorder") || nameLower.contains("call recording") ->
                    AudioCategory.RECORDINGS
                pathLower.contains("download") ->
                    AudioCategory.DOWNLOADS
                pathLower.contains("music") || pathLower.contains("song") || pathLower.contains("audio") ||
                    album.isNotBlank() && !album.equals("unknown", ignoreCase = true) ->
                    AudioCategory.MUSIC
                else -> AudioCategory.OTHER
            }
        }

    val albumArtUri: Uri?
        get() = albumId?.let {
            Uri.parse("content://media/external/audio/albumart/$it")
        }

    val formattedDuration: String
        get() = formatDuration(durationMs)

    val formattedSize: String
        get() = formatFileSize(sizeBytes)
}

data class FolderGroup(
    val path: String,
    val name: String,
    val tracks: List<AudioTrack>
)

data class ArtistGroup(
    val name: String,
    val tracks: List<AudioTrack>
)

fun formatDuration(durationMs: Long): String {
    val safeMs = durationMs.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.ROOT, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.ROOT, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.ROOT, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
